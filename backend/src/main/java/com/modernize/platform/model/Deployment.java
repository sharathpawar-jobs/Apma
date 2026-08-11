package com.modernize.platform.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "deployments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Deployment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private DeploymentStatus status = DeploymentStatus.PENDING;

    @Column(name = "environment")
    private String environment;

    @Column(name = "terraform_plan_url")
    private String terraformPlanUrl;

    @Column(name = "terraform_state_url")
    private String terraformStateUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "resource_outputs", columnDefinition = "jsonb")
    private Map<String, Object> resourceOutputs;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "deployed_services", columnDefinition = "jsonb")
    private Map<String, Object> deployedServices;

    @Column(name = "ecs_cluster_arn")
    private String ecsClusterArn;

    @Column(name = "alb_dns_name")
    private String albDnsName;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "initiated_by")
    private String initiatedBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum DeploymentStatus {
        PENDING, PLANNING, PLAN_READY, APPLYING, DEPLOYED, ROLLING_BACK, ROLLED_BACK, FAILED, DESTROYED
    }
}
