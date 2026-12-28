package com.pgmanagement.smartpg.repository;

import com.pgmanagement.smartpg.entity.TenantProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TenantProfileRepository extends JpaRepository<TenantProfile, Long> {
    Optional<TenantProfile> findByUserId(Long userId);
    Optional<TenantProfile> findByUserEmail(String email);
    boolean existsByUserId(Long userId);
    boolean existsByIdProofNumber(String idProofNumber);
}
