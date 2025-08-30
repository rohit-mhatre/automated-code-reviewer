package com.codeanalysis.codereview.repository;

import com.codeanalysis.codereview.entity.CodeMetric;
import com.codeanalysis.codereview.entity.Repository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
public interface CodeMetricRepository extends JpaRepository<CodeMetric, Long> {
    
    List<CodeMetric> findByRepositoryAndMetricType(Repository repository, String metricType);
    
    @Query("SELECT cm FROM CodeMetric cm WHERE cm.repository = :repository AND cm.metricType = :metricType AND cm.measurementDate BETWEEN :startDate AND :endDate ORDER BY cm.measurementDate ASC")
    List<CodeMetric> findMetricTrend(@Param("repository") Repository repository,
                                     @Param("metricType") String metricType,
                                     @Param("startDate") LocalDateTime startDate,
                                     @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT cm FROM CodeMetric cm WHERE cm.repository = :repository AND cm.measurementDate BETWEEN :startDate AND :endDate ORDER BY cm.measurementDate ASC")
    List<CodeMetric> findByRepositoryAndDateRange(@Param("repository") Repository repository,
                                                  @Param("startDate") LocalDateTime startDate,
                                                  @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT AVG(cm.metricValue) FROM CodeMetric cm WHERE cm.repository = :repository AND cm.metricType = :metricType")
    Double getAverageMetricValue(@Param("repository") Repository repository, @Param("metricType") String metricType);
    
    @Query("SELECT cm FROM CodeMetric cm WHERE cm.repository = :repository ORDER BY cm.measurementDate DESC LIMIT 1")
    CodeMetric findLatestMetricByRepository(@Param("repository") Repository repository);
    
    @Query("SELECT DISTINCT cm.metricType FROM CodeMetric cm WHERE cm.repository = :repository")
    List<String> findDistinctMetricTypesByRepository(@Param("repository") Repository repository);
    
    @Query("SELECT cm FROM CodeMetric cm WHERE cm.measurementDate >= :since ORDER BY cm.measurementDate DESC")
    List<CodeMetric> findRecentMetrics(@Param("since") LocalDateTime since);
}