package com.applypilot.repository;

import com.applypilot.entity.Application;
import com.applypilot.entity.User;
import com.applypilot.enums.Status;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApplicationRepository extends JpaRepository<Application, UUID> {

    @EntityGraph(attributePaths = "job")
    Page<Application> findByUserId(UUID userId, Pageable pageable);

    @EntityGraph(attributePaths = "job")
    Page<Application> findByUserIdAndStatus(UUID userId, Status status, Pageable pageable);

    @EntityGraph(attributePaths = "job")
    Optional<Application> findByIdAndUserId(UUID id, UUID userId);

    // duplicate check: is there already a live application for this job?
    boolean existsByJobIdAndUserIdAndStatusNot(UUID jobId, UUID userId, Status status);
}
