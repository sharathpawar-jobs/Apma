package com.modernize.platform.service;

import com.modernize.platform.dto.TerraformGenerationResult;
import com.modernize.platform.model.AnalysisResult;
import com.modernize.platform.model.Assessment;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.AnalysisResultRepository;
import com.modernize.platform.repository.AssessmentRepository;
import com.modernize.platform.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// P1-adjacent fix: Terraform generation used to be 100% independent of
// Project.targetPlatform (always emitted an ECS Fargate stack regardless of
// selection). These tests are the actual "zero mismatch" guarantee for the
// backend half of that fix - for every platform, the generated Terraform
// must pass both the static validator and the architecture-to-Terraform
// traceability check with no REVIEW_REQUIRED rows.
class TerraformServiceTest {

    private TerraformService newService(ProjectRepository projectRepository,
                                         AssessmentRepository assessmentRepository,
                                         AnalysisResultRepository analysisResultRepository) {
        InfrastructureConfigService infrastructureConfigService = new InfrastructureConfigService(
                projectRepository, new com.fasterxml.jackson.databind.ObjectMapper());
        return new TerraformService(
                projectRepository, assessmentRepository, analysisResultRepository,
                new AppStackDetector(), new DockerfileService(), mock(CostEstimationService.class),
                infrastructureConfigService);
    }

    private Assessment assessmentWithSupportingCoreOnly(Project project) {
        Map<String, Object> detailedFindings = new LinkedHashMap<>();
        detailedFindings.put("awsServicesRecommended", java.util.List.of(
                "VPC", "AURORA_POSTGRESQL", "ELASTICACHE_REDIS", "S3", "CLOUDFRONT", "CLOUDWATCH"));
        return Assessment.builder()
                .project(project)
                .detailedFindings(detailedFindings)
                .build();
    }

    @ParameterizedTest
    @EnumSource(Project.ComputePlatform.class)
    void generateTerraform_forEveryPlatform_passesValidationWithNoReviewRequiredRows(
            Project.ComputePlatform platform) {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder()
                .id(projectId)
                .name("legacy-app")
                .repositoryUrl("https://github.com/example/legacy-app.git")
                .targetPlatform(platform)
                .build();
        Assessment assessment = assessmentWithSupportingCoreOnly(project);

        ProjectRepository projectRepository = mock(ProjectRepository.class);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AssessmentRepository assessmentRepository = mock(AssessmentRepository.class);
        when(assessmentRepository.findFirstByProjectIdOrderByCreatedAtDesc(projectId))
                .thenReturn(Optional.of(assessment));

        AnalysisResultRepository analysisResultRepository = mock(AnalysisResultRepository.class);
        when(analysisResultRepository.findFirstByProjectIdOrderByCreatedAtDesc(projectId))
                .thenReturn(Optional.of(AnalysisResult.builder().project(project).build()));

        TerraformService service = newService(projectRepository, assessmentRepository, analysisResultRepository);

        TerraformGenerationResult result = service.generateTerraform(projectId, "dev");

        assertThat(result.validation().status()).as("static validation status for %s", platform).isEqualTo("PASS");
        assertThat(result.architectureConsistent()).as("architecture-consistent flag for %s", platform).isTrue();
        assertThat(result.traceabilityMatrix())
                .as("traceability matrix for %s", platform)
                .isNotEmpty()
                .allSatisfy(row -> assertThat(row.status()).isEqualTo("OK"));
    }

    @Test
    void generateTerraform_ecsFargate_doesNotReferenceEksOrLambdaModules() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder()
                .id(projectId)
                .name("legacy-app")
                .repositoryUrl("https://github.com/example/legacy-app.git")
                .targetPlatform(Project.ComputePlatform.ECS_FARGATE)
                .build();
        Assessment assessment = assessmentWithSupportingCoreOnly(project);

        ProjectRepository projectRepository = mock(ProjectRepository.class);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        AssessmentRepository assessmentRepository = mock(AssessmentRepository.class);
        when(assessmentRepository.findFirstByProjectIdOrderByCreatedAtDesc(projectId))
                .thenReturn(Optional.of(assessment));
        AnalysisResultRepository analysisResultRepository = mock(AnalysisResultRepository.class);
        when(analysisResultRepository.findFirstByProjectIdOrderByCreatedAtDesc(projectId))
                .thenReturn(Optional.of(AnalysisResult.builder().project(project).build()));

        TerraformService service = newService(projectRepository, assessmentRepository, analysisResultRepository);
        TerraformGenerationResult result = service.generateTerraform(projectId, "dev");

        String allFiles = String.join("\n", result.files().values());
        assertThat(allFiles).doesNotContain("terraform-modules/eks\"");
        assertThat(allFiles).doesNotContain("terraform-modules/api-gateway\"");
        assertThat(allFiles).contains("terraform-modules/ecs\"");
    }

    @Test
    void generateTerraform_lambda_doesNotReferenceEcsOrEksModulesAndHasNoDockerfile() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder()
                .id(projectId)
                .name("legacy-app")
                .repositoryUrl("https://github.com/example/legacy-app.git")
                .targetPlatform(Project.ComputePlatform.LAMBDA)
                .build();
        Assessment assessment = assessmentWithSupportingCoreOnly(project);

        ProjectRepository projectRepository = mock(ProjectRepository.class);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        AssessmentRepository assessmentRepository = mock(AssessmentRepository.class);
        when(assessmentRepository.findFirstByProjectIdOrderByCreatedAtDesc(projectId))
                .thenReturn(Optional.of(assessment));
        AnalysisResultRepository analysisResultRepository = mock(AnalysisResultRepository.class);
        when(analysisResultRepository.findFirstByProjectIdOrderByCreatedAtDesc(projectId))
                .thenReturn(Optional.of(AnalysisResult.builder().project(project).build()));

        TerraformService service = newService(projectRepository, assessmentRepository, analysisResultRepository);
        TerraformGenerationResult result = service.generateTerraform(projectId, "dev");

        String allFiles = String.join("\n", result.files().values());
        assertThat(allFiles).doesNotContain("terraform-modules/ecs\"");
        assertThat(allFiles).doesNotContain("terraform-modules/ecs-ec2\"");
        assertThat(allFiles).doesNotContain("terraform-modules/eks\"");
        assertThat(result.files()).doesNotContainKey("Dockerfile");
        assertThat(result.files()).containsKey("lambda-src/handler.py");
    }
}
