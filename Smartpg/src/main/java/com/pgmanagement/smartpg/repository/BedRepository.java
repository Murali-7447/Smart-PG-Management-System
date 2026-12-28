package com.pgmanagement.smartpg.repository;

import com.pgmanagement.smartpg.entity.Bed;
import com.pgmanagement.smartpg.entity.BedStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BedRepository extends JpaRepository<Bed, Long> {
    List<Bed> findByRoomPropertyIdAndStatus(Long propertyId, BedStatus status);
    long countByStatus(BedStatus status);
}
