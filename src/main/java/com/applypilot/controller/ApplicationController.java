package com.applypilot.controller;

import com.applypilot.dto.application.ApplicationDetailResponse;
import com.applypilot.dto.application.ApplicationSummaryResponse;
import com.applypilot.dto.application.CreateApplicationRequest;
import com.applypilot.dto.application.UpdateStatusRequest;
import com.applypilot.enums.Status;
import com.applypilot.services.ApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/applications")
@RequiredArgsConstructor
public class ApplicationController {

    private final ApplicationService applicationService;

    @PostMapping
    public ResponseEntity<ApplicationDetailResponse> create(@Valid @RequestBody CreateApplicationRequest req)
    {
        return ResponseEntity.status(HttpStatus.CREATED).body(applicationService.create(req));
    }

    @GetMapping
    public ResponseEntity<Page<ApplicationSummaryResponse>> list(@RequestParam(required = false) Status status,
            @PageableDefault(size = 10, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(applicationService.list(status, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApplicationDetailResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(applicationService.get(id));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApplicationDetailResponse> updateStatus(@PathVariable UUID id,
                                                                  @Valid @RequestBody UpdateStatusRequest req)
    {
        return ResponseEntity.ok(applicationService.updateStatus(id, req));
    }
}