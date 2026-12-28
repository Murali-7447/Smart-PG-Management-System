package com.pgmanagement.smartpg.dto.billing;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class GenerateInvoicesRequest {

    @NotBlank(message = "Billing month is required (YYYY-MM)")
    @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "Billing month must be in YYYY-MM format")
    private String billingMonth;

    @NotNull(message = "Due date is required")
    private LocalDate dueDate;

    // Optional flat electricity charge per tenant for the month (defaults to 0)
    private BigDecimal defaultElectricityCharges = BigDecimal.ZERO;
}
