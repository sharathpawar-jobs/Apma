package com.modernize.platform.security;

import com.modernize.platform.model.Project;
import com.modernize.platform.repository.ProjectRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service("rbac")
public class RBACService {

    @Autowired
    private SecurityUtils securityUtils;

    @Autowired
    private ProjectRepository projectRepository;

    /**
     * Can the current user read this project?
     * ADMIN: all projects
     * ANALYST: own projects + PUBLIC projects
     * VIEWER: assigned/PUBLIC projects only
     */
    public boolean canReadProject(String projectId) {
        if (securityUtils.isAdmin()) return true;

        Optional<Project> project = projectRepository.findById(java.util.UUID.fromString(projectId));
        if (project.isEmpty()) return false;

        Project p = project.get();
        String currentUserId = securityUtils.getCurrentUserId();

        // Owner can always read
        if (currentUserId != null && currentUserId.equals(p.getOwnerId())) return true;

        // PUBLIC visibility = anyone authenticated can read; TEAM is scoped to
        // same-organization users only (P1 fix - previously behaved
        // identically to PUBLIC, so any authenticated user could read any
        // TEAM-visibility project regardless of org)
        // (kept in sync with ProjectAccessService.getAccessibleProjects)
        if ("PUBLIC".equals(p.getVisibility())) return true;
        if ("TEAM".equals(p.getVisibility())) {
            String currentUserOrg = securityUtils.getCurrentUserOrganizationId();
            return currentUserOrg != null && currentUserOrg.equals(p.getOrganizationId());
        }

        return false;
    }

    /**
     * Can the current user modify this project?
     * ADMIN: all projects
     * ANALYST: own projects only
     * VIEWER: never
     */
    public boolean canWriteProject(String projectId) {
        if (securityUtils.isAdmin()) return true;
        if (securityUtils.isViewer()) return false;

        Optional<Project> project = projectRepository.findById(java.util.UUID.fromString(projectId));
        if (project.isEmpty()) return false;

        String currentUserId = securityUtils.getCurrentUserId();
        return currentUserId != null && currentUserId.equals(project.get().getOwnerId());
    }

    /**
     * Can the current user create projects?
     * ADMIN: yes
     * ANALYST: yes
     * VIEWER: no
     */
    public boolean canCreateProject() {
        return securityUtils.isAdmin() || securityUtils.isAnalyst();
    }

    /**
     * Can the current user delete projects?
     * ADMIN only
     */
    public boolean canDeleteProject() {
        return securityUtils.isAdmin();
    }

    /**
     * Can the current user manage users?
     * ADMIN only
     */
    public boolean canManageUsers() {
        return securityUtils.isAdmin();
    }
}