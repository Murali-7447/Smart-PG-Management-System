package com.pgmanagement.smartpg.dto.exit;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MarkRefundPaidRequest {

    @NotBlank(message = "Transaction reference is required")
    private String transactionReference;
}
