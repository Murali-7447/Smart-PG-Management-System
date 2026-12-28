package com.pgmanagement.smartpg.dto.mess;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
public class DateRangeOptOutResponse {
    private int skippedCount;
    private int lockedPastCutoffCount;
    private List<LocalDate> skippedDates;
}
