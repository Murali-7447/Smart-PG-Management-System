package com.pgmanagement.smartpg.service;

import com.pgmanagement.smartpg.dto.tenant.BedAllocationRequest;
import com.pgmanagement.smartpg.dto.tenant.TenantOnboardRequest;
import com.pgmanagement.smartpg.dto.tenant.TenantResponse;
import com.pgmanagement.smartpg.entity.KycStatus;

import java.time.LocalDate;
import java.util.List;

public interface TenantService {
    TenantResponse onboardTenant(TenantOnboardRequest request);
    List<TenantResponse> getAllTenants();
    TenantResponse getMyProfile(String email);
    TenantResponse updateKycStatus(Long tenantId, KycStatus kycStatus);
    TenantResponse allocateBed(BedAllocationRequest request);
    TenantResponse vacateBed(Long allocationId, LocalDate checkOutDate);
}
