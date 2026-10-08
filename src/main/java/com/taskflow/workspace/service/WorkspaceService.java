package com.taskflow.workspace.service;

import com.taskflow.shared.errors.ConflictException;
import com.taskflow.shared.errors.ForbiddenException;
import com.taskflow.shared.errors.NotFoundException;
import com.taskflow.shared.eventbus.EventPublisher;
import com.taskflow.shared.events.DomainEvent;
import com.taskflow.shared.events.TaskAssignedEvent;
import com.taskflow.shared.events.TaskChangesRequestedEvent;
import com.taskflow.shared.events.TaskCompletedEvent;
import com.taskflow.shared.events.TaskSubmittedEvent;
import com.taskflow.shared.security.AuthenticatedUser;
import com.taskflow.user.UserModuleApi;
import com.taskflow.workspace.WorkspaceModuleApi;
import com.taskflow.workspace.project.domain.Project;
import com.taskflow.workspace.project.domain.ProjectStatus;
import com.taskflow.workspace.project.repository.ProjectRepository;
import com.taskflow.workspace.task.domain.ReviewDecision;
import com.taskflow.workspace.task.domain.Task;
import com.taskflow.workspace.task.domain.TaskPriority;
import com.taskflow.workspace.task.domain.TaskStatus;
import com.taskflow.workspace.task.domain.TaskSubmission;
import com.taskflow.workspace.task.repository.TaskRepository;
import com.taskflow.workspace.task.repository.TaskSubmissionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Owns the Project and Task rules. Permission model:
 * - the project's manager (or an ADMIN) manages the project, its members, its tasks and reviews;
 * - project members can read the project and its tasks;
 * - only the task's assignee can start or submit it.
 * The caller's identity always comes from AuthenticatedUser, never from the request body.
 */
@Service
public class WorkspaceService implements WorkspaceModuleApi {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final TaskSubmissionRepository submissionRepository;
    private final UserModuleApi userModuleApi;
    private final EventPublisher eventPublisher;

