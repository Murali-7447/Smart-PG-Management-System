package com.pgmanagement.smartpg.entity;

import com.pgmanagement.smartpg.entity.enums.NotificationType;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "in_app_notifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InAppNotification extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_user_id", nullable = false)
    private User recipient;

    private Long relatedInvoiceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationType type;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(length = 255)
    private String actionUrl;

    @Column(length = 1500)
    private String whatsappShareUrl;

    @Column(nullable = false)
    @Builder.Default
    private boolean readFlag = false;

    public void markAsRead() {
        this.readFlag = true;
    }
}
