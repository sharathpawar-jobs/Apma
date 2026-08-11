package com.modernize.platform.repository;

import com.modernize.platform.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ProjectRepository extends JpaRepository<Project, UUID> {

    List<Project> findByOwnerIdOrderByCreatedAtDesc(String ownerId);

    List<Project> findByOrganizationIdOrderByCreatedAtDesc(String organizationId);

    List<Project> findByStatus(Project.ProjectStatus status);

    @Query("SELECT p FROM Project p WHERE p.ownerId = :ownerId OR p.organizationId = :orgId ORDER BY p.createdAt DESC")
    List<Project> findAccessibleProjects(String ownerId, String orgId);

    long countByStatus(Project.ProjectStatus status);

    long countByOwnerId(String ownerId);
}
