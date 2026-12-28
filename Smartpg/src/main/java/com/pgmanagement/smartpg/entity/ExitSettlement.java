package com.pgmanagement.smartpg.entity;

import com.pgmanagement.smartpg.entity.enums.RefundStatus;
import com.pgmanagement.smartpg.exception.BadRequestException;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "exit_settlements")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExitSettlement extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "allocation_id", nullable = false, unique = true)
    private BedAllocation allocation;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal securityDepositPaid;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal unpaidInvoiceDues;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal shortNoticePenalty;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal damageDeductions;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal netRefundAmount;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal additionalAmountPayable;

    @Column(length = 500)
    private String deductionNotes;

    @Column(nullable = false)
    private LocalDate settlementDate;

    @Column(nullable = false, length = 120)
    private String settledBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private RefundStatus refundStatus;

    @Column(length = 100)
    private String refundTransactionReference;

    private LocalDateTime refundedAt;

    public static ExitSettlement create(
            BedAllocation allocation,
            BigDecimal securityDepositPaid,
            BigDecimal unpaidInvoiceDues,
            BigDecimal shortNoticePenalty,
            BigDecimal damageDeductions,
            String deductionNotes,
            LocalDate settlementDate,
            String settledBy
    ) {
        BigDecimal totalDeductions = unpaidInvoiceDues
                .add(shortNoticePenalty)
                .add(damageDeductions);

        BigDecimal netRefund = securityDepositPaid.subtract(totalDeductions).max(BigDecimal.ZERO);
        BigDecimal additionalPayable = totalDeductions.subtract(securityDepositPaid).max(BigDecimal.ZERO);
        RefundStatus initialStatus = netRefund.compareTo(BigDecimal.ZERO) > 0
                ? RefundStatus.PENDING_REFUND
                : RefundStatus.NO_REFUND_DUE;

        return ExitSettlement.builder()
                .allocation(allocation)
                .securityDepositPaid(securityDepositPaid)
                .unpaidInvoiceDues(unpaidInvoiceDues)
                .shortNoticePenalty(shortNoticePenalty)
                .damageDeductions(damageDeductions)
                .netRefundAmount(netRefund)
                .additionalAmountPayable(additionalPayable)
                .deductionNotes(deductionNotes)
                .settlementDate(settlementDate)
                .settledBy(settledBy)
                .refundStatus(initialStatus)
                .build();
    }

    public void markRefunded(String transactionReference) {
        if (this.refundStatus != RefundStatus.PENDING_REFUND) {
            throw new BadRequestException("Refund can only be marked paid when status is PENDING_REFUND");
        }
        this.refundStatus = RefundStatus.REFUNDED;
        this.refundTransactionReference = transactionReference;
        this.refundedAt = LocalDateTime.now();
    }
}
