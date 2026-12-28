package com.pgmanagement.smartpg.service.billing;

import com.pgmanagement.smartpg.dto.billing.GenerateInvoicesRequest;
import com.pgmanagement.smartpg.entity.BedAllocation;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class BaseRentChargeStrategy implements InvoiceChargeStrategy {

    @Override
    public BigDecimal calculateCharge(BedAllocation allocation, GenerateInvoicesRequest request) {
        return allocation.getAgreedMonthlyRent();
    }
}
