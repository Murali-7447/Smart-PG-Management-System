package com.pgmanagement.smartpg.dto.exit;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

@Data
@Builder
public class UpcomingVacancyResponse {
    private Long allocationId;
    private Long tenantId;
    private String tenantName;
    private String propertyName;
    private String roomNumber;
    private String bedCode;
    private LocalDate noticeDate;
    private LocalDate expectedVacateDate;
    private String noticeReason;
    private long daysRemaining;
}
