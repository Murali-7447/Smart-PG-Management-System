package com.pgmanagement.smartpg.repository;

import com.pgmanagement.smartpg.entity.Complaint;
import com.pgmanagement.smartpg.entity.ComplaintStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {
    List<Complaint> findByStatusOrderByCreatedAtDesc(ComplaintStatus status);
    List<Complaint> findAllByOrderByCreatedAtDesc();
    List<Complaint> findByTenantUserEmailOrderByCreatedAtDesc(String email);
}
