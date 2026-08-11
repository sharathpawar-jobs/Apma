package com.modernize.platform.service;

import com.modernize.platform.dto.ProjectRequest;
import com.modernize.platform.dto.ProjectResponse;
import com.modernize.platform.exception.ResourceNotFoundException;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.ProjectRepository;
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

    @Transactional
    public ProjectResponse createProject(ProjectRequest request) {
        log.info("Creating project: {}", request.getName());

        // Blank branch means "use the repository's default branch" - leave it
        // null rather than forcing "main" (see GitAnalyzerService.cloneRepository).
        String branch = request.getBranch() != null && !request.getBranch().isBlank()
                ? request.getBranch().trim()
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
