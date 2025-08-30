package com.codeanalysis.codereview.repository;

import com.codeanalysis.codereview.entity.CodeAnalysisResult;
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
public interface CodeAnalysisResultRepository extends JpaRepository<CodeAnalysisResult, Long> {
    
    List<CodeAnalysisResult> findByPullRequest(PullRequest pullRequest);
    
    List<CodeAnalysisResult> findByPullRequestAndAnalysisType(PullRequest pullRequest, 
                                                             CodeAnalysisResult.AnalysisType analysisType);
    
    Optional<CodeAnalysisResult> findByPullRequestAndAnalysisTypeAndStatus(PullRequest pullRequest, 
                                                                          CodeAnalysisResult.AnalysisType analysisType,
                                                                          CodeAnalysisResult.AnalysisStatus status);
    
    @Query("SELECT car FROM CodeAnalysisResult car WHERE car.pullRequest.repository = :repository AND car.analysisCompletedAt BETWEEN :startDate AND :endDate")
    List<CodeAnalysisResult> findByRepositoryAndDateRange(@Param("repository") Repository repository,
                                                          @Param("startDate") LocalDateTime startDate,
                                                          @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT AVG(car.qualityScore) FROM CodeAnalysisResult car WHERE car.pullRequest.repository = :repository AND car.status = 'COMPLETED' AND car.analysisCompletedAt BETWEEN :startDate AND :endDate")
    Double getAverageQualityScore(@Param("repository") Repository repository,
                                  @Param("startDate") LocalDateTime startDate,
                                  @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT AVG(car.codeCoverage) FROM CodeAnalysisResult car WHERE car.pullRequest.repository = :repository AND car.status = 'COMPLETED' AND car.analysisCompletedAt BETWEEN :startDate AND :endDate")
    Double getAverageCodeCoverage(@Param("repository") Repository repository,
                                  @Param("startDate") LocalDateTime startDate,
                                  @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT SUM(car.technicalDebtMinutes) FROM CodeAnalysisResult car WHERE car.pullRequest.repository = :repository AND car.status = 'COMPLETED' AND car.analysisCompletedAt BETWEEN :startDate AND :endDate")
    Long getTotalTechnicalDebtMinutes(@Param("repository") Repository repository,
                                      @Param("startDate") LocalDateTime startDate,
                                      @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT car FROM CodeAnalysisResult car WHERE car.status = :status ORDER BY car.analysisStartedAt ASC")
    List<CodeAnalysisResult> findByStatusOrderByStartedAt(@Param("status") CodeAnalysisResult.AnalysisStatus status);
}