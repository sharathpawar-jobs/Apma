package com.modernize.platform.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import java.util.List;

@Entity
@Table(name = "analysis_results")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(name = "total_files")
    private Integer totalFiles;

    @Column(name = "total_lines_of_code")
    private Long totalLinesOfCode;

    @Column(name = "primary_language")
    private String primaryLanguage;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "language_breakdown", columnDefinition = "jsonb")
    private Map<String, Long> languageBreakdown;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "dependencies", columnDefinition = "jsonb")
    private Map<String, String> dependencies;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "frameworks_detected", columnDefinition = "jsonb")
    private Map<String, Object> frameworksDetected;

    @Column(name = "complexity_score")
    private Double complexityScore;

    // Evidence-based 0-100 composite (cyclomatic/cognitive complexity,
    // duplication, coupling, LOC/file density, tech-debt markers) - distinct
    // from complexityScore above (the original 1-10 heuristic, unchanged).
    // See RepositoryComplexityAnalyzer. The full breakdown/findings/hotspots
    // ride inside architecturePattern.repositoryInventory.complexityAnalysis.
    @Column(name = "repository_complexity_score")
    private Double repositoryComplexityScore;

    @Column(name = "database_type")
    private String databaseType;

    @Column(name = "has_tests")
    private Boolean hasTests;

    @Column(name = "test_coverage_percent")
    private Double testCoveragePercent;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "api_endpoints", columnDefinition = "jsonb")
    private List<Map<String, String>> apiEndpoints;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "architecture_pattern", columnDefinition = "jsonb")
    private Map<String, Object> architecturePattern;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
