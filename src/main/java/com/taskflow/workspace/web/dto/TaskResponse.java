package com.taskflow.workspace.web.dto;

import com.taskflow.workspace.task.domain.Task;
import com.taskflow.workspace.task.domain.TaskPriority;
import com.taskflow.workspace.task.domain.TaskStatus;

import java.time.Instant;
import java.time.LocalDate;

public record TaskResponse(
        Long id,
        Long projectId,
        String title,
        String description,
        Long assignedUserId,
        TaskPriority priority,
        TaskStatus status,
        LocalDate dueDate,
        Instant createdAt,
        Instant updatedAt
) {
    public static TaskResponse from(Task t) {
        return new TaskResponse(t.getId(), t.getProjectId(), t.getTitle(), t.getDescription(),
                t.getAssignedUserId(), t.getPriority(), t.getStatus(), t.getDueDate(),
                t.getCreatedAt(), t.getUpdatedAt());
    }
}
