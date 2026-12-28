package com.pgmanagement.smartpg.dto.billing;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ReminderRunSummaryResponse {
    private int invoicesScanned;
    private int markedOverdueCount;
    private int remindersSentCount;
    private int escalationsSentCount;
    private int skippedAlreadyRemindedCount;
    private LocalDateTime executedAt;
}
