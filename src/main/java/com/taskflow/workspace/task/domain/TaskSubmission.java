package com.taskflow.workspace.task.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * One round of "employee submits, manager reviews". A task that bounces back and is
 * resubmitted produces several rows, so the review history is kept.
 */
@Entity
@Table(name = "task_submissions", schema = "workspace_schema")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TaskSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long taskId;

    @Column(nullable = false)
    private Long submittedBy;

    @Column(length = 2000)
    private String note;

    @Column(nullable = false, updatable = false)
    private Instant submittedAt = Instant.now();

    // Null until the manager reviews this submission.
    @Enumerated(EnumType.STRING)
    private ReviewDecision decision;

    private Long reviewedBy;

    @Column(length = 2000)
    private String reviewComment;

    private Instant reviewedAt;

    public TaskSubmission(Long taskId, Long submittedBy, String note) {
        this.taskId = taskId;
        this.submittedBy = submittedBy;
        this.note = note;
    }

    public void review(ReviewDecision decision, Long reviewerId, String comment) {
        this.decision = decision;
        this.reviewedBy = reviewerId;
        this.reviewComment = comment;
        this.reviewedAt = Instant.now();
    }
}
