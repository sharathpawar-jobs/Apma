package com.modernize.platform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.AnalysisResultRepository;
import com.modernize.platform.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Exercises the real clone failure path end-to-end (JGit isn't easily
// mockable behind a static Git.cloneRepository() call) rather than mocking
// it - an unreachable loopback URL fails fast (connection refused) so this
// stays a fast unit test.
class GitAnalyzerServiceTest {

    @TempDir
    Path workspaceDir;

    private static final String UNREACHABLE_REPO_URL = "https://127.0.0.1:1/nonexistent/repo.git";

    private GitAnalyzerService newService(ProjectRepository projectRepository) {
        GitAnalyzerService service = new GitAnalyzerService(
                mock(AIAssessmentService.class),
                projectRepository,
                mock(AnalysisResultRepository.class),
                new ObjectMapper(),
                mock(CredentialEncryptionService.class),
                new RepositoryComplexityAnalyzer());
        ReflectionTestUtils.setField(service, "workspacePath", workspaceDir.toString());
        ReflectionTestUtils.setField(service, "githubToken", "");
        return service;
    }

    @Test
    void analyzeRepositoryAsync_withUnreachableRepository_marksProjectFailedWithReason() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder()
                .id(projectId)
                .name("broken-repo")
                .repositoryUrl(UNREACHABLE_REPO_URL)
                .status(Project.ProjectStatus.CREATED)
                .useSharedCredential(false)
                .build();

        ProjectRepository projectRepository = mock(ProjectRepository.class);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(projectRepository.existsById(projectId)).thenReturn(true);
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GitAnalyzerService service = newService(projectRepository);

        service.analyzeRepositoryAsync(projectId);

        assertThat(project.getStatus()).isEqualTo(Project.ProjectStatus.FAILED);
        assertThat(project.getFailureReason()).isNotBlank();
    }

    @Test
    void analyzeRepositoryAsync_onRetry_replacesStaleFailureReasonRatherThanLeavingItBehind() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder()
                .id(projectId)
                .name("broken-repo")
                .repositoryUrl(UNREACHABLE_REPO_URL)
                .status(Project.ProjectStatus.FAILED)
                .failureReason("stale error from a previous attempt")
                .useSharedCredential(false)
                .build();

        ProjectRepository projectRepository = mock(ProjectRepository.class);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(projectRepository.existsById(projectId)).thenReturn(true);
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GitAnalyzerService service = newService(projectRepository);

        service.analyzeRepositoryAsync(projectId);

        assertThat(project.getStatus()).isEqualTo(Project.ProjectStatus.FAILED);
        assertThat(project.getFailureReason())
                .isNotBlank()
                .isNotEqualTo("stale error from a previous attempt");
    }
}
