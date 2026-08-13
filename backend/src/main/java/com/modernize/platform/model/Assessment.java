package com.modernize.platform.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "assessments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Assessment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Enumerated(EnumType.STRING)
    @Column(name = "modernization_strategy")
    private ModernizationStrategy modernizationStrategy;

    @Column(name = "readiness_score")
    private Double readinessScore;

    @Column(name = "estimated_effort_weeks")
    private Integer estimatedEffortWeeks;

    @Column(name = "risk_level")
    @Enumerated(EnumType.STRING)
    private RiskLevel riskLevel;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "target_architecture", columnDefinition = "jsonb")
    private Map<String, Object> targetArchitecture;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "migration_phases", columnDefinition = "jsonb")
    private List<Map<String, Object>> migrationPhases;

    // Executive Dashboard: overallModernizationScore, microservicesReadiness,
    // containerizationReadiness, kubernetesReadiness, securityScore,
    // codeQualityScore, devOpsReadiness, iacReadiness, cloudNativeReadiness.
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "scores", columnDefinition = "jsonb")
    private Map<String, Object> scores;

    // The interpretive half of the 19-category assessment that doesn't already
    // have a dedicated column: monolith classification, microservices
    // decomposition candidates, containerization/K8s/security/API/DevOps/IaC
    // narrative, risk tiers, AI modernization opportunities, and
    // awsServicesRecommended (the enum-constrained list TerraformService reads
    // to decide which additional modules to generate).
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detailed_findings", columnDefinition = "jsonb")
    private Map<String, Object> detailedFindings;

    // Output of a second, isolated Bedrock call: per-candidate microservices
    // detail, structured code-quality findings, and richer per-phase roadmap.
    // Deliberately best-effort - null when that call fails or hasn't run,
    // which must never fail the base assessment above.
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "deep_findings", columnDefinition = "jsonb")
    private Map<String, Object> deepFindings;

    @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Recommendation> recommendations = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public enum ModernizationStrategy {
        REHOST, REPLATFORM, REFACTOR, REARCHITECT, REBUILD, REPLACE
    }

    public enum RiskLevel {
        LOW, MEDIUM, HIGH, CRITICAL
    }
}
