package com.pgmanagement.smartpg.dto.mess;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class DateRangeOptOutRequest {

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    @Size(max = 250, message = "Reason cannot exceed 250 characters")
    private String reason;
}