    public WorkspaceService(ProjectRepository projectRepository,
                            TaskRepository taskRepository,
                            TaskSubmissionRepository submissionRepository,
                            UserModuleApi userModuleApi,
                            EventPublisher eventPublisher) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.submissionRepository = submissionRepository;
        this.userModuleApi = userModuleApi;
        this.eventPublisher = eventPublisher;
    }

    // ------------------------------------------------------------------ projects

    @Transactional
    public Project createProject(AuthenticatedUser actor, String name, String description,
                                 LocalDate startDate, LocalDate endDate) {
        return projectRepository.save(new Project(name, description, actor.userId(), startDate, endDate));
    }

    @Transactional
    public Project updateProject(AuthenticatedUser actor, Long projectId, String name, String description,
                                 LocalDate startDate, LocalDate endDate, ProjectStatus status) {
        Project project = getProjectOrThrow(projectId);
        requireProjectManager(project, actor);
        project.update(name, description, startDate, endDate, status);
        return projectRepository.save(project);
    }

    @Transactional(readOnly = true)
    public Project getProject(AuthenticatedUser actor, Long projectId) {
        Project project = getProjectOrThrow(projectId);
        requireMember(project, actor);
        return project;
    }

    @Transactional(readOnly = true)
    public List<Project> listProjectsFor(AuthenticatedUser actor) {
        return actor.isAdmin() ? projectRepository.findAll() : projectRepository.findByMember(actor.userId());
    }

    @Transactional
    public Project addMember(AuthenticatedUser actor, Long projectId, Long userId) {
        Project project = getProjectOrThrow(projectId);
        requireProjectManager(project, actor);
        if (!userModuleApi.userExists(userId)) {
            throw new NotFoundException("User not found: " + userId);
        }
        project.addMember(userId);
        return projectRepository.save(project);
    }

    @Transactional
    public Project removeMember(AuthenticatedUser actor, Long projectId, Long userId) {
        Project project = getProjectOrThrow(projectId);
        requireProjectManager(project, actor);
        if (project.isManagedBy(userId)) {
            throw new ConflictException("The project manager cannot be removed from the project");
        }
        if (!project.hasMember(userId)) {
            throw new NotFoundException("User is not a member of this project: " + userId);
        }
        // Keeps the rule "an assignee is always a project member" true.
        if (taskRepository.existsByProjectIdAndAssignedUserIdAndStatusNot(projectId, userId, TaskStatus.DONE)) {
            throw new ConflictException("Reassign or complete this member's open tasks before removing them");
        }
        project.removeMember(userId);
        return projectRepository.save(project);
    }

    // --------------------------------------------------------------------- tasks

    @Transactional
    public Task createTask(AuthenticatedUser actor, Long projectId, String title, String description,
                           TaskPriority priority, LocalDate dueDate) {
        Project project = getProjectOrThrow(projectId);
        requireProjectManager(project, actor);
        return taskRepository.save(new Task(projectId, title, description, priority, dueDate));
    }

    @Transactional(readOnly = true)
    public Task getTask(AuthenticatedUser actor, Long taskId) {
        Task task = getTaskOrThrow(taskId);
        requireMember(getProjectOrThrow(task.getProjectId()), actor);
        return task;
    }

    @Transactional(readOnly = true)
    public List<Task> listTasksForProject(AuthenticatedUser actor, Long projectId) {
        Project project = getProjectOrThrow(projectId);
        requireMember(project, actor);
        return taskRepository.findByProjectIdOrderByCreatedAtDesc(projectId);
    }

    @Transactional(readOnly = true)
    public List<Task> listMyTasks(AuthenticatedUser actor) {
        return taskRepository.findByAssignedUserIdOrderByCreatedAtDesc(actor.userId());
    }

    @Transactional(readOnly = true)
    public List<TaskSubmission> listSubmissions(AuthenticatedUser actor, Long taskId) {
        Task task = getTaskOrThrow(taskId);
        requireMember(getProjectOrThrow(task.getProjectId()), actor);
        return submissionRepository.findByTaskIdOrderByIdDesc(taskId);
    }

    /** Manager assigns a task. Both the manager and the assignee must be members of the project. */
    @Transactional
    public Task assignTask(AuthenticatedUser actor, Long taskId, Long assigneeId) {
        Task task = getTaskOrThrow(taskId);
        Project project = getProjectOrThrow(task.getProjectId());
        requireProjectManager(project, actor);
        if (!project.hasMember(assigneeId)) {
            throw new IllegalArgumentException("The assignee must be a member of the project");
        }
        task.assign(assigneeId);
        Task saved = taskRepository.save(task);
        if (!assigneeId.equals(actor.userId())) {
            eventPublisher.publish(TaskAssignedEvent.of(
                    saved.getId(), saved.getTitle(), assigneeId, actor.userId()));
        }
        return saved;
    }

    /** Assignee begins work: TODO -> IN_PROGRESS. */
    @Transactional
    public Task startTask(AuthenticatedUser actor, Long taskId) {
        Task task = getTaskOrThrow(taskId);
        requireAssignee(task, actor);
        task.start();
        return taskRepository.save(task);
    }

    /** Assignee submits for review: TODO/IN_PROGRESS -> SUBMITTED. Records a submission and notifies the manager. */
    @Transactional
    public Task submitTask(AuthenticatedUser actor, Long taskId, String note) {
        Task task = getTaskOrThrow(taskId);
        requireAssignee(task, actor);
        Project project = getProjectOrThrow(task.getProjectId());
        task.submit();
        Task saved = taskRepository.save(task);
        submissionRepository.save(new TaskSubmission(saved.getId(), actor.userId(), blankToNull(note)));
        if (!project.isManagedBy(actor.userId())) {
            eventPublisher.publish(TaskSubmittedEvent.of(
                    saved.getId(), saved.getTitle(), project.getManagerId(), actor.userId()));
        }
        return saved;
    }

    /** Manager approves: SUBMITTED -> DONE. */
    @Transactional
    public Task approveTask(AuthenticatedUser actor, Long taskId) {
        Task task = getTaskOrThrow(taskId);
        requireProjectManager(getProjectOrThrow(task.getProjectId()), actor);
        task.approve();
        Task saved = taskRepository.save(task);
        reviewLatestSubmission(saved.getId(), ReviewDecision.APPROVED, actor.userId(), null);
        notifyAssignee(saved, actor, () -> TaskCompletedEvent.of(
                saved.getId(), saved.getTitle(), saved.getAssignedUserId(), actor.userId()));
        return saved;
    }

    /** Manager sends the task back: SUBMITTED -> IN_PROGRESS. A comment is required. */
    @Transactional
    public Task requestChanges(AuthenticatedUser actor, Long taskId, String comment) {
        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("A review comment is required when requesting changes");
        }
        String trimmedComment = comment.trim();
        Task task = getTaskOrThrow(taskId);
        requireProjectManager(getProjectOrThrow(task.getProjectId()), actor);
        task.requestChanges();
        Task saved = taskRepository.save(task);
        reviewLatestSubmission(saved.getId(), ReviewDecision.CHANGES_REQUESTED, actor.userId(), trimmedComment);
        notifyAssignee(saved, actor, () -> TaskChangesRequestedEvent.of(
                saved.getId(), saved.getTitle(), saved.getAssignedUserId(), actor.userId(), trimmedComment));
        return saved;
    }

    // ------------------------------------------------- WorkspaceModuleApi (public)

    @Override
    @Transactional(readOnly = true)
    public Optional<TaskSummary> findTaskSummary(Long taskId) {
        return taskRepository.findById(taskId)
                .map(t -> new TaskSummary(t.getId(), t.getProjectId(), t.getTitle(),
                        t.getAssignedUserId(), t.getStatus().name()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProjectSummary> findProjectSummary(Long projectId) {
        return projectRepository.findById(projectId)
                .map(p -> new ProjectSummary(p.getId(), p.getName(), p.getManagerId()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> findProjectMemberIds(Long projectId) {
        return getProjectOrThrow(projectId).getMemberIds().stream().toList();
    }

    // ------------------------------------------------------------------- helpers

    private void requireProjectManager(Project project, AuthenticatedUser actor) {
        if (!actor.isAdmin() && !project.isManagedBy(actor.userId())) {
            throw new ForbiddenException("Only the project manager can perform this action");
        }
    }

    private void requireMember(Project project, AuthenticatedUser actor) {
        if (!actor.isAdmin() && !project.hasMember(actor.userId())) {
            throw new ForbiddenException("You are not a member of this project");
        }
    }

    private void requireAssignee(Task task, AuthenticatedUser actor) {
        if (!task.isAssignedTo(actor.userId())) {
            throw new ForbiddenException("Only the user assigned to this task can perform this action");
        }
    }

    private void reviewLatestSubmission(Long taskId, ReviewDecision decision, Long reviewerId, String comment) {
        submissionRepository.findFirstByTaskIdAndDecisionIsNullOrderByIdDesc(taskId).ifPresent(submission -> {
            submission.review(decision, reviewerId, comment);
            submissionRepository.save(submission);
        });
    }

    /** Publishes only when there is an assignee and the manager is not notifying themselves. */
    private void notifyAssignee(Task task, AuthenticatedUser actor, Supplier<DomainEvent> event) {
        if (task.getAssignedUserId() != null && !task.getAssignedUserId().equals(actor.userId())) {
            eventPublisher.publish(event.get());
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Project getProjectOrThrow(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new NotFoundException("Project not found: " + projectId));
    }

    private Task getTaskOrThrow(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new NotFoundException("Task not found: " + taskId));
    }
}
