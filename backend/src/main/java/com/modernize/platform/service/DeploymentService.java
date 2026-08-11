package com.modernize.platform.service;

import com.modernize.platform.dto.DeploymentRequest;
import com.modernize.platform.dto.DeploymentResponse;
import com.modernize.platform.exception.ResourceNotFoundException;
import com.modernize.platform.model.Deployment;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.DeploymentRepository;
import com.modernize.platform.repository.ProjectRepository;
import com.modernize.platform.security.RBACService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeploymentService {

    private final DeploymentRepository deploymentRepository;
    private final ProjectRepository projectRepository;
    private final TerraformService terraformService;
    private final RBACService rbacService;

    @Transactional
    public DeploymentResponse createDeployment(DeploymentRequest request) {
        Project project = projectRepository.findById(request.getProjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project", request.getProjectId()));

        Deployment deployment = Deployment.builder()
                .project(project)
                .status(Deployment.DeploymentStatus.PENDING)
                .environment(request.getEnvironment())
                .build();

        Deployment saved = deploymentRepository.save(deployment);
        log.info("Deployment created: {} for project: {}", saved.getId(), project.getId());

        // Trigger async deployment
        executePlanAsync(saved.getId());

        return DeploymentResponse.fromEntity(saved);
    }

    @Async
    @Transactional
    public void executePlanAsync(UUID deploymentId) {
        Deployment deployment = deploymentRepository.findById(deploymentId).orElse(null);
        if (deployment == null) return;

        try {
            deployment.setStatus(Deployment.DeploymentStatus.PLANNING);
            deployment.setStartedAt(LocalDateTime.now());
            deploymentRepository.save(deployment);

            // Generate terraform
            Map<String, String> tfFiles = terraformService.generateTerraform(
                    deployment.getProject().getId(), deployment.getEnvironment());

            // In a real implementation, this would:
            // 1. Write tf files to S3
            // 2. Trigger a CodeBuild job to run terraform plan
            // 3. Wait for approval
            // 4. Run terraform apply

            deployment.setStatus(Deployment.DeploymentStatus.PLAN_READY);
            deployment.setResourceOutputs(Map.of(
                    "terraform_files_generated", tfFiles.size(),
                    "modules_used", List.of("vpc", "ecs", "ecr", "alb", "rds")
            ));
            deploymentRepository.save(deployment);

            log.info("Deployment plan ready: {}", deploymentId);
        } catch (Exception e) {
            log.error("Deployment planning failed: {}", deploymentId, e);
            deployment.setStatus(Deployment.DeploymentStatus.FAILED);
            deployment.setErrorMessage(e.getMessage());
            deploymentRepository.save(deployment);
        }
    }

    @Transactional
    public DeploymentResponse applyDeployment(UUID deploymentId) {
        Deployment deployment = deploymentRepository.findById(deploymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Deployment", deploymentId));

        if (!rbacService.canWriteProject(deployment.getProject().getId().toString())) {
            throw new AccessDeniedException("Not authorized to apply this deployment");
        }

        if (deployment.getStatus() != Deployment.DeploymentStatus.PLAN_READY) {
            throw new IllegalStateException("Deployment must be in PLAN_READY state to apply");
        }

        deployment.setStatus(Deployment.DeploymentStatus.APPLYING);
        deploymentRepository.save(deployment);

        // In production, this triggers terraform apply via CodeBuild
        // For now, simulate success
        deployment.setStatus(Deployment.DeploymentStatus.DEPLOYED);
        deployment.setCompletedAt(LocalDateTime.now());
        deployment.setAlbDnsName(String.format("%s-%s-alb.us-east-1.elb.amazonaws.com",
                deployment.getProject().getName().toLowerCase().replaceAll("[^a-z0-9]", "-"),
                deployment.getEnvironment()));
        deployment.setEcsClusterArn(String.format("arn:aws:ecs:us-east-1:123456789012:cluster/%s-%s",
                deployment.getProject().getName().toLowerCase().replaceAll("[^a-z0-9]", "-"),
                deployment.getEnvironment()));

        Project project = deployment.getProject();
        project.setStatus(Project.ProjectStatus.DEPLOYED);
        projectRepository.save(project);

        return DeploymentResponse.fromEntity(deploymentRepository.save(deployment));
    }

    @Transactional(readOnly = true)
    public List<DeploymentResponse> getDeploymentsByProject(UUID projectId) {
        return deploymentRepository.findByProjectIdOrderByCreatedAtDesc(projectId).stream()
                .map(DeploymentResponse::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public DeploymentResponse getDeployment(UUID id) {
        Deployment deployment = deploymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Deployment", id));
        if (!rbacService.canReadProject(deployment.getProject().getId().toString())) {
            throw new AccessDeniedException("Not authorized to view this deployment");
        }
        return DeploymentResponse.fromEntity(deployment);
    }
}
