package com.taskflow.workspace;

import java.util.List;
import java.util.Optional;

/**
 * Public contract for the workspace module (Project + Task fused).
 * Notification (and any future module) depends on this, never on
 * workspace.project.* or workspace.task.* directly.
 */
public interface WorkspaceModuleApi {

    Optional<TaskSummary> findTaskSummary(Long taskId);

    Optional<ProjectSummary> findProjectSummary(Long projectId);

    List<Long> findProjectMemberIds(Long projectId);

    record TaskSummary(Long id, Long projectId, String title, Long assignedUserId, String status) {}

    record ProjectSummary(Long id, String name, Long managerId) {}
}
