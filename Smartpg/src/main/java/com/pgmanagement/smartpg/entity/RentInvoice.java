package com.pgmanagement.smartpg.entity;

import com.pgmanagement.smartpg.exception.BadRequestException;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "rent_invoices", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"allocation_id", "billing_month"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RentInvoice extends BaseEntity {

    @Column(nullable = false, unique = true, length = 30)
    private String invoiceNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "allocation_id", nullable = false)
    private BedAllocation allocation;

    @Column(name = "billing_month", nullable = false, length = 7)
    private String billingMonth;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal baseRent;

    @Column(nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal electricityCharges = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal lateFee = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(nullable = false)
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private InvoiceStatus status = InvoiceStatus.PENDING;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Payment> payments = new ArrayList<>();

    @Column(nullable = false)
    @Builder.Default
    private int reminderCount = 0;

    private LocalDateTime lastReminderSentAt;

    @Column(name = "razorpay_order_id", length = 100)
    private String razorpayOrderId;

    public boolean markOverdueIfPastDue(LocalDate today) {
        if ((this.status == InvoiceStatus.PENDING || this.status == InvoiceStatus.PARTIAL)
                && today.isAfter(this.dueDate)) {
            this.status = InvoiceStatus.OVERDUE;
            return true;
        }
        return false;
    }

    public void recordReminderSent(LocalDateTime sentAt) {
        this.reminderCount += 1;
        this.lastReminderSentAt = sentAt;
    }

    public boolean wasRemindedToday(LocalDate today) {
        return this.lastReminderSentAt != null && this.lastReminderSentAt.toLocalDate().isEqual(today);
    }

    public BigDecimal getRemainingBalance() {
        return this.totalAmount.subtract(this.amountPaid);
    }

    public void recordPaymentAmount(BigDecimal paymentAmount) {
        if (this.status == InvoiceStatus.PAID) {
            throw new BadRequestException("This invoice is already fully paid");
        }
        if (paymentAmount == null || paymentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Payment amount must be greater than zero");
        }
        BigDecimal remaining = getRemainingBalance();
        if (paymentAmount.compareTo(remaining) < 0) {
            throw new BadRequestException("Partial payments are not allowed. Please pay the full amount due: ₹" + remaining);
        }
        if (paymentAmount.compareTo(remaining) > 0) {
            throw new BadRequestException("Overpayment is not allowed. Exact amount due is ₹" + remaining);
        }
        this.amountPaid = this.amountPaid.add(paymentAmount);
        this.status = InvoiceStatus.PAID;
    }
}
