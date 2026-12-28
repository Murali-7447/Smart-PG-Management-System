package com.pgmanagement.smartpg.service.billing;

import com.pgmanagement.smartpg.dto.billing.GenerateInvoicesRequest;
import com.pgmanagement.smartpg.entity.BedAllocation;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class ElectricityChargeStrategy implements InvoiceChargeStrategy {

    @Override
    public BigDecimal calculateCharge(BedAllocation allocation, GenerateInvoicesRequest request) {
        return request.getDefaultElectricityCharges() != null
                ? request.getDefaultElectricityCharges()
                : BigDecimal.ZERO;
    }
}
