package com.modernize.platform.repository;

import com.modernize.platform.model.Assessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AssessmentRepository extends JpaRepository<Assessment, UUID> {

    List<Assessment> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

    Optional<Assessment> findFirstByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
