package com.codeanalysis.codereview.service;

import com.codeanalysis.codereview.entity.CodeAnalysisResult;
import com.codeanalysis.codereview.entity.CodeMetric;
import com.codeanalysis.codereview.entity.PullRequest;
import com.codeanalysis.codereview.repository.CodeAnalysisResultRepository;
import com.codeanalysis.codereview.repository.CodeMetricRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class CodeAnalysisService {
    
    private final GitService gitService;
    private final SonarQubeService sonarQubeService;
    private final CodeAnalysisResultRepository analysisResultRepository;
    private final CodeMetricRepository codeMetricRepository;

    public Mono<CodeAnalysisResult> analyzePullRequest(PullRequest pullRequest) {
        log.info("Starting analysis for PR #{} in repository {}", 
                pullRequest.getPrNumber(), pullRequest.getRepository().getName());
        
        CodeAnalysisResult analysisResult = analysisResultRepository.save(
            CodeAnalysisResult.builder()
                .pullRequest(pullRequest)
                .analysisType(CodeAnalysisResult.AnalysisType.SONARQUBE)
                .status(CodeAnalysisResult.AnalysisStatus.RUNNING)
                .build()
        );
        
        final CodeAnalysisResult finalAnalysisResult = analysisResult;
        
        String projectKey = generateProjectKey(pullRequest);
        
        return gitService.cloneRepository(
                pullRequest.getRepository().getGitUrl(),
                pullRequest.getRepository().getName()
            )
            .flatMap(repoPath -> gitService.getChangedFiles(
                repoPath, 
                pullRequest.getSourceBranch(), 
                pullRequest.getTargetBranch()
            ).flatMap(changedFiles -> 
                gitService.countLinesOfCode(repoPath, changedFiles)
                    .flatMap(linesOfCode -> 
                        gitService.detectTechnologies(repoPath)
                            .flatMap(technologies -> 
                                runSonarQubeAnalysis(projectKey, repoPath, finalAnalysisResult, linesOfCode, technologies)
                            )
                    )
            ))
            .doOnError(error -> {
                log.error("Analysis failed for PR #{}", pullRequest.getPrNumber(), error);
                finalAnalysisResult.setStatus(CodeAnalysisResult.AnalysisStatus.FAILED);
                finalAnalysisResult.setErrorMessage(error.getMessage());
                finalAnalysisResult.setAnalysisCompletedAt(LocalDateTime.now());
                analysisResultRepository.save(finalAnalysisResult);
            });
    }

    private Mono<CodeAnalysisResult> runSonarQubeAnalysis(String projectKey, String projectPath, 
                                                         CodeAnalysisResult analysisResult, 
                                                         Integer linesOfCode,
                                                         List<String> technologies) {
        return sonarQubeService.createProject(projectKey, projectKey)
            .flatMap(key -> sonarQubeService.analyzeProject(key, projectPath))
            .flatMap(metrics -> sonarQubeService.waitForAnalysisCompletion(projectKey, 300)
                .flatMap(completed -> {
                    if (completed) {
                        return sonarQubeService.getProjectMetrics(projectKey)
                            .map(finalMetrics -> updateAnalysisResult(analysisResult, finalMetrics, linesOfCode));
                    } else {
                        analysisResult.setStatus(CodeAnalysisResult.AnalysisStatus.FAILED);
                        analysisResult.setErrorMessage("Analysis timeout");
                        analysisResult.setAnalysisCompletedAt(LocalDateTime.now());
                        return Mono.just(analysisResultRepository.save(analysisResult));
                    }
                })
            )
            .doOnNext(result -> saveCodeMetrics(result, technologies));
    }

    private CodeAnalysisResult updateAnalysisResult(CodeAnalysisResult result, 
                                                   Map<String, Object> metrics, 
                                                   Integer linesOfCode) {
        result.setLinesOfCode(linesOfCode);
        result.setBugsCount(getIntegerMetric(metrics, "bugs"));
        result.setVulnerabilitiesCount(getIntegerMetric(metrics, "vulnerabilities"));
        result.setCodeSmellsCount(getIntegerMetric(metrics, "code_smells"));
        result.setCodeCoverage(getDoubleMetric(metrics, "coverage"));
        result.setDuplicatedLines(getIntegerMetric(metrics, "duplicated_lines_density"));
        result.setCyclomaticComplexity(getIntegerMetric(metrics, "complexity"));
        result.setTechnicalDebtMinutes(getIntegerMetric(metrics, "sqale_index"));
        
        double qualityScore = calculateQualityScore(metrics);
        result.setQualityScore(qualityScore);
        
        result.setStatus(CodeAnalysisResult.AnalysisStatus.COMPLETED);
        result.setAnalysisCompletedAt(LocalDateTime.now());
        
        return analysisResultRepository.save(result);
    }

    private void saveCodeMetrics(CodeAnalysisResult result, List<String> technologies) {
        List<CodeMetric> metrics = List.of(
            createCodeMetric(result, "quality_score", result.getQualityScore()),
            createCodeMetric(result, "code_coverage", result.getCodeCoverage()),
            createCodeMetric(result, "technical_debt", result.getTechnicalDebtMinutes().doubleValue()),
            createCodeMetric(result, "lines_of_code", result.getLinesOfCode().doubleValue()),
            createCodeMetric(result, "complexity", result.getCyclomaticComplexity().doubleValue())
        );
        
        codeMetricRepository.saveAll(metrics);
    }

    private CodeMetric createCodeMetric(CodeAnalysisResult result, String metricType, Double value) {
        return CodeMetric.builder()
                .repository(result.getPullRequest().getRepository())
                .metricType(metricType)
                .metricValue(value)
                .measurementDate(result.getAnalysisCompletedAt())
                .commitHash(result.getPullRequest().getSourceBranch())
                .branchName(result.getPullRequest().getSourceBranch())
                .build();
    }

    private double calculateQualityScore(Map<String, Object> metrics) {
        double score = 100.0;
        
        Integer bugs = getIntegerMetric(metrics, "bugs");
        Integer vulnerabilities = getIntegerMetric(metrics, "vulnerabilities");
        Integer codeSmells = getIntegerMetric(metrics, "code_smells");
        Double coverage = getDoubleMetric(metrics, "coverage");
        
        if (bugs != null) score -= bugs * 5;
        if (vulnerabilities != null) score -= vulnerabilities * 10;
        if (codeSmells != null) score -= codeSmells * 2;
        if (coverage != null) score += (coverage - 50) * 0.5;
        
        return Math.max(0, Math.min(100, score));
    }

    private Integer getIntegerMetric(Map<String, Object> metrics, String key) {
        Object value = metrics.get(key);
        if (value instanceof Integer) return (Integer) value;
        if (value instanceof String) {
            try {
                return Integer.parseInt((String) value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private Double getDoubleMetric(Map<String, Object> metrics, String key) {
        Object value = metrics.get(key);
        if (value instanceof Double) return (Double) value;
        if (value instanceof Integer) return ((Integer) value).doubleValue();
        if (value instanceof String) {
            try {
                return Double.parseDouble((String) value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private String generateProjectKey(PullRequest pullRequest) {
        return String.format("%s-pr-%d", 
                pullRequest.getRepository().getName().replaceAll("[^a-zA-Z0-9]", "-"),
                pullRequest.getPrNumber());
    }

    public Flux<CodeAnalysisResult> getAnalysisTrends(Long repositoryId, int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        return Flux.fromIterable(analysisResultRepository.findAll())
                .filter(result -> result.getPullRequest().getRepository().getId().equals(repositoryId))
                .filter(result -> result.getAnalysisCompletedAt() != null && 
                               result.getAnalysisCompletedAt().isAfter(since))
                .filter(result -> result.getStatus() == CodeAnalysisResult.AnalysisStatus.COMPLETED);
    }
}