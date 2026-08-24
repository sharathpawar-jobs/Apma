package com.modernize.platform.dto;

import com.modernize.platform.model.AnalysisResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisResponse {

    private UUID id;
    private UUID projectId;
    private Integer totalFiles;
    private Long totalLinesOfCode;
    private String primaryLanguage;
    private Map<String, Long> languageBreakdown;
    private Map<String, String> dependencies;
    private Map<String, Object> frameworksDetected;
    private Double complexityScore;
    private Double repositoryComplexityScore;
    private String databaseType;
    private Boolean hasTests;
    private Double testCoveragePercent;
    private Object apiEndpoints;
    private Map<String, Object> architecturePattern;
    private LocalDateTime createdAt;

    public static AnalysisResponse fromEntity(AnalysisResult result) {
        return AnalysisResponse.builder()
                .id(result.getId())
                .projectId(result.getProject().getId())
                .totalFiles(result.getTotalFiles())
                .totalLinesOfCode(result.getTotalLinesOfCode())
                .primaryLanguage(result.getPrimaryLanguage())
                .languageBreakdown(result.getLanguageBreakdown())
                .dependencies(result.getDependencies())
                .frameworksDetected(result.getFrameworksDetected())
                .complexityScore(result.getComplexityScore())
                .repositoryComplexityScore(result.getRepositoryComplexityScore())
                .databaseType(result.getDatabaseType())
                .hasTests(result.getHasTests())
                .testCoveragePercent(result.getTestCoveragePercent())
                .apiEndpoints(result.getApiEndpoints())
                .architecturePattern(result.getArchitecturePattern())
                .createdAt(result.getCreatedAt())
                .build();
    }
}
