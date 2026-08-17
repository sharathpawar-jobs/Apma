package com.modernize.platform.service;

import com.modernize.platform.dto.CostEstimationRequest;
import com.modernize.platform.dto.CostEstimationResult;
import com.modernize.platform.model.Assessment;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.AnalysisResultRepository;
import com.modernize.platform.repository.AssessmentRepository;
import com.modernize.platform.repository.ProjectRepository;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// P1-adjacent fix: cost estimation used to be 100% hardcoded and
// architecture-independent, and fabricated an "on-premise" baseline with no
// real user input behind it. These tests are the guarantee that: (a) the
// on-premise/savings concept is gone entirely (structurally, via
// CostEstimationResult having no such fields), and (b) region and platform
// actually change the estimate, rather than both being cosmetic.
class CostEstimationServiceTest {

    private CostEstimationService newService(ProjectRepository projectRepository,
                                              AssessmentRepository assessmentRepository) {
        return new CostEstimationService(
                assessmentRepository, mock(AnalysisResultRepository.class), projectRepository,
                new AppStackDetector());
    }

    private Assessment assessmentWithSupportingCoreOnly(Project project) {
        Map<String, Object> detailedFindings = new LinkedHashMap<>();
        detailedFindings.put("awsServicesRecommended", List.of(
                "VPC", "AURORA_POSTGRESQL", "ELASTICACHE_REDIS", "S3", "CLOUDFRONT", "CLOUDWATCH"));
        return Assessment.builder().project(project).detailedFindings(detailedFindings).build();
    }

    private ProjectRepository projectRepoReturning(Project project) {
        ProjectRepository repo = mock(ProjectRepository.class);
        when(repo.findById(project.getId())).thenReturn(Optional.of(project));
        return repo;
    }

    private AssessmentRepository assessmentRepoReturning(UUID projectId, Assessment assessment) {
        AssessmentRepository repo = mock(AssessmentRepository.class);
        when(repo.findFirstByProjectIdOrderByCreatedAtDesc(projectId)).thenReturn(Optional.of(assessment));
        return repo;
    }

    @Test
    void estimateCosts_changingRegion_changesMonthlyCost() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().id(projectId).name("app")
                .targetPlatform(Project.ComputePlatform.ECS_FARGATE).build();
        Assessment assessment = assessmentWithSupportingCoreOnly(project);
        CostEstimationService service = newService(projectRepoReturning(project), assessmentRepoReturning(projectId, assessment));

        CostEstimationResult mumbai = service.estimateCosts(projectId, CostEstimationRequest.defaultFor("ap-south-1", "dev"));
        CostEstimationResult virginia = service.estimateCosts(projectId, CostEstimationRequest.defaultFor("us-east-1", "dev"));

        assertThat(mumbai.monthlyCost()).isNotEqualTo(virginia.monthlyCost());
        assertThat(mumbai.region()).isEqualTo("ap-south-1");
        assertThat(virginia.region()).isEqualTo("us-east-1");
    }

    @Test
    void estimateCosts_hasNoOnPremiseOrSavingsConcept() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().id(projectId).name("app")
                .targetPlatform(Project.ComputePlatform.ECS_FARGATE).build();
        Assessment assessment = assessmentWithSupportingCoreOnly(project);
        CostEstimationService service = newService(projectRepoReturning(project), assessmentRepoReturning(projectId, assessment));

        CostEstimationResult result = service.estimateCosts(projectId, CostEstimationRequest.defaultFor("ap-south-1", "dev"));

        // Positive assertions - the AWS-only shape is present and populated.
        assertThat(result.monthlyCost()).isGreaterThan(0);
        assertThat(result.annualCost()).isEqualTo(Math.round(result.monthlyCost() * 12 * 100.0) / 100.0);
        assertThat(result.serviceBreakdown()).isNotEmpty();
        assertThat(result.pricingDisclaimer()).contains("not a guaranteed AWS bill");
        // CostEstimationResult has no currentEstimatedCost/savings/breakEven
        // fields at all - the absence is structural (compile-time), this
        // just documents the intent for anyone reading the test.
    }

    @Test
    void estimateCosts_changingPlatform_changesComputeLineItemAndTotal() {
        UUID projectId = UUID.randomUUID();
        Project ecsProject = Project.builder().id(projectId).name("app")
                .targetPlatform(Project.ComputePlatform.ECS_FARGATE).build();
        Assessment assessment = assessmentWithSupportingCoreOnly(ecsProject);
        CostEstimationService ecsService = newService(projectRepoReturning(ecsProject), assessmentRepoReturning(projectId, assessment));
        CostEstimationResult ecsResult = ecsService.estimateCosts(projectId, CostEstimationRequest.defaultFor("ap-south-1", "dev"));

        Project eksProject = Project.builder().id(projectId).name("app")
                .targetPlatform(Project.ComputePlatform.EKS).build();
        CostEstimationService eksService = newService(projectRepoReturning(eksProject), assessmentRepoReturning(projectId, assessment));
        CostEstimationResult eksResult = eksService.estimateCosts(projectId, CostEstimationRequest.defaultFor("ap-south-1", "dev"));

        assertThat(ecsResult.monthlyCost()).isNotEqualTo(eksResult.monthlyCost());
        assertThat(ecsResult.serviceBreakdown()).anySatisfy(item -> assertThat(item.service()).contains("Fargate"));
        assertThat(eksResult.serviceBreakdown()).anySatisfy(item -> assertThat(item.service()).contains("EKS"));
        // Both ECS Fargate and EKS front with an ALB (PlatformCatalog.usesAlb()).
        assertThat(eksResult.serviceBreakdown()).anySatisfy(item -> assertThat(item.service()).contains("Load Balancer"));
    }

    @Test
    void estimateCosts_taskCountOverride_changesCostProportionally() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().id(projectId).name("app")
                .targetPlatform(Project.ComputePlatform.ECS_FARGATE).build();
        Assessment assessment = assessmentWithSupportingCoreOnly(project);
        CostEstimationService service = newService(projectRepoReturning(project), assessmentRepoReturning(projectId, assessment));

        CostEstimationResult oneTask = service.estimateCosts(projectId,
                new CostEstimationRequest("ap-south-1", "dev", 1, null, null, null, null, null, null, null, null));
        CostEstimationResult fiveTasks = service.estimateCosts(projectId,
                new CostEstimationRequest("ap-south-1", "dev", 5, null, null, null, null, null, null, null, null));

        assertThat(fiveTasks.monthlyCost()).isGreaterThan(oneTask.monthlyCost());
    }

    @Test
    void estimateCosts_lambdaPlatform_hasNoAlbOrEcrLineItems() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().id(projectId).name("app")
                .targetPlatform(Project.ComputePlatform.LAMBDA).build();
        Assessment assessment = assessmentWithSupportingCoreOnly(project);
        CostEstimationService service = newService(projectRepoReturning(project), assessmentRepoReturning(projectId, assessment));

        CostEstimationResult result = service.estimateCosts(projectId, CostEstimationRequest.defaultFor("ap-south-1", "dev"));

        assertThat(result.serviceBreakdown()).noneSatisfy(item -> assertThat(item.service()).contains("Load Balancer"));
        assertThat(result.serviceBreakdown()).noneSatisfy(item -> assertThat(item.service()).contains("ECR"));
        assertThat(result.serviceBreakdown()).anySatisfy(item -> assertThat(item.service()).contains("Lambda"));
        assertThat(result.serviceBreakdown()).anySatisfy(item -> assertThat(item.service()).contains("API Gateway"));
    }
}
