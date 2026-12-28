package com.pgmanagement.smartpg.dto.tenant;

import com.pgmanagement.smartpg.entity.AllocationStatus;
import com.pgmanagement.smartpg.entity.KycStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
public class TenantResponse {
    private Long tenantId;
    private Long userId;
    private String fullName;
    private String email;
    private String phone;
    private String idProofType;
    private String idProofNumber;
    private KycStatus kycStatus;
    private String emergencyContactName;
    private String emergencyContactPhone;
    private String occupationOrCollege;
    private LocalDate joiningDate;

    // Active Bed Allocation summary (null if unassigned)
    private Long activeAllocationId;
    private Long propertyId;
    private String propertyName;
    private String roomNumber;
    private String bedCode;
    private BigDecimal monthlyRent;
    private AllocationStatus allocationStatus;
    private LocalDate noticeDate;
    private LocalDate expectedVacateDate;
}
