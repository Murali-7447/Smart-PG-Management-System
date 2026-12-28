package com.pgmanagement.smartpg.service.impl;

import com.pgmanagement.smartpg.dto.billing.ReminderRunSummaryResponse;
import com.pgmanagement.smartpg.dto.notification.MyNotificationsResponse;
import com.pgmanagement.smartpg.dto.notification.NotificationResponse;
import com.pgmanagement.smartpg.entity.*;
import com.pgmanagement.smartpg.entity.enums.NotificationType;
import com.pgmanagement.smartpg.exception.BadRequestException;
import com.pgmanagement.smartpg.exception.ResourceNotFoundException;
import com.pgmanagement.smartpg.notification.WhatsAppNotificationService;
import com.pgmanagement.smartpg.repository.InAppNotificationRepository;
import com.pgmanagement.smartpg.repository.RentInvoiceRepository;
import com.pgmanagement.smartpg.repository.UserRepository;
import com.pgmanagement.smartpg.service.BillingReminderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class BillingReminderServiceImpl implements BillingReminderService {

    private static final List<InvoiceStatus> UNPAID_STATUSES = List.of(
            InvoiceStatus.PENDING, InvoiceStatus.PARTIAL, InvoiceStatus.OVERDUE
    );

    private final RentInvoiceRepository rentInvoiceRepository;
    private final InAppNotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final WhatsAppNotificationService whatsAppNotificationService;

    @Override
    @Transactional
    public ReminderRunSummaryResponse runDueReminders(boolean forceManualRun) {
        LocalDate today = LocalDate.now();
        List<RentInvoice> candidates = rentInvoiceRepository.findByStatusInAndAllocationStatusNot(
                UNPAID_STATUSES, AllocationStatus.VACATED
        );

        int markedOverdueCount = 0;
        int remindersSentCount = 0;
        int escalationsSentCount = 0;
        int skippedAlreadyRemindedCount = 0;

        for (RentInvoice invoice : candidates) {
            if (isSettled(invoice)) {
                continue;
            }
            if (invoice.markOverdueIfPastDue(today)) {
                markedOverdueCount++;
            }
            if (!forceManualRun && invoice.wasRemindedToday(today)) {
                skippedAlreadyRemindedCount++;
                rentInvoiceRepository.save(invoice);
                continue;
            }

            Optional<ReminderContent> reminderOpt = determineTieredReminder(invoice, today, forceManualRun);
            if (reminderOpt.isEmpty()) {
                rentInvoiceRepository.save(invoice);
                continue;
            }

            dispatchTenantReminder(invoice, reminderOpt.get());
            remindersSentCount++;

            long daysOverdue = ChronoUnit.DAYS.between(invoice.getDueDate(), today);
            if (shouldEscalateToStaff(invoice, daysOverdue)) {
                escalationsSentCount += dispatchStaffEscalation(invoice, daysOverdue);
            }

            invoice.recordReminderSent(LocalDateTime.now());
            rentInvoiceRepository.save(invoice);
        }

        return ReminderRunSummaryResponse.builder()
                .invoicesScanned(candidates.size())
                .markedOverdueCount(markedOverdueCount)
                .remindersSentCount(remindersSentCount)
                .escalationsSentCount(escalationsSentCount)
                .skippedAlreadyRemindedCount(skippedAlreadyRemindedCount)
                .executedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional
    public NotificationResponse sendSingleInvoiceReminder(Long invoiceId) {
        RentInvoice invoice = rentInvoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + invoiceId));

        if (invoice.getStatus() == InvoiceStatus.PAID || invoice.getRemainingBalance().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Cannot send reminder for a fully paid invoice");
        }
        if (invoice.getAllocation().getStatus() == AllocationStatus.VACATED) {
            throw new BadRequestException("Cannot send reminder for a vacated allocation");
        }

        LocalDate today = LocalDate.now();
        invoice.markOverdueIfPastDue(today);

        ReminderContent content = buildManualReminderContent(invoice, today);
        InAppNotification savedNotification = dispatchTenantReminder(invoice, content);

        invoice.recordReminderSent(LocalDateTime.now());
        rentInvoiceRepository.save(invoice);

        return toNotificationResponse(savedNotification);
    }

    @Override
    @Transactional(readOnly = true)
    public MyNotificationsResponse getMyNotifications(String userEmail) {
        List<NotificationResponse> notifications = notificationRepository
                .findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(userEmail)
                .stream()
                .map(this::toNotificationResponse)
                .toList();
        long unreadCount = notificationRepository.countByRecipientEmailIgnoreCaseAndReadFlagFalse(userEmail);

        return MyNotificationsResponse.builder()
                .notifications(notifications)
                .unreadCount(unreadCount)
                .build();
    }

    @Override
    @Transactional
    public NotificationResponse markNotificationRead(String userEmail, Long notificationId) {
        InAppNotification notification = notificationRepository
                .findByIdAndRecipientEmailIgnoreCase(notificationId, userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + notificationId));
        notification.markAsRead();
        return toNotificationResponse(notificationRepository.save(notification));
    }

    @Override
    @Transactional
    public void markAllNotificationsRead(String userEmail) {
        List<InAppNotification> notifications = notificationRepository
                .findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(userEmail);
        notifications.stream()
                .filter(n -> !n.isReadFlag())
                .forEach(InAppNotification::markAsRead);
        notificationRepository.saveAll(notifications);
    }

    private boolean isSettled(RentInvoice invoice) {
        return invoice.getStatus() == InvoiceStatus.PAID
                || invoice.getRemainingBalance().compareTo(BigDecimal.ZERO) <= 0;
    }

    private Optional<ReminderContent> determineTieredReminder(
            RentInvoice invoice,
            LocalDate today,
            boolean forceManualRun
    ) {
        long daysUntilDue = ChronoUnit.DAYS.between(today, invoice.getDueDate());
        long daysOverdue = ChronoUnit.DAYS.between(invoice.getDueDate(), today);
        String balance = invoice.getRemainingBalance().toPlainString();

        if (daysUntilDue == 3) {
            return Optional.of(new ReminderContent(
                    NotificationType.FEE_UPCOMING,
                    "Upcoming Rent Due (" + invoice.getBillingMonth() + ")",
                    "Friendly reminder: Rent of ₹" + balance + " is due on " + invoice.getDueDate()
            ));
        }
        if (daysUntilDue == 0) {
            return Optional.of(new ReminderContent(
                    NotificationType.FEE_DUE_TODAY,
                    "Rent Due Today (" + invoice.getBillingMonth() + ")",
                    "Rent due today: Please pay ₹" + balance + " for " + invoice.getBillingMonth()
            ));
        }
        if (daysOverdue > 0 && (daysOverdue % 3 == 0 || forceManualRun)) {
            return Optional.of(new ReminderContent(
                    NotificationType.FEE_OVERDUE,
                    "Overdue Rent Alert (" + invoice.getBillingMonth() + ")",
                    "Overdue alert: ₹" + balance + " is " + daysOverdue + " days past due"
            ));
        }
        return Optional.empty();
    }

    private ReminderContent buildManualReminderContent(RentInvoice invoice, LocalDate today) {
        long daysUntilDue = ChronoUnit.DAYS.between(today, invoice.getDueDate());
        long daysOverdue = ChronoUnit.DAYS.between(invoice.getDueDate(), today);
        String balance = invoice.getRemainingBalance().toPlainString();

        if (daysOverdue > 0) {
            return new ReminderContent(
                    NotificationType.FEE_OVERDUE,
                    "Overdue Rent Alert (" + invoice.getBillingMonth() + ")",
                    "Overdue alert: ₹" + balance + " is " + daysOverdue + " days past due"
            );
        }
        if (daysUntilDue == 0) {
            return new ReminderContent(
                    NotificationType.FEE_DUE_TODAY,
                    "Rent Due Today (" + invoice.getBillingMonth() + ")",
                    "Rent due today: Please pay ₹" + balance + " for " + invoice.getBillingMonth()
            );
        }
        return new ReminderContent(
                NotificationType.FEE_UPCOMING,
                "Rent Payment Reminder (" + invoice.getBillingMonth() + ")",
                "Friendly reminder: Rent of ₹" + balance + " is due on " + invoice.getDueDate()
        );
    }

    private boolean shouldEscalateToStaff(RentInvoice invoice, long daysOverdue) {
        return daysOverdue >= 7 && invoice.getReminderCount() >= 3;
    }

    private InAppNotification dispatchTenantReminder(RentInvoice invoice, ReminderContent content) {
        User tenantUser = invoice.getAllocation().getTenant().getUser();
        String whatsappUrl = buildSafeWhatsAppUrl(invoice, tenantUser, content.message());

        InAppNotification notification = InAppNotification.builder()
                .recipient(tenantUser)
                .relatedInvoiceId(invoice.getId())
                .type(content.type())
                .title(content.title())
                .message(content.message())
                .actionUrl("/billing")
                .whatsappShareUrl(whatsappUrl)
                .readFlag(false)
                .build();

        return notificationRepository.save(notification);
    }

    private int dispatchStaffEscalation(RentInvoice invoice, long daysOverdue) {
        List<User> staffMembers = userRepository.findByRoleInAndActiveTrue(
                List.of(Role.ROLE_ADMIN, Role.ROLE_WARDEN)
        );
        if (staffMembers.isEmpty()) {
            return 0;
        }

        BedAllocation alloc = invoice.getAllocation();
        String tenantName = alloc.getTenant().getUser().getFullName();
        String bedCode = alloc.getBed().getBedCode();
        String propertyName = alloc.getBed().getRoom().getProperty().getName();
        String balance = invoice.getRemainingBalance().toPlainString();

        String title = "Overdue Escalation: " + tenantName;
        String message = tenantName + " (" + propertyName + ", Bed " + bedCode + ") has ₹"
                + balance + " overdue by " + daysOverdue + " days on invoice "
                + invoice.getInvoiceNumber() + ".";

        List<InAppNotification> escalations = staffMembers.stream()
                .map(staff -> InAppNotification.builder()
                        .recipient(staff)
                        .relatedInvoiceId(invoice.getId())
                        .type(NotificationType.OVERDUE_ESCALATION)
                        .title(title)
                        .message(message)
                        .actionUrl("/billing")
                        .readFlag(false)
                        .build())
                .toList();

        notificationRepository.saveAll(escalations);
        return escalations.size();
    }

    private String buildSafeWhatsAppUrl(RentInvoice invoice, User tenantUser, String message) {
        try {
            String propertyName = invoice.getAllocation().getBed().getRoom().getProperty().getName();
            String fullMessage = "*SmartPG Rent Reminder*\n"
                    + "Property: " + propertyName + "\n"
                    + "Tenant: " + tenantUser.getFullName() + "\n"
                    + "Invoice: " + invoice.getInvoiceNumber() + "\n"
                    + message;
            return whatsAppNotificationService.buildFeeReminderShareUrl(tenantUser.getPhone(), fullMessage);
        } catch (Exception ex) {
            log.warn("WhatsApp reminder URL generation failed for invoice {}: {}",
                    invoice.getInvoiceNumber(), ex.getMessage());
            return null;
        }
    }

    private NotificationResponse toNotificationResponse(InAppNotification notification) {
        return NotificationResponse.builder()
                .id(notification.getId())
                .relatedInvoiceId(notification.getRelatedInvoiceId())
                .type(notification.getType())
                .title(notification.getTitle())
                .message(notification.getMessage())
                .actionUrl(notification.getActionUrl())
                .whatsappShareUrl(notification.getWhatsappShareUrl())
                .readFlag(notification.isReadFlag())
                .createdAt(notification.getCreatedAt())
                .build();
    }

    private record ReminderContent(
            NotificationType type,
            String title,
            String message
    ) {
    }
}
