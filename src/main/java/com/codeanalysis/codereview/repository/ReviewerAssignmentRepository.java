package com.codeanalysis.codereview.repository;

import com.codeanalysis.codereview.entity.ReviewerAssignment;
import com.codeanalysis.codereview.entity.PullRequest;
import com.codeanalysis.codereview.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
public interface ReviewerAssignmentRepository extends JpaRepository<ReviewerAssignment, Long> {
    
    List<ReviewerAssignment> findByPullRequest(PullRequest pullRequest);
    
    List<ReviewerAssignment> findByReviewer(User reviewer);
    
    List<ReviewerAssignment> findByReviewerAndReviewStatus(User reviewer, ReviewerAssignment.ReviewStatus status);
    
    @Query("SELECT ra FROM ReviewerAssignment ra WHERE ra.reviewer = :reviewer AND ra.reviewStatus IN ('PENDING', 'IN_PROGRESS')")
    List<ReviewerAssignment> findActiveAssignmentsByReviewer(@Param("reviewer") User reviewer);
    
    @Query("SELECT AVG(CAST((EXTRACT(EPOCH FROM ra.completedAt) - EXTRACT(EPOCH FROM ra.assignedAt))/3600 AS double)) FROM ReviewerAssignment ra WHERE ra.reviewer = :reviewer AND ra.completedAt IS NOT NULL")
    Double getAverageReviewTimeHours(@Param("reviewer") User reviewer);
    
    @Query("SELECT COUNT(ra) FROM ReviewerAssignment ra WHERE ra.reviewer = :reviewer AND ra.assignedAt BETWEEN :startDate AND :endDate")
    long countAssignmentsByReviewerAndDateRange(@Param("reviewer") User reviewer,
                                               @Param("startDate") LocalDateTime startDate,
                                               @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT ra.reviewer, COUNT(ra) as assignmentCount FROM ReviewerAssignment ra WHERE ra.assignedAt BETWEEN :startDate AND :endDate GROUP BY ra.reviewer ORDER BY assignmentCount DESC")
    List<Object[]> getReviewerWorkloadStats(@Param("startDate") LocalDateTime startDate, 
                                           @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT ra FROM ReviewerAssignment ra WHERE ra.assignmentType = :assignmentType AND ra.assignedAt BETWEEN :startDate AND :endDate")
    List<ReviewerAssignment> findByAssignmentTypeAndDateRange(@Param("assignmentType") ReviewerAssignment.AssignmentType assignmentType,
                                                             @Param("startDate") LocalDateTime startDate,
                                                             @Param("endDate") LocalDateTime endDate);
}