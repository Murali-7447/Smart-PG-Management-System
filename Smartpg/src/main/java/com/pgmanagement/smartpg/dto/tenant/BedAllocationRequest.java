package com.pgmanagement.smartpg.dto.tenant;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class BedAllocationRequest {
    @NotNull(message = "Tenant ID is required")
    private Long tenantId;

    @NotNull(message = "Bed ID is required")
    private Long bedId;

    @NotNull(message = "Check-in date is required")
    private LocalDate checkInDate;

    // Optional override; defaults to Room's monthlyRentPerBed if null
    private BigDecimal customMonthlyRent;

    // Optional override; defaults to Room's securityDeposit if null
    private BigDecimal securityDepositPaid;
}
