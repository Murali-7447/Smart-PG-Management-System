package com.pgmanagement.smartpg.dto.operations;

import com.pgmanagement.smartpg.entity.ComplaintStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateComplaintStatusRequest {

    @NotNull(message = "Complaint status is required")
    private ComplaintStatus status;

    private String adminRemarks;
}
