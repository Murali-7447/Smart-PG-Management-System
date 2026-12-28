package com.pgmanagement.smartpg.service.billing;

import com.pgmanagement.smartpg.dto.billing.GenerateInvoicesRequest;
import com.pgmanagement.smartpg.entity.BedAllocation;

import java.math.BigDecimal;

public interface InvoiceChargeStrategy {
    BigDecimal calculateCharge(BedAllocation allocation, GenerateInvoicesRequest request);
}
