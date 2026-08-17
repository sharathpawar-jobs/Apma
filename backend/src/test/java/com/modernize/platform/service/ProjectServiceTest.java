package com.modernize.platform.service;

import com.modernize.platform.dto.ProjectRequest;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.ProjectRepository;
import com.modernize.platform.security.SecurityUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// createProject() registers a post-commit TransactionSynchronization, which
// requires an active synchronization scope even outside a real @Transactional
// call - init/clear it manually here rather than spinning up a Spring context.
class ProjectServiceTest {

    @BeforeEach
    void initTransactionSynchronization() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void clearTransactionSynchronization() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    private ProjectRequest.ProjectRequestBuilder validRequest() {
        return ProjectRequest.builder()
                .name("legacy-app")
                .repositoryUrl("https://github.com/example/legacy-app.git");
    }

    private ProjectService newService(ProjectRepository projectRepository, SecurityUtils securityUtils,
                                       CredentialEncryptionService credentialEncryptionService) {
        return new ProjectService(
                projectRepository,
                mock(GitAnalyzerService.class),
                new ProjectAccessServiceStub(securityUtils),
                securityUtils,
                credentialEncryptionService);
    }

    @Test
    void createProject_asAdmin_usesSharedCredentialAndNeverEncryptsAToken() {
        ProjectRepository projectRepository = mock(ProjectRepository.class);
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        SecurityUtils securityUtils = mock(SecurityUtils.class);
        when(securityUtils.isAdmin()).thenReturn(true);
        CredentialEncryptionService credentialEncryptionService = mock(CredentialEncryptionService.class);

        ProjectService service = newService(projectRepository, securityUtils, credentialEncryptionService);
        ProjectRequest request = validRequest().repositoryToken("ignored-for-admins").build();

        service.createProject(request);

        assertThat(projectSavedTo(projectRepository).getUseSharedCredential()).isTrue();
        assertThat(projectSavedTo(projectRepository).getRepositoryTokenEncrypted()).isNull();
    }

    @Test
    void createProject_asNonAdminWithToken_encryptsAndStoresPerProjectCredential() {
        ProjectRepository projectRepository = mock(ProjectRepository.class);
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        SecurityUtils securityUtils = mock(SecurityUtils.class);
        when(securityUtils.isAdmin()).thenReturn(false);
        CredentialEncryptionService credentialEncryptionService = mock(CredentialEncryptionService.class);
        when(credentialEncryptionService.encrypt(anyString())).thenReturn("cipher-text");

        ProjectService service = newService(projectRepository, securityUtils, credentialEncryptionService);
        ProjectRequest request = validRequest().repositoryToken("ghp_customer_token").build();

        service.createProject(request);

        Project saved = projectSavedTo(projectRepository);
        assertThat(saved.getUseSharedCredential()).isFalse();
        assertThat(saved.getRepositoryTokenEncrypted()).isEqualTo("cipher-text");
    }

    @Test
    void createProject_withUnknownSourceTechnology_throwsCleanValidationError() {
        ProjectRepository projectRepository = mock(ProjectRepository.class);
        SecurityUtils securityUtils = mock(SecurityUtils.class);
        CredentialEncryptionService credentialEncryptionService = mock(CredentialEncryptionService.class);

        ProjectService service = newService(projectRepository, securityUtils, credentialEncryptionService);
        ProjectRequest request = validRequest().sourceTechnology("NOT_A_REAL_TECHNOLOGY").build();

        assertThatThrownBy(() -> service.createProject(request))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private Project projectSavedTo(ProjectRepository projectRepository) {
        var captor = org.mockito.ArgumentCaptor.forClass(Project.class);
        org.mockito.Mockito.verify(projectRepository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        return captor.getValue();
    }

    // ProjectAccessService.setProjectOwner() only reads from SecurityUtils, so
    // a thin stub avoids also mocking @Autowired field injection for a class
    // this test doesn't otherwise exercise.
    private static class ProjectAccessServiceStub extends ProjectAccessService {
        private final SecurityUtils securityUtils;

        ProjectAccessServiceStub(SecurityUtils securityUtils) {
            this.securityUtils = securityUtils;
        }

        @Override
        public void setProjectOwner(Project project) {
            project.setOwnerId(securityUtils.getCurrentUserId());
            project.setOwnerEmail(securityUtils.getCurrentUserEmail());
        }
    }
}
