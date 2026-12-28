package com.pgmanagement.smartpg.repository;

import com.pgmanagement.smartpg.entity.InAppNotification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InAppNotificationRepository extends JpaRepository<InAppNotification, Long> {
    List<InAppNotification> findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(String email);
    long countByRecipientEmailIgnoreCaseAndReadFlagFalse(String email);
    Optional<InAppNotification> findByIdAndRecipientEmailIgnoreCase(Long id, String email);
}
