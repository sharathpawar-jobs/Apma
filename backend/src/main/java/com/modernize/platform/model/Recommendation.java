package com.modernize.platform.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "recommendations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Recommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    private RecommendationCategory category;

    @Enumerated(EnumType.STRING)
    private Priority priority;

    @Column(name = "effort_estimate")
    private String effortEstimate;

    @Column(name = "aws_services")
    private String awsServices;

    @Column(name = "is_automated")
    @Builder.Default
    private Boolean isAutomated = false;

    @Column(name = "sort_order")
    private Integer sortOrder;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public enum RecommendationCategory {
        COMPUTE, DATABASE, STORAGE, NETWORKING, SECURITY, MONITORING, CICD, CONTAINERIZATION, CACHE, PERFORMANCE, ARCHITECTURE, COST, MIGRATION, OTHER
    }

    public enum Priority {
        LOW, MEDIUM, HIGH, CRITICAL
    }
}
