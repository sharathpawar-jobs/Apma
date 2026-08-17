package com.modernize.platform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.modernize.platform.config.BedrockConfig;
import com.modernize.platform.model.AnalysisResult;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.AnalysisResultRepository;
import com.modernize.platform.repository.AssessmentRepository;
import com.modernize.platform.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AIAssessmentServiceTest {

    private BedrockConfig realConfig() {
        BedrockConfig config = new BedrockConfig();
        ReflectionTestUtils.setField(config, "modelId", "anthropic.claude-3-5-sonnet-20241022-v2:0");
        ReflectionTestUtils.setField(config, "maxTokens", 8000);
        ReflectionTestUtils.setField(config, "deepMaxTokens", 6000);
        ReflectionTestUtils.setField(config, "temperature", 0.3);
        ReflectionTestUtils.setField(config, "mockEnabled", false);
        return config;
    }

    private Project project(UUID id, Project.ProjectStatus status) {
        return Project.builder()
                .id(id)
                .name("legacy-app")
                .status(status)
                .targetPlatform(Project.ComputePlatform.ECS_FARGATE)
                .build();
    }

    private AnalysisResult analysis(Project project) {
        return AnalysisResult.builder()
                .project(project)
                .primaryLanguage("Java")
                .totalFiles(42)
                .totalLinesOfCode(5000L)
                .complexityScore(4.5)
                .databaseType("PostgreSQL")
                .hasTests(true)
                .frameworksDetected(Map.of("spring_boot", true))
                .build();
    }

    @Test
    void generateAssessmentAsync_whenBedrockThrows_marksProjectFailedWithReason() {
        UUID projectId = UUID.randomUUID();
        Project project = project(projectId, Project.ProjectStatus.ANALYZED);
        AnalysisResult analysis = analysis(project);

        ProjectRepository projectRepository = mock(ProjectRepository.class);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(projectRepository.existsById(projectId)).thenReturn(true);
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AnalysisResultRepository analysisResultRepository = mock(AnalysisResultRepository.class);
        when(analysisResultRepository.findFirstByProjectIdOrderByCreatedAtDesc(projectId))
                .thenReturn(Optional.of(analysis));

        BedrockRuntimeClient bedrockClient = mock(BedrockRuntimeClient.class);
        when(bedrockClient.invokeModel(any(InvokeModelRequest.class)))
                .thenThrow(SdkClientException.create("simulated transient Bedrock failure"));

        AIAssessmentService service = new AIAssessmentService(
                bedrockClient, realConfig(), projectRepository, analysisResultRepository,
                mock(AssessmentRepository.class), new ObjectMapper());

        service.generateAssessmentAsync(projectId);

        assertThat(project.getStatus()).isEqualTo(Project.ProjectStatus.FAILED);
        assertThat(project.getFailureReason()).isNotBlank();
    }

    @Test
    void generateAssessmentAsync_skipsAndNeverTouchesBedrock_whenProjectNotYetAnalyzed() {
        UUID projectId = UUID.randomUUID();
        Project project = project(projectId, Project.ProjectStatus.CREATED);

        ProjectRepository projectRepository = mock(ProjectRepository.class);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));

        BedrockRuntimeClient bedrockClient = mock(BedrockRuntimeClient.class);
        AIAssessmentService service = new AIAssessmentService(
                bedrockClient, realConfig(), projectRepository,
                mock(AnalysisResultRepository.class), mock(AssessmentRepository.class), new ObjectMapper());

        service.generateAssessmentAsync(projectId);

        assertThat(project.getStatus()).isEqualTo(Project.ProjectStatus.CREATED);
        verifyNoInteractions(bedrockClient);
    }
}
