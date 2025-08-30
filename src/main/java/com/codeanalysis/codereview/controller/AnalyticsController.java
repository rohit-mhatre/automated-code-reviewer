package com.codeanalysis.codereview.controller;

import com.codeanalysis.codereview.entity.CodeAnalysisResult;
import com.codeanalysis.codereview.entity.CodeMetric;
import com.codeanalysis.codereview.entity.Repository;
import com.codeanalysis.codereview.repository.CodeAnalysisResultRepository;
import com.codeanalysis.codereview.repository.CodeMetricRepository;
import com.codeanalysis.codereview.repository.RepositoryRepository;
import com.codeanalysis.codereview.service.CodeAnalysisService;
import com.codeanalysis.codereview.service.TrendAnalysisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/analytics")
@Slf4j
@RequiredArgsConstructor
public class AnalyticsController {
    
    private final CodeAnalysisService codeAnalysisService;
    private final TrendAnalysisService trendAnalysisService;
    private final CodeAnalysisResultRepository analysisResultRepository;
    private final CodeMetricRepository codeMetricRepository;
    private final RepositoryRepository repositoryRepository;

    @GetMapping("/repositories/{id}/trends")
    public Flux<CodeAnalysisResult> getRepositoryTrends(
            @PathVariable Long id,
            @RequestParam(defaultValue = "30") int days) {
        
        return codeAnalysisService.getAnalysisTrends(id, days);
    }

    @GetMapping("/repositories/{id}/metrics")
    public Mono<ResponseEntity<List<CodeMetric>>> getRepositoryMetrics(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        
        return Mono.fromCallable(() -> {
            Repository repository = repositoryRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Repository not found"));
            
            if (startDate != null && endDate != null) {
                return codeMetricRepository.findByRepositoryAndDateRange(repository, startDate, endDate);
            } else {
                LocalDateTime defaultStart = LocalDateTime.now().minusDays(30);
                LocalDateTime defaultEnd = LocalDateTime.now();
                return codeMetricRepository.findByRepositoryAndDateRange(repository, defaultStart, defaultEnd);
            }
        }).map(ResponseEntity::ok);
    }

    @GetMapping("/repositories/{id}/quality-summary")
    public Mono<ResponseEntity<Map<String, Object>>> getQualitySummary(@PathVariable Long id) {
        return Mono.fromCallable(() -> {
            Repository repository = repositoryRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Repository not found"));
            
            LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
            LocalDateTime now = LocalDateTime.now();
            
            Map<String, Object> summary = new HashMap<>();
            
            Double avgQuality = analysisResultRepository.getAverageQualityScore(repository, thirtyDaysAgo, now);
            Double avgCoverage = analysisResultRepository.getAverageCodeCoverage(repository, thirtyDaysAgo, now);
            Long totalDebt = analysisResultRepository.getTotalTechnicalDebtMinutes(repository, thirtyDaysAgo, now);
            
            summary.put("averageQualityScore", avgQuality != null ? avgQuality : 0.0);
            summary.put("averageCodeCoverage", avgCoverage != null ? avgCoverage : 0.0);
            summary.put("totalTechnicalDebtMinutes", totalDebt != null ? totalDebt : 0L);
            summary.put("period", "30 days");
            
            return ResponseEntity.ok(summary);
        });
    }

    @GetMapping("/repositories/{id}/metric-types")
    public Mono<ResponseEntity<List<String>>> getAvailableMetricTypes(@PathVariable Long id) {
        return Mono.fromCallable(() -> {
            Repository repository = repositoryRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Repository not found"));
            
            return ResponseEntity.ok(codeMetricRepository.findDistinctMetricTypesByRepository(repository));
        });
    }

    @GetMapping("/repositories/{id}/metrics/{metricType}")
    public Mono<ResponseEntity<List<CodeMetric>>> getMetricTrend(
            @PathVariable Long id,
            @PathVariable String metricType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        
        return Mono.fromCallable(() -> {
            Repository repository = repositoryRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Repository not found"));
            
            LocalDateTime start = startDate != null ? startDate : LocalDateTime.now().minusDays(30);
            LocalDateTime end = endDate != null ? endDate : LocalDateTime.now();
            
            List<CodeMetric> metrics = codeMetricRepository.findMetricTrend(repository, metricType, start, end);
            return ResponseEntity.ok(metrics);
        });
    }

