package com.codeanalysis.codereview.repository;

import com.codeanalysis.codereview.entity.PullRequest;
import com.codeanalysis.codereview.entity.Repository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Component
public interface PullRequestRepository extends JpaRepository<PullRequest, Long> {
    
    Optional<PullRequest> findByRepositoryAndPrNumber(Repository repository, Integer prNumber);
    
    List<PullRequest> findByRepositoryAndStatus(Repository repository, PullRequest.PullRequestStatus status);
    
    List<PullRequest> findByAuthorUsername(String authorUsername);
    
    @Query("SELECT pr FROM PullRequest pr LEFT JOIN FETCH pr.analysisResults ar WHERE pr.id = :id")
    Optional<PullRequest> findByIdWithAnalysisResults(@Param("id") Long id);
    
    @Query("SELECT pr FROM PullRequest pr LEFT JOIN FETCH pr.reviewerAssignments ra LEFT JOIN FETCH ra.reviewer WHERE pr.id = :id")
    Optional<PullRequest> findByIdWithReviewers(@Param("id") Long id);
    
    @Query("SELECT pr FROM PullRequest pr WHERE pr.repository = :repository AND pr.createdAt BETWEEN :startDate AND :endDate")
    List<PullRequest> findByRepositoryAndDateRange(@Param("repository") Repository repository, 
                                                  @Param("startDate") LocalDateTime startDate, 
                                                  @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT AVG(CAST((EXTRACT(EPOCH FROM pr.mergedAt) - EXTRACT(EPOCH FROM pr.createdAt))/3600 AS double)) FROM PullRequest pr WHERE pr.repository = :repository AND pr.status = 'MERGED' AND pr.mergedAt IS NOT NULL")
    Double getAverageTimeToMergeHours(@Param("repository") Repository repository);
    
    @Query("SELECT pr FROM PullRequest pr WHERE pr.status = 'OPEN' AND pr.createdAt < :threshold")
    List<PullRequest> findStalePullRequests(@Param("threshold") LocalDateTime threshold);
    
    @Query("SELECT COUNT(pr) FROM PullRequest pr WHERE pr.repository = :repository AND pr.status = :status")
    long countByRepositoryAndStatus(@Param("repository") Repository repository, 
                                   @Param("status") PullRequest.PullRequestStatus status);
}