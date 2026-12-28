package com.pgmanagement.smartpg.repository;

import com.pgmanagement.smartpg.entity.AllocationStatus;
import com.pgmanagement.smartpg.entity.InvoiceStatus;
import com.pgmanagement.smartpg.entity.RentInvoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RentInvoiceRepository extends JpaRepository<RentInvoice, Long> {
    boolean existsByAllocationIdAndBillingMonth(Long allocationId, String billingMonth);
    List<RentInvoice> findByBillingMonthOrderByCreatedAtDesc(String billingMonth);
    List<RentInvoice> findByAllocationTenantUserEmailOrderByBillingMonthDesc(String email);
    List<RentInvoice> findByStatusIn(List<InvoiceStatus> statuses);
    List<RentInvoice> findByAllocationIdAndStatusNot(Long allocationId, InvoiceStatus status);
    List<RentInvoice> findByStatusInAndAllocationStatusNot(List<InvoiceStatus> statuses, AllocationStatus excludedStatus);
}
