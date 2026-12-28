package com.pgmanagement.smartpg.controller;

import com.pgmanagement.smartpg.dto.ApiResponse;
import com.pgmanagement.smartpg.dto.tenant.BedAllocationRequest;
import com.pgmanagement.smartpg.dto.tenant.TenantOnboardRequest;
import com.pgmanagement.smartpg.dto.tenant.TenantResponse;
import com.pgmanagement.smartpg.entity.KycStatus;
import com.pgmanagement.smartpg.service.TenantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class TenantController {

    private final TenantService tenantService;

    @PostMapping("/tenants/onboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<TenantResponse>> onboardTenant(@Valid @RequestBody TenantOnboardRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tenant onboarded successfully", tenantService.onboardTenant(request)));
    }

    @GetMapping("/tenants")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<List<TenantResponse>>> getAllTenants() {
        return ResponseEntity.ok(ApiResponse.ok("Tenants fetched", tenantService.getAllTenants()));
    }

    @GetMapping("/tenants/me")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<TenantResponse>> getMyProfile(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.ok("Tenant profile fetched",
                tenantService.getMyProfile(authentication.getName())));
    }

    @PatchMapping("/tenants/{tenantId}/kyc")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<TenantResponse>> updateKycStatus(
            @PathVariable Long tenantId,
            @RequestParam KycStatus status
    ) {
        return ResponseEntity.ok(ApiResponse.ok("KYC status updated",
                tenantService.updateKycStatus(tenantId, status)));
    }

    @PostMapping("/allocations")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<TenantResponse>> allocateBed(@Valid @RequestBody BedAllocationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Bed allocated successfully", tenantService.allocateBed(request)));
    }

    @PostMapping("/allocations/{allocationId}/vacate")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<TenantResponse>> vacateBed(
            @PathVariable Long allocationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOutDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Bed vacated successfully",
                tenantService.vacateBed(allocationId, checkOutDate)));
    }
}
