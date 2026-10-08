package com.taskflow.workspace.task.domain;

import com.taskflow.shared.errors.ConflictException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;

/**
 * Task aggregate. The status can only change through the methods below, which enforce the
 * lifecycle; there is deliberately no setStatus.
 */
@Entity
@Table(name = "tasks", schema = "workspace_schema")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Optimistic locking: two concurrent transitions cannot silently overwrite each other.
    @Version
    private Long version;

    @Column(nullable = false)
    private Long projectId;

    @Column(nullable = false)
    private String title;

    @Column(length = 2000)
    private String description;

    // Null while unassigned. Referenced by value: users live in the identity module.
    private Long assignedUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskPriority priority = TaskPriority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskStatus status = TaskStatus.TODO;

    private LocalDate dueDate;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant updatedAt = Instant.now();

    public Task(Long projectId, String title, String description, TaskPriority priority, LocalDate dueDate) {
        this.projectId = projectId;
        this.title = title;
        this.description = description;
        this.priority = priority == null ? TaskPriority.MEDIUM : priority;
        this.dueDate = dueDate;
    }

    public boolean isAssignedTo(Long userId) {
        return assignedUserId != null && assignedUserId.equals(userId);
    }

    /** Assign or reassign. Not allowed once the work is submitted or finished. */
    public void assign(Long userId) {
        if (status == TaskStatus.SUBMITTED || status == TaskStatus.DONE) {
            throw new ConflictException("A task in status " + status + " cannot be reassigned");
        }
        this.assignedUserId = userId;
        touch();
    }

    public void start() {
        requireStatus("start", TaskStatus.TODO);
        this.status = TaskStatus.IN_PROGRESS;
        touch();
    }

    public void submit() {
        requireStatus("submit", TaskStatus.TODO, TaskStatus.IN_PROGRESS);
        this.status = TaskStatus.SUBMITTED;
        touch();
    }

    public void approve() {
        requireStatus("approve", TaskStatus.SUBMITTED);
        this.status = TaskStatus.DONE;
        touch();
    }

    public void requestChanges() {
        requireStatus("request changes on", TaskStatus.SUBMITTED);
        this.status = TaskStatus.IN_PROGRESS;
        touch();
    }

    private void requireStatus(String action, TaskStatus... allowed) {
        if (Arrays.stream(allowed).noneMatch(s -> s == status)) {
            throw new ConflictException("Cannot " + action + " a task in status " + status);
        }
    }

    private void touch() {
        this.updatedAt = Instant.now();
    }
}
