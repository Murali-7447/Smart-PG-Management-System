package com.pgmanagement.smartpg.controller;

import com.pgmanagement.smartpg.dto.ApiResponse;
import com.pgmanagement.smartpg.dto.notification.MyNotificationsResponse;
import com.pgmanagement.smartpg.dto.notification.NotificationResponse;
import com.pgmanagement.smartpg.service.BillingReminderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final BillingReminderService billingReminderService;

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<MyNotificationsResponse>> getMyNotifications(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Notifications fetched",
                billingReminderService.getMyNotifications(authentication.getName())
        ));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsRead(
            Authentication authentication,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Notification marked as read",
                billingReminderService.markNotificationRead(authentication.getName(), id)
        ));
    }

    @PatchMapping("/read-all")
    public ResponseEntity<ApiResponse<Void>> markAllAsRead(Authentication authentication) {
        billingReminderService.markAllNotificationsRead(authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("All notifications marked as read", null));
    }
}
