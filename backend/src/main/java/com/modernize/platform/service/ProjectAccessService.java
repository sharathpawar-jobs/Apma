package com.modernize.platform.service;

import com.modernize.platform.model.Project;
import com.modernize.platform.repository.ProjectRepository;
import com.modernize.platform.security.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProjectAccessService {

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SecurityUtils securityUtils;

    /**
     * Get projects the current user can see.
     * ADMIN: all projects
     * ANALYST/VIEWER: own projects + PUBLIC projects
     */
    public List<Project> getAccessibleProjects() {
        if (securityUtils.isAdmin()) {
            return projectRepository.findAll();
        }

        String currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return List.of();
        }

        // Return own projects + public ones + same-org TEAM projects
        String currentUserOrg = securityUtils.getCurrentUserOrganizationId();
        return projectRepository.findAll().stream()
            .filter(p ->
                currentUserId.equals(p.getOwnerId()) ||
                "PUBLIC".equals(p.getVisibility()) ||
                ("TEAM".equals(p.getVisibility()) && currentUserOrg != null && currentUserOrg.equals(p.getOrganizationId()))
            )
            .toList();
    }

    /**
     * Get project count for current user
     */
    public long getProjectCount() {
        if (securityUtils.isAdmin()) {
            return projectRepository.count();
        }
        String currentUserId = securityUtils.getCurrentUserId();
        return currentUserId != null ? projectRepository.countByOwnerId(currentUserId) : 0;
    }

    /**
     * Set owner on project creation
     */
    public void setProjectOwner(Project project) {
        project.setOwnerId(securityUtils.getCurrentUserId());
        project.setOwnerEmail(securityUtils.getCurrentUserEmail());
        project.setOrganizationId(securityUtils.getCurrentUserOrganizationId());
    }
}