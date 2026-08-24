package com.modernize.platform.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "projects")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "repository_url", nullable = false)
    private String repositoryUrl;

    @Column(name = "branch")
    @Builder.Default
    private String branch = "main";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ProjectStatus status = ProjectStatus.CREATED;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_technology")
    private SourceTechnology sourceTechnology;

    // The single source of truth for which AWS compute platform this project
    // targets - every downstream screen (assessment, architecture diagram,
    // modernization map, terraform generation) branches off this one value
    // instead of each re-deciding "ECS" independently. Defaults to
    // ECS_FARGATE so existing rows/behavior are unaffected.
    @Enumerated(EnumType.STRING)
    @Column(name = "target_platform", nullable = false)
    @Builder.Default
    private ComputePlatform targetPlatform = ComputePlatform.ECS_FARGATE;

    // Safe, truncated summary of why the pipeline last failed (never a raw
    // stack trace - see GitAnalyzerService/AIAssessmentService catch sites).
    // Cleared when a retry is triggered.
    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    // Per-project GitHub credentials (P0 security fix - replaces a single
    // shared token used for every clone). Set once at creation time from
    // the requester's role: true means "use the platform's shared
    // GITHUB_TOKEN" (admin/internal-testing only); false/null means this
    // project's own repositoryTokenEncrypted (if any) must be used instead -
    // never falls back to the shared token. See GitAnalyzerService.cloneRepository.
    @Column(name = "use_shared_credential")
    private Boolean useSharedCredential;

    // AES-256-GCM ciphertext of a customer-supplied PAT (see
    // CredentialEncryptionService). Null means no token was supplied (fine
    // for public repos). Never decrypted except immediately before a clone,
    // and never exposed via ProjectResponse.
    @Column(name = "repository_token_encrypted", columnDefinition = "TEXT")
    private String repositoryTokenEncrypted;

    // Real, honest tracking of whether a Terraform "Deployment-Ready Package"
    // has been generated for this project - APMA never deploys, so these
    // record generation/validation facts only, never a deployment outcome.
    // Set once, for real, at the end of a successful TerraformService.generateTerraform()
    // call (see TerraformService) - never fabricated.
    @Column(name = "terraform_generated_at")
    private LocalDateTime terraformGeneratedAt;

    @Column(name = "terraform_resource_count")
    private Integer terraformResourceCount;

    @Column(name = "terraform_validated")
    private Boolean terraformValidated;

    // The authoritative target-infrastructure record for this project - the
    // single source of truth Architecture/Cost/Terraform/Dashboard/Report all
    // read from (see InfrastructureConfigService). Null until the user first
    // saves a change; InfrastructureConfigService.getConfig() merges it over
    // InfrastructureConfig.defaultsFor(targetPlatform, ...) so absent/new
    // fields never surface as null to callers.
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "infrastructure_config", columnDefinition = "jsonb")
    private Map<String, Object> infrastructureConfig;

    @Column(name = "owner_id")
    private String ownerId;
    private String ownerEmail;
    private String visibility = "PRIVATE";

    @Column(name = "organization_id")
    private String organizationId;

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<AnalysisResult> analysisResults = new ArrayList<>();

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Assessment> assessments = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Ends at ASSESSED - APMA's own pipeline stops at generating a
    // Deployment-Ready Package (see Project.terraformGeneratedAt above), it
    // never deploys, so there is no PLANNING/DEPLOYING/DEPLOYED status here.
    public enum ProjectStatus {
        CREATED, CLONING, ANALYZING, ANALYZED, ASSESSING, ASSESSED, FAILED
    }

    public enum SourceTechnology {
        JAVA_LEGACY, DOTNET_FRAMEWORK, COBOL, PHP, PYTHON_LEGACY, NODEJS_LEGACY
    }

    public enum ComputePlatform {
        ECS_FARGATE, ECS_EC2, EKS, LAMBDA, EC2
    }
}
