package com.codeanalysis.codereview.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Map;

@Entity
@Table(name = "code_analysis_results")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodeAnalysisResult {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pull_request_id", nullable = false)
    private PullRequest pullRequest;

    @Enumerated(EnumType.STRING)
    @Column(name = "analysis_type", nullable = false)
    private AnalysisType analysisType;

    @Column(name = "quality_score")
    private Double qualityScore;

    @Column(name = "code_coverage")
    private Double codeCoverage;

    @Column(name = "lines_of_code")
    private Integer linesOfCode;

    @Column(name = "cyclomatic_complexity")
    private Integer cyclomaticComplexity;

    @Column(name = "technical_debt_minutes")
    private Integer technicalDebtMinutes;

    @Column(name = "bugs_count")
    private Integer bugsCount;

    @Column(name = "vulnerabilities_count")
    private Integer vulnerabilitiesCount;

    @Column(name = "code_smells_count")
    private Integer codeSmellsCount;

    @Column(name = "duplicated_lines")
    private Integer duplicatedLines;

    @ElementCollection
    @CollectionTable(name = "analysis_issues", joinColumns = @JoinColumn(name = "analysis_result_id"))
    @MapKeyColumn(name = "issue_type")
    @Column(name = "issue_count")
    private Map<String, Integer> issueBreakdown;

    @Column(name = "sonarqube_project_key")
    private String sonarqubeProjectKey;

    @Enumerated(EnumType.STRING)
    private AnalysisStatus status;

    @Column(name = "analysis_started_at")
    private LocalDateTime analysisStartedAt;

    @Column(name = "analysis_completed_at")
    private LocalDateTime analysisCompletedAt;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @PrePersist
    protected void onCreate() {
        analysisStartedAt = LocalDateTime.now();
        if (status == null) {
            status = AnalysisStatus.PENDING;
        }
    }

    public enum AnalysisType {
        SONARQUBE, CUSTOM_RULES, SECURITY_SCAN, DEPENDENCY_CHECK
    }

    public enum AnalysisStatus {
        PENDING, RUNNING, COMPLETED, FAILED
    }
}