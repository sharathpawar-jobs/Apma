package com.modernize.platform.dto;

import com.modernize.platform.model.Assessment;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssessmentResponse {

    private UUID id;
    private UUID projectId;
    private String modernizationStrategy;
    private Double readinessScore;
    private Integer estimatedEffortWeeks;
    private String riskLevel;
    private String summary;
    private Map<String, Object> targetArchitecture;
    private List<Map<String, Object>> migrationPhases;
    private Map<String, Object> scores;
    private Map<String, Object> detailedFindings;
    private Map<String, Object> deepFindings;
    private List<RecommendationDto> recommendations;
    private LocalDateTime createdAt;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RecommendationDto {
        private UUID id;
        private String title;
        private String description;
        private String category;
        private String priority;
        private String effortEstimate;
        private String awsServices;
        private Boolean isAutomated;
    }

    public static AssessmentResponse fromEntity(Assessment assessment) {
        return AssessmentResponse.builder()
                .id(assessment.getId())
                .projectId(assessment.getProject().getId())
                .modernizationStrategy(assessment.getModernizationStrategy() != null
                        ? assessment.getModernizationStrategy().name() : null)
                .readinessScore(assessment.getReadinessScore())
                .estimatedEffortWeeks(assessment.getEstimatedEffortWeeks())
                .riskLevel(assessment.getRiskLevel() != null ? assessment.getRiskLevel().name() : null)
                .summary(assessment.getSummary())
                .targetArchitecture(assessment.getTargetArchitecture())
                .migrationPhases(assessment.getMigrationPhases())
                .scores(assessment.getScores())
                .detailedFindings(assessment.getDetailedFindings())
                .deepFindings(assessment.getDeepFindings())
                .recommendations(assessment.getRecommendations().stream()
                        .map(r -> RecommendationDto.builder()
                                .id(r.getId())
                                .title(r.getTitle())
                                .description(r.getDescription())
                                .category(r.getCategory() != null ? r.getCategory().name() : null)
                                .priority(r.getPriority() != null ? r.getPriority().name() : null)
                                .effortEstimate(r.getEffortEstimate())
                                .awsServices(r.getAwsServices())
                                .isAutomated(r.getIsAutomated())
                                .build())
                        .collect(Collectors.toList()))
                .createdAt(assessment.getCreatedAt())
                .build();
    }
}
