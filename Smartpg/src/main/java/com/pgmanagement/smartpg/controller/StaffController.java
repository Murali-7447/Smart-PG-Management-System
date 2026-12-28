package com.pgmanagement.smartpg.controller;

import com.pgmanagement.smartpg.dto.ApiResponse;
import com.pgmanagement.smartpg.dto.staff.CreateWardenRequest;
import com.pgmanagement.smartpg.dto.staff.WardenResponse;
import com.pgmanagement.smartpg.service.StaffService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/staff/wardens")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService staffService;

    @PostMapping
    public ResponseEntity<ApiResponse<WardenResponse>> createWarden(
            @Valid @RequestBody CreateWardenRequest request
    ) {
        WardenResponse created = staffService.createWarden(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Warden created successfully", created));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<WardenResponse>>> getAllWardens() {
        List<WardenResponse> wardens = staffService.getAllWardens();
        return ResponseEntity.ok(ApiResponse.ok("Wardens fetched successfully", wardens));
    }

    @PatchMapping("/{wardenId}/toggle-status")
    public ResponseEntity<ApiResponse<WardenResponse>> toggleWardenStatus(
            @PathVariable Long wardenId
    ) {
        WardenResponse updated = staffService.toggleWardenStatus(wardenId);
        return ResponseEntity.ok(ApiResponse.ok("Warden status updated", updated));
    }
}
