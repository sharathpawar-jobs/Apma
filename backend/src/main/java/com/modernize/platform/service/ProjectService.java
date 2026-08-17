package com.modernize.platform.service;

import com.modernize.platform.dto.ProjectRequest;
import com.modernize.platform.dto.ProjectResponse;
import com.modernize.platform.exception.ResourceNotFoundException;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.ProjectRepository;
import com.modernize.platform.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final GitAnalyzerService gitAnalyzerService;
    private final ProjectAccessService projectAccessService;
    private final SecurityUtils securityUtils;
    private final CredentialEncryptionService credentialEncryptionService;

    @Transactional
    public ProjectResponse createProject(ProjectRequest request) {
        log.info("Creating project: {}", request.getName());

        // Blank branch means "use the repository's default branch" - leave it
        // null rather than forcing "main" (see GitAnalyzerService.cloneRepository).
        String branch = request.getBranch() != null && !request.getBranch().isBlank()
                ? request.getBranch().trim()
                : null;

        // Decided synchronously here (not inside the later @Async clone) because
        // SecurityContext isn't available on the async thread - see
        // GitAnalyzerService.cloneRepository for how this is consumed. Admins
        // (internal testing) use the platform's shared GITHUB_TOKEN; everyone
        // else must supply their own PAT for private repos - never falls back
        // to the shared token, so one tenant's leak can't expose another's repo.
        boolean useSharedCredential = securityUtils.isAdmin();
        String encryptedToken = (!useSharedCredential && request.getRepositoryToken() != null && !request.getRepositoryToken().isBlank())
                ? credentialEncryptionService.encrypt(request.getRepositoryToken().trim())
                : null;

        Project project = Project.builder()
                .name(request.getName())
                .description(request.getDescription())
                .repositoryUrl(request.getRepositoryUrl())
                .branch(branch)
                .status(Project.ProjectStatus.CREATED)
                .sourceTechnology(request.getSourceTechnology() != null && !request.getSourceTechnology().isBlank()
                        ? Project.SourceTechnology.valueOf(request.getSourceTechnology().trim().toUpperCase().replace(" ", "_").replace("-", "_"))
                        : null)
                .targetPlatform(request.getTargetPlatform() != null && !request.getTargetPlatform().isBlank()
                        ? Project.ComputePlatform.valueOf(request.getTargetPlatform().trim().toUpperCase().replace(" ", "_").replace("-", "_"))
                        : Project.ComputePlatform.ECS_FARGATE)
                .useSharedCredential(useSharedCredential)
                .repositoryTokenEncrypted(encryptedToken)
                .build();

        projectAccessService.setProjectOwner(project);

        Project saved = projectRepository.save(project);
        log.info("Project created with ID: {}", saved.getId());

        // Trigger async analysis after transaction commits
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                log.info("Transaction committed, triggering async analysis for project: {}", saved.getId());
                gitAnalyzerService.analyzeRepositoryAsync(saved.getId());
            }
        });

        return ProjectResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProject(UUID id) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project", id));
        return ProjectResponse.fromEntity(project);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getAllProjects() {
        return projectAccessService.getAccessibleProjects().stream()
                .map(ProjectResponse::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional
    public ProjectResponse updateProject(UUID id, ProjectRequest request) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project", id));

        if (request.getName() != null) project.setName(request.getName());
        if (request.getDescription() != null) project.setDescription(request.getDescription());
        if (request.getTargetPlatform() != null && !request.getTargetPlatform().isBlank()) {
            project.setTargetPlatform(Project.ComputePlatform.valueOf(
                    request.getTargetPlatform().trim().toUpperCase().replace(" ", "_").replace("-", "_")));
        }
        // Blank/null means "leave the stored credential unchanged" - only a
        // non-blank value rotates it. Admin-owned projects ignore this (they
        // use the shared token regardless of what's stored here).
        if (!Boolean.TRUE.equals(project.getUseSharedCredential())
                && request.getRepositoryToken() != null && !request.getRepositoryToken().isBlank()) {
            project.setRepositoryTokenEncrypted(credentialEncryptionService.encrypt(request.getRepositoryToken().trim()));
        }

        return ProjectResponse.fromEntity(projectRepository.save(project));
    }

    @Transactional
    public void deleteProject(UUID id) {
        if (!projectRepository.existsById(id)) {
            throw new ResourceNotFoundException("Project", id);
        }
        projectRepository.deleteById(id);
        log.info("Project deleted: {}", id);
    }

    @Transactional(readOnly = true)
    public long countByStatus(Project.ProjectStatus status) {
        return projectRepository.countByStatus(status);
    }
}
