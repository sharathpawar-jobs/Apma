package com.apma.entity;

import com.apma.enums.SectionStatus;
import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "report_sections",
       uniqueConstraints = @UniqueConstraint(columnNames = {"report_id", "section_key"}))
public class ReportSection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    private Report report;

    @Column(name = "section_key", nullable = false, length = 50)
    private String sectionKey;

    @Column(name = "section_title", nullable = false, length = 200)
    private String sectionTitle;

    @Column(name = "section_order", nullable = false)
    private Integer sectionOrder;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "content_format", nullable = false, length = 20)
    private String contentFormat = "MARKDOWN";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SectionStatus status = SectionStatus.PENDING;

    @Column(name = "retry_count", nullable = false)
    private Integer retryCount = 0;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "input_tokens")
    private Integer inputTokens = 0;

    @Column(name = "output_tokens")
    private Integer outputTokens = 0;

    @Column(name = "generation_time_ms")
    private Long generationTimeMs = 0L;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "started_at")
    private OffsetDateTime startedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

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
        this.status = SectionStatus.GENERATING;
        this.startedAt = OffsetDateTime.now();
    }

    public void markCompleted(String generatedContent, int inputTkns, int outputTkns, long timeMs) {
        this.status = SectionStatus.COMPLETED;
        this.content = generatedContent;
        this.inputTokens = inputTkns;
        this.outputTokens = outputTkns;
        this.generationTimeMs = timeMs;
        this.completedAt = OffsetDateTime.now();
    }

    public void markFailed(String error) {
        this.status = SectionStatus.FAILED;
        this.errorMessage = error;
        this.retryCount++;
    }

    public boolean canRetry(int maxRetries) {
        return this.retryCount < maxRetries;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public Report getReport() { return report; }
    public void setReport(Report report) { this.report = report; }
    public String getSectionKey() { return sectionKey; }
    public void setSectionKey(String sectionKey) { this.sectionKey = sectionKey; }
    public String getSectionTitle() { return sectionTitle; }
    public void setSectionTitle(String sectionTitle) { this.sectionTitle = sectionTitle; }
    public Integer getSectionOrder() { return sectionOrder; }
    public void setSectionOrder(Integer sectionOrder) { this.sectionOrder = sectionOrder; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getContentFormat() { return contentFormat; }
    public void setContentFormat(String contentFormat) { this.contentFormat = contentFormat; }
    public SectionStatus getStatus() { return status; }
    public void setStatus(SectionStatus status) { this.status = status; }
    public Integer getRetryCount() { return retryCount; }
    public void setRetryCount(Integer retryCount) { this.retryCount = retryCount; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public Integer getInputTokens() { return inputTokens; }
    public Integer getOutputTokens() { return outputTokens; }
    public Long getGenerationTimeMs() { return generationTimeMs; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public OffsetDateTime getStartedAt() { return startedAt; }
    public OffsetDateTime getCompletedAt() { return completedAt; }
}