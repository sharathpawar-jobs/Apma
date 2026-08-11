package com.modernize.platform.repository;

import com.modernize.platform.model.AnalysisResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AnalysisResultRepository extends JpaRepository<AnalysisResult, UUID> {

    List<AnalysisResult> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

    Optional<AnalysisResult> findFirstByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
