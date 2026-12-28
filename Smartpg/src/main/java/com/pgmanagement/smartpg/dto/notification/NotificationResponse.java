package com.pgmanagement.smartpg.dto.notification;

import com.pgmanagement.smartpg.entity.enums.NotificationType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class NotificationResponse {
    private Long id;
    private Long relatedInvoiceId;
    private NotificationType type;
    private String title;
    private String message;
    private String actionUrl;
    private String whatsappShareUrl;
    private boolean readFlag;
    private LocalDateTime createdAt;
}
