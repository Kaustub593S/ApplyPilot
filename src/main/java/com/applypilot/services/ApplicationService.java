package com.applypilot.services;

import com.applypilot.config.ApplicationStateMachine;
import com.applypilot.config.CurrentUser;
import com.applypilot.dto.application.ApplicationDetailResponse;
import com.applypilot.dto.application.ApplicationSummaryResponse;
import com.applypilot.dto.application.CreateApplicationRequest;
import com.applypilot.dto.application.UpdateStatusRequest;
import com.applypilot.entity.Application;
import com.applypilot.entity.ApplicationEvent;
import com.applypilot.entity.Job;
import com.applypilot.enums.EventType;
import com.applypilot.enums.Status;
import com.applypilot.exceptions.DuplicateApplicationException;
import com.applypilot.exceptions.ResourceNotFoundException;
import com.applypilot.mapper.ApplicationMapper;
import com.applypilot.mapper.JobMapper;
import com.applypilot.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;
@Service
@RequiredArgsConstructor
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final JobRepository jobRepository;
    private final UserRepository userRepository;
    private final ApplicationEventRepository eventRepository;
    private final GeneratedAnswerRepository answerRepository;
    private final ApplicationMapper mapper;
    private final JobMapper jobMapper;
    private final CurrentUser currentUser;
    private final ApplicationStateMachine stateMachine;

    @Transactional
    public ApplicationDetailResponse create(CreateApplicationRequest req) {
        UUID userId = currentUser.id();

        Job job = jobRepository.findByIdAndUserId(req.jobId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found"));

        if (applicationRepository.existsByJobIdAndUserIdAndStatusNot(job.getId(), userId, Status.ARCHIVED)) {
            throw new DuplicateApplicationException("An active application already exists for this job");
        }

        Application app = applicationRepository.save(Application.builder()
                .user(userRepository.getReferenceById(userId))
                .job(job)
                .status(Status.SAVED)
                .build());

        eventRepository.save(ApplicationEvent.builder()
                .application(app)
                .type(EventType.STATUS_CHANGED)
                .message("Application created with status SAVED")
                .build());

        return toDetail(app);
    }

    @Transactional(readOnly = true)
    public Page<ApplicationSummaryResponse> list(Status status, Pageable pageable) {
        UUID userId = currentUser.id();
        Page<Application> page = (status == null)
                ? applicationRepository.findByUserId(userId, pageable)
                : applicationRepository.findByUserIdAndStatus(userId, status, pageable);
        return page.map(mapper::toSummary);
    }

    @Transactional(readOnly = true)
    public ApplicationDetailResponse get(UUID id) {
        return toDetail(findOwned(id));
    }

    // ---------- helpers ----------
    private Application findOwned(UUID id) {
        return applicationRepository.findByIdAndUserId(id, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
    }

    private ApplicationDetailResponse toDetail(Application app) {
        return new ApplicationDetailResponse(
                app.getId(),
                jobMapper.toJobResponse(app.getJob()),
                app.getStatus(),
                app.getNotes(),
                mapper.toEventResponses(
                        eventRepository.findByApplication_IdOrderByCreatedAtAsc(app.getId())),
                mapper.toAnswerResponses(
                        answerRepository.findByApplication_Id(app.getId())));
    }

    @Transactional
    public ApplicationDetailResponse updateStatus(UUID id, UpdateStatusRequest req) {
        Application app = findOwned(id);
        Status from = app.getStatus();
        Status to = req.status();

        stateMachine.assertCanTransition(from, to);

        app.setStatus(to);
        if (to == Status.APPLIED) {
            app.setAppliedAt(Instant.now());
        }
        if (req.note() != null && !req.note().isBlank()) {
            app.setNotes(req.note());
        }

        eventRepository.save(ApplicationEvent.builder()
                .application(app)
                .type(EventType.STATUS_CHANGED)
                .message("Moved from " + from + " to " + to)
                .build());

        return toDetail(app);
    }

}