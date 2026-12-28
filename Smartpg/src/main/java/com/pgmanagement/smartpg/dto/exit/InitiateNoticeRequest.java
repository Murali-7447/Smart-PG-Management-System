package com.pgmanagement.smartpg.dto.exit;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class InitiateNoticeRequest {

    @NotNull(message = "Expected vacate date is required")
    private LocalDate expectedVacateDate;

    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;
}
