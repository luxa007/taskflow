package com.taskflow.workspace.task.repository;

import com.taskflow.workspace.task.domain.TaskSubmission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TaskSubmissionRepository extends JpaRepository<TaskSubmission, Long> {
    List<TaskSubmission> findByTaskIdOrderByIdDesc(Long taskId);

    Optional<TaskSubmission> findFirstByTaskIdAndDecisionIsNullOrderByIdDesc(Long taskId);
}
