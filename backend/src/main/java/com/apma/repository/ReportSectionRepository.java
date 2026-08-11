package com.apma.repository;

import com.apma.entity.ReportSection;
import com.apma.enums.SectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ReportSectionRepository extends JpaRepository<ReportSection, UUID> {

    List<ReportSection> findByReportIdOrderBySectionOrderAsc(UUID reportId);

    List<ReportSection> findByReportIdAndStatus(UUID reportId, SectionStatus status);

    long countByReportIdAndStatus(UUID reportId, SectionStatus status);
}