package com.modernize.platform.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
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

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Deployment> deployments = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum ProjectStatus {
        CREATED, CLONING, ANALYZING, ANALYZED, ASSESSING, ASSESSED,
        PLANNING, PLANNED, DEPLOYING, DEPLOYED, FAILED
    }

    public enum SourceTechnology {
        JAVA_LEGACY, DOTNET_FRAMEWORK, COBOL, PHP, PYTHON_LEGACY, NODEJS_LEGACY
    }
}
