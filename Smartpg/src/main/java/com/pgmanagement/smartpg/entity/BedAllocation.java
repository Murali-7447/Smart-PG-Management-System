package com.pgmanagement.smartpg.entity;

import com.pgmanagement.smartpg.exception.BadRequestException;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "bed_allocations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BedAllocation extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private TenantProfile tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bed_id", nullable = false)
    private Bed bed;

    @Column(nullable = false)
    private LocalDate checkInDate;

    private LocalDate checkOutDate;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal agreedMonthlyRent;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal securityDepositPaid;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private AllocationStatus status = AllocationStatus.ACTIVE;

    private LocalDate noticeDate;

    private LocalDate expectedVacateDate;

    @Column(length = 500)
    private String noticeReason;

    public void initiateNoticePeriod(LocalDate noticeDate, LocalDate expectedVacateDate, String reason) {
        if (this.status != AllocationStatus.ACTIVE) {
            throw new BadRequestException("Notice period can only be initiated for an ACTIVE allocation");
        }
        if (noticeDate == null || expectedVacateDate == null || !expectedVacateDate.isAfter(noticeDate)) {
            throw new BadRequestException("Expected vacate date must be after notice date");
        }
        this.status = AllocationStatus.NOTICE_PERIOD;
        this.noticeDate = noticeDate;
        this.expectedVacateDate = expectedVacateDate;
        this.noticeReason = reason;
    }

    public void withdrawNoticePeriod() {
        if (this.status != AllocationStatus.NOTICE_PERIOD) {
            throw new BadRequestException("Only an active NOTICE_PERIOD allocation can be withdrawn");
        }
        this.status = AllocationStatus.ACTIVE;
        this.noticeDate = null;
        this.expectedVacateDate = null;
        this.noticeReason = null;
    }

    public void completeVacate(LocalDate actualCheckOutDate) {
        if (this.status == AllocationStatus.VACATED) {
            throw new BadRequestException("Allocation is already vacated");
        }
        if (actualCheckOutDate == null || actualCheckOutDate.isBefore(this.checkInDate)) {
            throw new BadRequestException("Actual check-out date cannot be before check-in date");
        }
        this.status = AllocationStatus.VACATED;
        this.checkOutDate = actualCheckOutDate;
    }

    public void closeAllocation(LocalDate checkOutDate) {
        if (this.status == AllocationStatus.VACATED) {
            throw new BadRequestException("This allocation is already vacated");
        }
        this.status = AllocationStatus.VACATED;
        this.checkOutDate = checkOutDate != null ? checkOutDate : LocalDate.now();
    }
}
