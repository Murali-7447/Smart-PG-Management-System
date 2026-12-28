package com.pgmanagement.smartpg.dto.operations;

import com.pgmanagement.smartpg.entity.ComplaintCategory;
import com.pgmanagement.smartpg.entity.ComplaintPriority;
import com.pgmanagement.smartpg.entity.ComplaintStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ComplaintResponse {
    private Long id;
    private String ticketNumber;
    private Long tenantId;
    private String tenantName;
    private Long propertyId;
    private String propertyName;
    private String roomNumber;
    private ComplaintCategory category;
    private ComplaintPriority priority;
    private String title;
    private String description;
    private ComplaintStatus status;
    private String adminRemarks;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
}
