package com.taskflow.workspace.web.dto;

import com.taskflow.workspace.project.domain.Project;
import com.taskflow.workspace.project.domain.ProjectStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.TreeSet;

public record ProjectResponse(
        Long id,
        String name,
        String description,
        LocalDate startDate,
        LocalDate endDate,
        ProjectStatus status,
        Long managerId,
        Set<Long> memberIds,
        Instant createdAt
) {
    public static ProjectResponse from(Project p) {
        return new ProjectResponse(p.getId(), p.getName(), p.getDescription(), p.getStartDate(),
                p.getEndDate(), p.getStatus(), p.getManagerId(), new TreeSet<>(p.getMemberIds()),
                p.getCreatedAt());
    }
}
