package com.taskflow.workspace.web.dto;

import com.taskflow.workspace.task.domain.ReviewDecision;
import com.taskflow.workspace.task.domain.TaskSubmission;

import java.time.Instant;

public record SubmissionResponse(
        Long id,
        Long taskId,
        Long submittedBy,
        String note,
        Instant submittedAt,
        ReviewDecision decision,
        Long reviewedBy,
        String reviewComment,
        Instant reviewedAt
) {
    public static SubmissionResponse from(TaskSubmission s) {
        return new SubmissionResponse(s.getId(), s.getTaskId(), s.getSubmittedBy(), s.getNote(),
                s.getSubmittedAt(), s.getDecision(), s.getReviewedBy(), s.getReviewComment(),
                s.getReviewedAt());
    }
}