    @GetMapping("/dashboard")
    public Mono<ResponseEntity<Map<String, Object>>> getDashboardData() {
        return Mono.fromCallable(() -> {
            Map<String, Object> dashboard = new HashMap<>();
            
            long activeRepos = repositoryRepository.countByStatus(Repository.RepositoryStatus.ACTIVE);
            long analyzingRepos = repositoryRepository.countByStatus(Repository.RepositoryStatus.ANALYZING);
            
            LocalDateTime recentTime = LocalDateTime.now().minusHours(24);
            List<CodeMetric> recentMetrics = codeMetricRepository.findRecentMetrics(recentTime);
            
            dashboard.put("activeRepositories", activeRepos);
            dashboard.put("analyzingRepositories", analyzingRepos);
            dashboard.put("recentAnalyses", recentMetrics.size());
            dashboard.put("lastUpdated", LocalDateTime.now());
            
            return ResponseEntity.ok(dashboard);
        });
    }

    @GetMapping("/repositories/{id}/advanced-trends")
    public Mono<ResponseEntity<Map<String, Object>>> getAdvancedTrends(
            @PathVariable Long id,
            @RequestParam(defaultValue = "30") int days) {
        
        return Mono.fromCallable(() -> {
            Repository repository = repositoryRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Repository not found"));
            return repository;
        }).flatMap(repo -> trendAnalysisService.getRepositoryTrends(repo, days))
          .map(ResponseEntity::ok);
    }

    @GetMapping("/repositories/{id}/quality-gates")
    public Mono<ResponseEntity<Map<String, Double>>> getQualityGates(@PathVariable Long id) {
        return Mono.fromCallable(() -> {
            Repository repository = repositoryRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Repository not found"));
            return repository;
        }).flatMap(trendAnalysisService::getQualityGates)
          .map(ResponseEntity::ok);
    }

    @GetMapping("/repositories/{id}/metrics/{metricType}/timeseries")
    public Flux<CodeMetric> getMetricTimeSeries(
            @PathVariable Long id,
            @PathVariable String metricType,
            @RequestParam(defaultValue = "30") int days) {
        
        return Mono.fromCallable(() -> {
            Repository repository = repositoryRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Repository not found"));
            return repository;
        }).flatMapMany(repo -> trendAnalysisService.getMetricTimeSeries(repo, metricType, days));
    }

    @PostMapping("/repositories/compare")
    public Mono<ResponseEntity<Map<String, Object>>> compareRepositories(
            @RequestBody List<Long> repositoryIds,
            @RequestParam(defaultValue = "30") int days) {
        
        return Mono.fromCallable(() -> {
            List<Repository> repositories = repositoryRepository.findAllById(repositoryIds);
            if (repositories.size() != repositoryIds.size()) {
                throw new RuntimeException("Some repositories not found");
            }
            return repositories;
        }).flatMap(repos -> trendAnalysisService.compareRepositories(repos, days))
          .map(ResponseEntity::ok);
    }

    @GetMapping("/real-time/active-analyses")
    public Mono<ResponseEntity<Map<String, Object>>> getActiveAnalyses() {
        return Mono.fromCallable(() -> {
            long runningAnalyses = analysisResultRepository.countByStatus(CodeAnalysisResult.AnalysisStatus.RUNNING);
            long queuedAnalyses = analysisResultRepository.countByStatus(CodeAnalysisResult.AnalysisStatus.QUEUED);
            long completedToday = analysisResultRepository.countCompletedSince(LocalDateTime.now().minusHours(24));
            
            Map<String, Object> realTimeData = new HashMap<>();
            realTimeData.put("running", runningAnalyses);
            realTimeData.put("queued", queuedAnalyses);
            realTimeData.put("completed_today", completedToday);
            realTimeData.put("timestamp", LocalDateTime.now());
            
            return ResponseEntity.ok(realTimeData);
        });
    }
}