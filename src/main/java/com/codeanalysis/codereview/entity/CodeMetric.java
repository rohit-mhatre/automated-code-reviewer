package com.codeanalysis.codereview.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

@Entity
@Table(name = "code_metrics")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodeMetric {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "repository_id", nullable = false)
    private Repository repository;

    @Column(name = "metric_type", nullable = false)
    private String metricType;

    @Column(name = "metric_value", nullable = false)
    private Double metricValue;

    @Column(name = "measurement_date", nullable = false)
    private LocalDateTime measurementDate;

    @Column(name = "commit_hash")
    private String commitHash;

    @Column(name = "branch_name")
    private String branchName;

    @PrePersist
    protected void onCreate() {
        if (measurementDate == null) {
            measurementDate = LocalDateTime.now();
        }
    }
}