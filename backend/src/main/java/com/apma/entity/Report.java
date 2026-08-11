package com.apma.entity;

import com.apma.enums.ReportStatus;
import com.apma.enums.ReportType;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.*;

@Entity
@Table(name = "reports")
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(nullable = false, length = 500)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_type", nullable = false, length = 50)
    private ReportType reportType = ReportType.MODERNIZATION_ASSESSMENT;

    @Column(nullable = false)
    private Integer version = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReportStatus status = ReportStatus.QUEUED;

    @Column(name = "progress_percentage", nullable = false)
    private Integer progressPercentage = 0;

    @Column(name = "current_section", length = 100)
    private String currentSection;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "retry_count", nullable = false)
    private Integer retryCount = 0;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> sections = new LinkedHashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> metadata = new HashMap<>();

    @Column(name = "model_id", length = 100)
    private String modelId = "anthropic.claude-3-5-sonnet-20241022-v2:0";

    @Column(name = "total_input_tokens")
    private Integer totalInputTokens = 0;

    @Column(name = "total_output_tokens")
    private Integer totalOutputTokens = 0;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "started_at")
    private OffsetDateTime startedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @OneToMany(mappedBy = "report", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("sectionOrder ASC")
    private List<ReportSection> reportSections = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createdAt = OffsetDateTime.now();
        updatedAt = OffsetDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public void markGenerating() {
        this.status = ReportStatus.GENERATING;
        this.startedAt = OffsetDateTime.now();
    }

    public void markCompleted() {
        this.status = ReportStatus.COMPLETED;
        this.completedAt = OffsetDateTime.now();
        this.progressPercentage = 100;
        this.currentSection = null;
    }

    public void markFailed(String error) {
        this.status = ReportStatus.FAILED;
        this.errorMessage = error;
        this.completedAt = OffsetDateTime.now();
    }

    public void updateProgress(String sectionName, int percentage) {
        this.currentSection = sectionName;
        this.progressPercentage = percentage;
    }

    public void addTokenUsage(int inputTokens, int outputTokens) {
        this.totalInputTokens += inputTokens;
        this.totalOutputTokens += outputTokens;
    }

    public void addSection(ReportSection section) {
        reportSections.add(section);
        section.setReport(this);
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getProjectId() { return projectId; }
    public void setProjectId(UUID projectId) { this.projectId = projectId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public ReportType getReportType() { return reportType; }
    public void setReportType(ReportType reportType) { this.reportType = reportType; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public ReportStatus getStatus() { return status; }
    public void setStatus(ReportStatus status) { this.status = status; }
    public Integer getProgressPercentage() { return progressPercentage; }
    public void setProgressPercentage(Integer progressPercentage) { this.progressPercentage = progressPercentage; }
    public String getCurrentSection() { return currentSection; }
    public void setCurrentSection(String currentSection) { this.currentSection = currentSection; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public Integer getRetryCount() { return retryCount; }
    public void setRetryCount(Integer retryCount) { this.retryCount = retryCount; }
    public Map<String, Object> getSections() { return sections; }
    public void setSections(Map<String, Object> sections) { this.sections = sections; }
    public Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }
    public Integer getTotalInputTokens() { return totalInputTokens; }
    public void setTotalInputTokens(Integer totalInputTokens) { this.totalInputTokens = totalInputTokens; }
    public Integer getTotalOutputTokens() { return totalOutputTokens; }
    public void setTotalOutputTokens(Integer totalOutputTokens) { this.totalOutputTokens = totalOutputTokens; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public OffsetDateTime getStartedAt() { return startedAt; }
    public OffsetDateTime getCompletedAt() { return completedAt; }
    public List<ReportSection> getReportSections() { return reportSections; }
    public void setReportSections(List<ReportSection> reportSections) { this.reportSections = reportSections; }
}