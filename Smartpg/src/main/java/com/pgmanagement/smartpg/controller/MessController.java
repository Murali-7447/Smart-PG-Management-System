package com.pgmanagement.smartpg.controller;

import com.pgmanagement.smartpg.dto.ApiResponse;
import com.pgmanagement.smartpg.dto.mess.*;
import com.pgmanagement.smartpg.service.MessService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/v1/mess")
@RequiredArgsConstructor
public class MessController {

    private final MessService messService;

    @GetMapping("/menu")
    public ResponseEntity<ApiResponse<List<MessMenuResponse>>> getWeeklyMenu(
            @RequestParam(required = false) Long propertyId,
            Authentication authentication
    ) {
        List<MessMenuResponse> menu = messService.getWeeklyMenu(propertyId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("Weekly mess menu fetched", menu));
    }

    @PutMapping("/menu")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<MessMenuResponse>> upsertMenuItem(
            @Valid @RequestBody UpsertMessMenuRequest request
    ) {
        MessMenuResponse updated = messService.upsertMenuItem(request);
        return ResponseEntity.ok(ApiResponse.ok("Mess menu updated", updated));
    }

    @PostMapping("/menu/seed-default/{propertyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<List<MessMenuResponse>>> seedDefaultWeeklyMenu(
            @PathVariable Long propertyId
    ) {
        List<MessMenuResponse> seeded = messService.seedDefaultWeeklyMenu(propertyId);
        return ResponseEntity.ok(ApiResponse.ok("Default weekly menu populated", seeded));
    }

    @GetMapping("/my-meals")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<List<TenantMealStatusResponse>>> getMyDailyMeals(
            Authentication authentication,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        List<TenantMealStatusResponse> meals = messService.getMyDailyMeals(authentication.getName(), date);
        return ResponseEntity.ok(ApiResponse.ok("Daily meals fetched", meals));
    }

    @PostMapping("/opt-out")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<TenantMealStatusResponse>> toggleMealOptOut(
            Authentication authentication,
            @Valid @RequestBody ToggleMealOptOutRequest request
    ) {
        TenantMealStatusResponse status = messService.toggleMealOptOut(authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Meal preference updated", status));
    }

    @PostMapping("/opt-out/range")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<DateRangeOptOutResponse>> skipDateRange(
            Authentication authentication,
            @Valid @RequestBody DateRangeOptOutRequest request
    ) {
        DateRangeOptOutResponse response = messService.skipDateRange(authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Date range meal opt-out processed", response));
    }

    @GetMapping("/my-rebate-summary")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<MessRebateSummaryResponse>> getMyRebateSummary(
            Authentication authentication,
            @RequestParam(required = false) String month
    ) {
        YearMonth yearMonth = (month != null && !month.isBlank()) ? YearMonth.parse(month) : null;
        MessRebateSummaryResponse summary = messService.getMyRebateSummary(authentication.getName(), yearMonth);
        return ResponseEntity.ok(ApiResponse.ok("Mess rebate summary fetched", summary));
    }

    @GetMapping("/headcount")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<KitchenHeadcountResponse>> getKitchenHeadcount(
            @RequestParam Long propertyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        KitchenHeadcountResponse headcount = messService.getKitchenHeadcount(propertyId, date);
        return ResponseEntity.ok(ApiResponse.ok("Kitchen headcount fetched", headcount));
    }
}
