package com.pgmanagement.smartpg.controller;

import com.pgmanagement.smartpg.dto.ApiResponse;
import com.pgmanagement.smartpg.dto.operations.*;
import com.pgmanagement.smartpg.entity.ComplaintStatus;
import com.pgmanagement.smartpg.service.OperationsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/operations")
@RequiredArgsConstructor
public class OperationsController {

    private final OperationsService operationsService;

    @PostMapping("/complaints")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<ComplaintResponse>> createComplaint(
            Authentication authentication,
            @Valid @RequestBody CreateComplaintRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Complaint submitted successfully",
                        operationsService.createComplaint(authentication.getName(), request)));
    }

    @GetMapping("/complaints")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<List<ComplaintResponse>>> getComplaints(
            @RequestParam(required = false) ComplaintStatus status
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Complaints fetched", operationsService.getComplaints(status)));
    }

    @GetMapping("/complaints/my")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<List<ComplaintResponse>>> getMyComplaints(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.ok("My complaints fetched",
                operationsService.getMyComplaints(authentication.getName())));
    }

    @PatchMapping("/complaints/{complaintId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<ComplaintResponse>> updateComplaintStatus(
            @PathVariable Long complaintId,
            @Valid @RequestBody UpdateComplaintStatusRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Complaint status updated",
                operationsService.updateComplaintStatus(complaintId, request)));
    }

    @PostMapping("/notices")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<NoticeResponse>> createNotice(
            Authentication authentication,
            @Valid @RequestBody CreateNoticeRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Notice posted successfully",
                        operationsService.createNotice(authentication.getName(), request)));
    }

    @GetMapping("/notices")
    public ResponseEntity<ApiResponse<List<NoticeResponse>>> getActiveNotices(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.ok("Active notices fetched",
                operationsService.getActiveNotices(authentication.getName())));
    }

    @DeleteMapping("/notices/{noticeId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<Void>> archiveNotice(@PathVariable Long noticeId) {
        operationsService.archiveNotice(noticeId);
        return ResponseEntity.ok(ApiResponse.ok("Notice archived successfully", null));
    }
}
