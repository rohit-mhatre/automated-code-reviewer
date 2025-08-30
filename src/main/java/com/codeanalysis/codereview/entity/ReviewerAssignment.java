package com.codeanalysis.codereview.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

@Entity
@Table(name = "reviewer_assignments")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewerAssignment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pull_request_id", nullable = false)
    private PullRequest pullRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id", nullable = false)
    private User reviewer;

    @Enumerated(EnumType.STRING)
    private AssignmentType assignmentType;

    @Enumerated(EnumType.STRING)
    private ReviewStatus reviewStatus;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "confidence_score")
    private Double confidenceScore;

    @Column(name = "assignment_reason", columnDefinition = "TEXT")
    private String assignmentReason;

    @PrePersist
    protected void onCreate() {
        assignedAt = LocalDateTime.now();
        if (reviewStatus == null) {
            reviewStatus = ReviewStatus.PENDING;
        }
    }

    public enum AssignmentType {
        AUTOMATIC, MANUAL, ROUND_ROBIN, EXPERTISE_BASED
    }

    public enum ReviewStatus {
        PENDING, IN_PROGRESS, APPROVED, CHANGES_REQUESTED, DISMISSED
    }
}