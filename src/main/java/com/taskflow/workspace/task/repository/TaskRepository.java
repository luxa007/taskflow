package com.taskflow.workspace.task.repository;

import com.taskflow.workspace.task.domain.Task;
import com.taskflow.workspace.task.domain.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByProjectIdOrderByCreatedAtDesc(Long projectId);

    List<Task> findByAssignedUserIdOrderByCreatedAtDesc(Long userId);

    boolean existsByProjectIdAndAssignedUserIdAndStatusNot(Long projectId, Long userId, TaskStatus status);
}
