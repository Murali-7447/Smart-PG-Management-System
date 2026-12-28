package com.pgmanagement.smartpg.dto.exit;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CompleteExitSettlementRequest {

    @NotNull(message = "Actual check-out date is required")
    private LocalDate actualCheckOutDate;

    @NotNull(message = "Damage deductions amount is required")
    @DecimalMin(value = "0.00", message = "Damage deductions cannot be negative")
    private BigDecimal damageDeductions;

    private boolean waiveShortNoticePenalty;

    @Size(max = 500, message = "Deduction notes cannot exceed 500 characters")
    private String deductionNotes;

    private boolean markBedForMaintenance;
}
