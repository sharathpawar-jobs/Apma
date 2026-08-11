package com.apma.repository;

import com.apma.entity.Report;
import com.apma.enums.ReportStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReportRepository extends JpaRepository<Report, UUID> {

    List<Report> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

    Optional<Report> findTopByProjectIdOrderByCreatedAtDesc(UUID projectId);

    List<Report> findByStatus(ReportStatus status);

    @Query("SELECT r FROM Report r WHERE r.projectId = :projectId AND r.status = :status")
    List<Report> findByProjectIdAndStatus(@Param("projectId") UUID projectId, @Param("status") ReportStatus status);

    @Query("SELECT COUNT(r) FROM Report r WHERE r.projectId = :projectId")
    long countByProjectId(@Param("projectId") UUID projectId);

    @Query("SELECT r FROM Report r LEFT JOIN FETCH r.reportSections WHERE r.id = :id")
    Optional<Report> findByIdWithSections(@Param("id") UUID id);
}