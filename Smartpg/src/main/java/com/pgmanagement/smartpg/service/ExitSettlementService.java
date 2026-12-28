package com.pgmanagement.smartpg.service;

import com.pgmanagement.smartpg.dto.exit.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface ExitSettlementService {
    UpcomingVacancyResponse initiateNoticePeriod(String tenantEmail, InitiateNoticeRequest request);
    void withdrawNoticePeriod(String tenantEmail);
    List<UpcomingVacancyResponse> getUpcomingVacancies();
    ExitSettlementResponse previewExitSettlement(
            Long allocationId,
            LocalDate actualCheckOutDate,
            BigDecimal damageDeductions,
            boolean waiveShortNoticePenalty
    );
    ExitSettlementResponse completeExitSettlement(
            String staffEmail,
            Long allocationId,
            CompleteExitSettlementRequest request
    );
    ExitSettlementResponse markRefundPaid(Long settlementId, MarkRefundPaidRequest request);
    ExitSettlementResponse getMyExitSettlement(String tenantEmail);
}
