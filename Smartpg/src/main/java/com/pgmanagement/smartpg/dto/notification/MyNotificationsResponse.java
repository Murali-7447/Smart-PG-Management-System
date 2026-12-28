package com.pgmanagement.smartpg.dto.notification;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class MyNotificationsResponse {
    private List<NotificationResponse> notifications;
    private long unreadCount;
}
