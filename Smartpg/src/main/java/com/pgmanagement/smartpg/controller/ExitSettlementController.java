package com.pgmanagement.smartpg.controller;

import com.pgmanagement.smartpg.dto.ApiResponse;
import com.pgmanagement.smartpg.dto.exit.*;
import com.pgmanagement.smartpg.service.ExitSettlementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/exits")
@RequiredArgsConstructor
public class ExitSettlementController {

    private final ExitSettlementService exitSettlementService;

    @PostMapping("/notice")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<UpcomingVacancyResponse>> initiateNotice(
            Authentication authentication,
            @Valid @RequestBody InitiateNoticeRequest request
    ) {
        UpcomingVacancyResponse response = exitSettlementService.initiateNoticePeriod(
                authentication.getName(), request
        );
        return ResponseEntity.ok(ApiResponse.ok("Move-out notice initiated", response));
    }

    @PostMapping("/notice/withdraw")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<Void>> withdrawNotice(Authentication authentication) {
        exitSettlementService.withdrawNoticePeriod(authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("Move-out notice withdrawn", null));
    }

    @GetMapping("/upcoming-vacancies")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<List<UpcomingVacancyResponse>>> getUpcomingVacancies() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Upcoming vacancies fetched",
                exitSettlementService.getUpcomingVacancies()
        ));
    }

    @GetMapping("/{allocationId}/preview")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<ExitSettlementResponse>> previewSettlement(
            @PathVariable Long allocationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate actualCheckOutDate,
            @RequestParam(defaultValue = "0") BigDecimal damageDeductions,
            @RequestParam(defaultValue = "false") boolean waiveShortNoticePenalty
    ) {
        ExitSettlementResponse preview = exitSettlementService.previewExitSettlement(
                allocationId, actualCheckOutDate, damageDeductions, waiveShortNoticePenalty
        );
        return ResponseEntity.ok(ApiResponse.ok("Exit settlement preview calculated", preview));
    }

    @PostMapping("/{allocationId}/settle")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<ExitSettlementResponse>> completeSettlement(
            Authentication authentication,
            @PathVariable Long allocationId,
            @Valid @RequestBody CompleteExitSettlementRequest request
    ) {
        ExitSettlementResponse settled = exitSettlementService.completeExitSettlement(
                authentication.getName(), allocationId, request
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Exit settlement completed", settled));
    }

    @PatchMapping("/{settlementId}/mark-refunded")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<ExitSettlementResponse>> markRefunded(
            @PathVariable Long settlementId,
            @Valid @RequestBody MarkRefundPaidRequest request
    ) {
        ExitSettlementResponse updated = exitSettlementService.markRefundPaid(settlementId, request);
        return ResponseEntity.ok(ApiResponse.ok("Refund marked as paid", updated));
    }

    @GetMapping("/my-settlement")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<ExitSettlementResponse>> getMySettlement(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Exit settlement fetched",
                exitSettlementService.getMyExitSettlement(authentication.getName())
        ));
    }
}
