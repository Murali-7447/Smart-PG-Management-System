package com.pgmanagement.smartpg.repository;

import com.pgmanagement.smartpg.entity.ExitSettlement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ExitSettlementRepository extends JpaRepository<ExitSettlement, Long> {
    Optional<ExitSettlement> findByAllocationId(Long allocationId);
    boolean existsByAllocationId(Long allocationId);
    Optional<ExitSettlement> findTopByAllocationTenantUserEmailIgnoreCaseOrderByCreatedAtDesc(String email);
}
