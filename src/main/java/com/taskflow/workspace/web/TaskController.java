package com.taskflow.workspace.web;

import com.taskflow.shared.security.AuthenticatedUser;
import com.taskflow.workspace.service.WorkspaceService;
import com.taskflow.workspace.task.domain.TaskPriority;
import com.taskflow.workspace.web.dto.SubmissionResponse;
import com.taskflow.workspace.web.dto.TaskResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Task endpoints. Status changes are explicit commands (start, submit, approve, request-changes)
 * rather than a free "set status" call, so the lifecycle cannot be bypassed.
 */
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final WorkspaceService workspaceService;

    public TaskController(WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    @PreAuthorize("hasAnyRole('PROJECT_MANAGER','ADMIN')")
    @PostMapping
    public ResponseEntity<TaskResponse> create(@AuthenticationPrincipal AuthenticatedUser user,
                                               @Valid @RequestBody CreateTaskRequest req) {
        var task = workspaceService.createTask(
                user, req.projectId(), req.title(), req.description(), req.priority(), req.dueDate());
        return ResponseEntity.status(HttpStatus.CREATED).body(TaskResponse.from(task));
    }

    /** Tasks of one project (members only). */
    @GetMapping
    public List<TaskResponse> listForProject(@AuthenticationPrincipal AuthenticatedUser user,
                                             @RequestParam Long projectId) {
        return workspaceService.listTasksForProject(user, projectId).stream().map(TaskResponse::from).toList();
    }

    /** Tasks assigned to the caller. */
    @GetMapping("/mine")
    public List<TaskResponse> mine(@AuthenticationPrincipal AuthenticatedUser user) {
        return workspaceService.listMyTasks(user).stream().map(TaskResponse::from).toList();
    }

    @GetMapping("/{taskId}")
    public TaskResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long taskId) {
        return TaskResponse.from(workspaceService.getTask(user, taskId));
    }

    /** Submission and review history of a task, newest first. */
    @GetMapping("/{taskId}/submissions")
    public List<SubmissionResponse> submissions(@AuthenticationPrincipal AuthenticatedUser user,
                                                @PathVariable Long taskId) {
        return workspaceService.listSubmissions(user, taskId).stream().map(SubmissionResponse::from).toList();
    }

    @PreAuthorize("hasAnyRole('PROJECT_MANAGER','ADMIN')")
    @PostMapping("/{taskId}/assign/{userId}")
    public TaskResponse assign(@AuthenticationPrincipal AuthenticatedUser user,
                               @PathVariable Long taskId, @PathVariable Long userId) {
        return TaskResponse.from(workspaceService.assignTask(user, taskId, userId));
    }

    /** Assignee: TODO -> IN_PROGRESS. */
    @PostMapping("/{taskId}/start")
    public TaskResponse start(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long taskId) {
        return TaskResponse.from(workspaceService.startTask(user, taskId));
    }

    /** Assignee: TODO/IN_PROGRESS -> SUBMITTED, with an optional note. */
    @PostMapping("/{taskId}/submit")
    public TaskResponse submit(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long taskId,
                               @Valid @RequestBody(required = false) SubmitRequest req) {
        String note = req == null ? null : req.note();
        return TaskResponse.from(workspaceService.submitTask(user, taskId, note));
    }

    /** Manager: SUBMITTED -> DONE. */
    @PreAuthorize("hasAnyRole('PROJECT_MANAGER','ADMIN')")
    @PostMapping("/{taskId}/approve")
    public TaskResponse approve(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long taskId) {
        return TaskResponse.from(workspaceService.approveTask(user, taskId));
    }

    /** Manager: SUBMITTED -> IN_PROGRESS, with a required comment. */
    @PreAuthorize("hasAnyRole('PROJECT_MANAGER','ADMIN')")
    @PostMapping("/{taskId}/request-changes")
    public TaskResponse requestChanges(@AuthenticationPrincipal AuthenticatedUser user,
                                       @PathVariable Long taskId,
                                       @Valid @RequestBody ReviewRequest req) {
        return TaskResponse.from(workspaceService.requestChanges(user, taskId, req.comment()));
    }

    public record CreateTaskRequest(
            @NotNull Long projectId,
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String description,
            TaskPriority priority,
            LocalDate dueDate) {}

    public record SubmitRequest(@Size(max = 2000) String note) {}

    public record ReviewRequest(@NotBlank @Size(max = 2000) String comment) {}
}
