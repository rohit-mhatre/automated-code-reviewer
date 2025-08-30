package com.codeanalysis.codereview.service;

import com.codeanalysis.codereview.entity.CodeMetric;
import com.codeanalysis.codereview.entity.Repository;
import com.codeanalysis.codereview.repository.CodeMetricRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class TrendAnalysisService {
    
    private final CodeMetricRepository codeMetricRepository;
    
    public Mono<Map<String, Object>> getRepositoryTrends(Repository repository, int days) {
        LocalDateTime startDate = LocalDateTime.now().minusDays(days);
        LocalDateTime endDate = LocalDateTime.now();
        
        return Mono.fromCallable(() -> {
            List<CodeMetric> metrics = codeMetricRepository.findByRepositoryAndDateRange(
                repository, startDate, endDate);
            
            Map<String, Object> trends = new HashMap<>();
            
            List<String> metricTypes = codeMetricRepository.findDistinctMetricTypesByRepository(repository);
            
            for (String metricType : metricTypes) {
                List<CodeMetric> typeMetrics = metrics.stream()
                    .filter(m -> metricType.equals(m.getMetricType()))
                    .collect(Collectors.toList());
                
                if (!typeMetrics.isEmpty()) {
                    Map<String, Object> trendData = calculateTrend(typeMetrics);
                    trends.put(metricType, trendData);
                }
            }
            
            trends.put("overall_health", calculateOverallHealthScore(metrics));
            trends.put("velocity_metrics", calculateVelocityMetrics(repository, days));
            
            log.info("Generated trend analysis for repository {} covering {} days", 
                    repository.getName(), days);
            
            return trends;
        });
    }

    public Flux<CodeMetric> getMetricTimeSeries(Repository repository, String metricType, int days) {
        LocalDateTime startDate = LocalDateTime.now().minusDays(days);
        LocalDateTime endDate = LocalDateTime.now();
        
        return Flux.fromIterable(
            codeMetricRepository.findMetricTrend(repository, metricType, startDate, endDate)
        );
    }

    public Mono<Map<String, Double>> getQualityGates(Repository repository) {
        return Mono.fromCallable(() -> {
            Map<String, Double> gates = new HashMap<>();
            
            Double avgBugs = codeMetricRepository.getAverageMetricValue(repository, "bugs");
            Double avgVulnerabilities = codeMetricRepository.getAverageMetricValue(repository, "vulnerabilities");
            Double avgCoverage = codeMetricRepository.getAverageMetricValue(repository, "code_coverage");
            Double avgComplexity = codeMetricRepository.getAverageMetricValue(repository, "complexity");
            Double avgQualityScore = codeMetricRepository.getAverageMetricValue(repository, "quality_score");
            
            gates.put("bugs_threshold", avgBugs != null ? Math.min(5, Math.ceil(avgBugs * 1.2)) : 3.0);
            gates.put("vulnerabilities_threshold", avgVulnerabilities != null ? Math.min(3, Math.ceil(avgVulnerabilities * 1.1)) : 1.0);
            gates.put("coverage_threshold", avgCoverage != null ? Math.max(70.0, avgCoverage * 0.9) : 80.0);
            gates.put("complexity_threshold", avgComplexity != null ? avgComplexity * 1.3 : 15.0);
            gates.put("quality_score_threshold", avgQualityScore != null ? Math.max(70.0, avgQualityScore * 0.85) : 75.0);
            
            return gates;
        });
    }

    public Mono<Map<String, Object>> compareRepositories(List<Repository> repositories, int days) {
        return Mono.fromCallable(() -> {
            Map<String, Object> comparison = new HashMap<>();
            LocalDateTime since = LocalDateTime.now().minusDays(days);
            
            for (Repository repo : repositories) {
                List<CodeMetric> recentMetrics = codeMetricRepository.findByRepositoryAndDateRange(
                    repo, since, LocalDateTime.now());
                
                Map<String, Object> repoSummary = new HashMap<>();
                repoSummary.put("total_metrics", recentMetrics.size());
                repoSummary.put("avg_quality_score", getAverageValue(recentMetrics, "quality_score"));
                repoSummary.put("avg_coverage", getAverageValue(recentMetrics, "code_coverage"));
                repoSummary.put("avg_complexity", getAverageValue(recentMetrics, "complexity"));
                repoSummary.put("health_status", determineHealthStatus(recentMetrics));
                
                comparison.put(repo.getName(), repoSummary);
            }
            
            return comparison;
        });
    }

    private Map<String, Object> calculateTrend(List<CodeMetric> metrics) {
        Map<String, Object> trend = new HashMap<>();
        
        if (metrics.isEmpty()) {
            return trend;
        }
        
        List<Double> values = metrics.stream()
            .map(CodeMetric::getMetricValue)
            .collect(Collectors.toList());
        
        double current = values.get(values.size() - 1);
        double first = values.get(0);
        double change = current - first;
        double percentChange = first != 0 ? (change / first) * 100 : 0;
        
        trend.put("current_value", current);
        trend.put("change", change);
        trend.put("percent_change", percentChange);
        trend.put("trend_direction", change > 0 ? "increasing" : change < 0 ? "decreasing" : "stable");
        trend.put("data_points", values.size());
        trend.put("average", values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));
        
        return trend;
    }

    private Map<String, Object> calculateOverallHealthScore(List<CodeMetric> metrics) {
        Map<String, Object> health = new HashMap<>();
        
        if (metrics.isEmpty()) {
            health.put("score", 0.0);
            health.put("status", "unknown");
            return health;
        }
        
        double qualityScore = getAverageValue(metrics, "quality_score");
        double coverage = getAverageValue(metrics, "code_coverage");
        double bugs = getAverageValue(metrics, "bugs");
        double vulnerabilities = getAverageValue(metrics, "vulnerabilities");
        
        double overallScore = (qualityScore * 0.4) + (coverage * 0.3) - (bugs * 5) - (vulnerabilities * 10);
        overallScore = Math.max(0, Math.min(100, overallScore));
        
        String status;
        if (overallScore >= 80) status = "excellent";
        else if (overallScore >= 65) status = "good";
        else if (overallScore >= 50) status = "fair";
        else status = "poor";
        
        health.put("score", overallScore);
        health.put("status", status);
        health.put("factors", Map.of(
            "quality_contribution", qualityScore * 0.4,
            "coverage_contribution", coverage * 0.3,
            "bugs_penalty", bugs * 5,
            "vulnerabilities_penalty", vulnerabilities * 10
        ));
        
        return health;
    }

    private Map<String, Object> calculateVelocityMetrics(Repository repository, int days) {
        Map<String, Object> velocity = new HashMap<>();
        
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        List<CodeMetric> recentMetrics = codeMetricRepository.findRecentMetrics(since);
        
        long metricsCount = recentMetrics.stream()
            .filter(m -> m.getRepository().equals(repository))
            .count();
        
        double metricsPerDay = (double) metricsCount / days;
        
        velocity.put("metrics_per_day", metricsPerDay);
        velocity.put("total_measurements", metricsCount);
        velocity.put("analysis_frequency", determineAnalysisFrequency(metricsPerDay));
        
        return velocity;
    }

    private double getAverageValue(List<CodeMetric> metrics, String metricType) {
        return metrics.stream()
            .filter(m -> metricType.equals(m.getMetricType()))
            .mapToDouble(CodeMetric::getMetricValue)
            .average()
            .orElse(0.0);
    }

    private String determineHealthStatus(List<CodeMetric> metrics) {
        double qualityScore = getAverageValue(metrics, "quality_score");
        double coverage = getAverageValue(metrics, "code_coverage");
        
        if (qualityScore >= 80 && coverage >= 80) return "healthy";
        if (qualityScore >= 60 && coverage >= 60) return "moderate";
        return "needs_attention";
    }

    private String determineAnalysisFrequency(double metricsPerDay) {
        if (metricsPerDay >= 2) return "high";
        if (metricsPerDay >= 0.5) return "moderate";
        return "low";
    }
}