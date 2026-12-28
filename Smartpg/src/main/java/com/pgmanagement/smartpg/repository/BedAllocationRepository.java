package com.pgmanagement.smartpg.repository;

import com.pgmanagement.smartpg.entity.AllocationStatus;
import com.pgmanagement.smartpg.entity.BedAllocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BedAllocationRepository extends JpaRepository<BedAllocation, Long> {
    Optional<BedAllocation> findByTenantIdAndStatus(Long tenantId, AllocationStatus status);
    Optional<BedAllocation> findFirstByTenantIdAndStatusIn(Long tenantId, List<AllocationStatus> statuses);
    List<BedAllocation> findByStatus(AllocationStatus status);
    boolean existsByTenantIdAndStatus(Long tenantId, AllocationStatus status);
    boolean existsByTenantIdAndStatusIn(Long tenantId, List<AllocationStatus> statuses);
    List<BedAllocation> findByStatusOrderByExpectedVacateDateAsc(AllocationStatus status);
    Optional<BedAllocation> findFirstByTenantUserEmailIgnoreCaseAndStatusIn(String email, List<AllocationStatus> statuses);
    List<BedAllocation> findByBedRoomPropertyIdAndStatusIn(Long propertyId, List<AllocationStatus> statuses);
}
