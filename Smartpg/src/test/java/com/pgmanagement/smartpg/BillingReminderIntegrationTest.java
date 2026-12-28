package com.pgmanagement.smartpg;

import com.jayway.jsonpath.JsonPath;
import com.pgmanagement.smartpg.entity.AllocationStatus;
import com.pgmanagement.smartpg.entity.InvoiceStatus;
import com.pgmanagement.smartpg.entity.RentInvoice;
import com.pgmanagement.smartpg.entity.Role;
import com.pgmanagement.smartpg.entity.User;
import com.pgmanagement.smartpg.entity.enums.NotificationType;
import com.pgmanagement.smartpg.repository.*;
import com.pgmanagement.smartpg.security.JwtService;
import com.pgmanagement.smartpg.service.BillingReminderService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BillingReminderIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BillingReminderService billingReminderService;

    @Autowired
    private InAppNotificationRepository notificationRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private RentInvoiceRepository rentInvoiceRepository;

    @Autowired
    private BedAllocationRepository bedAllocationRepository;

    @Autowired
    private TenantProfileRepository tenantProfileRepository;

    @Autowired
    private PropertyRepository propertyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private final String runId = UUID.randomUUID().toString().substring(0, 6);
    private final String adminEmail = "rem_admin_" + runId + "@smartpg.com";
    private final String tenant1Email = "rem_t1_" + runId + "@smartpg.com";
    private final String tenant2Email = "rem_t2_" + runId + "@smartpg.com";
    private final String tenant3Email = "rem_t3_" + runId + "@smartpg.com";

    private String adminToken;
    private String tenant1Token;
    private String tenant2Token;

    private Long propertyId;
    private Long allocation1Id;
    private Long allocation2Id;
    private Long allocation3Id;
    private Long overdueInvoiceId;
    private Long paidInvoiceId;
    private Long vacatedInvoiceId;
    private Long tenant1NotificationId;

    @BeforeAll
    void setupFixtures() throws Exception {
        adminToken = registerUser("Reminder Admin", adminEmail, "9876521111", "ROLE_ADMIN");

        String propRes = mockMvc.perform(post("/api/v1/properties")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "SmartPG Reminder Test %s",
                                  "address": "Indiranagar",
                                  "city": "Bengaluru",
                                  "genderType": "CO_LIVING",
                                  "amenities": "WiFi"
                                }
                                """.formatted(runId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        propertyId = ((Number) JsonPath.read(propRes, "$.data.id")).longValue();

        String roomRes = mockMvc.perform(post("/api/v1/properties/{id}/rooms", propertyId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roomNumber": "701",
                                  "floorNumber": 7,
                                  "sharingType": "TRIPLE",
                                  "monthlyRentPerBed": 9000,
                                  "securityDeposit": 15000,
                                  "acAvailable": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long bed1Id = ((Number) JsonPath.read(roomRes, "$.data.beds[0].id")).longValue();
        Long bed2Id = ((Number) JsonPath.read(roomRes, "$.data.beds[1].id")).longValue();
        Long bed3Id = ((Number) JsonPath.read(roomRes, "$.data.beds[2].id")).longValue();

        Long t1Id = onboardTenant("Reminder Tenant 1", tenant1Email, "9876522221", "PAN-REM-1-" + runId);
        Long t2Id = onboardTenant("Reminder Tenant 2", tenant2Email, "9876522222", "PAN-REM-2-" + runId);
        Long t3Id = onboardTenant("Reminder Tenant 3", tenant3Email, "9876522223", "PAN-REM-3-" + runId);

        tenant1Token = login(tenant1Email, "password123");
        tenant2Token = login(tenant2Email, "password123");

        allocation1Id = allocateBed(t1Id, bed1Id);
        allocation2Id = allocateBed(t2Id, bed2Id);
        allocation3Id = allocateBed(t3Id, bed3Id);

        String overdueDate = LocalDate.now().minusDays(9).toString();
        String invRes = mockMvc.perform(post("/api/v1/billing/invoices/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "billingMonth": "2026-09",
                                  "dueDate": "%s",
                                  "defaultElectricityCharges": 500
                                }
                                """.formatted(overdueDate)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        overdueInvoiceId = ((List<Number>) JsonPath.read(invRes, "$.data[?(@.tenantId == %d)].id".formatted(t1Id)))
                .get(0).longValue();
        paidInvoiceId = ((List<Number>) JsonPath.read(invRes, "$.data[?(@.tenantId == %d)].id".formatted(t2Id)))
                .get(0).longValue();
        vacatedInvoiceId = ((List<Number>) JsonPath.read(invRes, "$.data[?(@.tenantId == %d)].id".formatted(t3Id)))
                .get(0).longValue();

        // Mark invoice 2 as PAID
        mockMvc.perform(post("/api/v1/billing/invoices/{id}/mark-cash-paid", paidInvoiceId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated());

        // Mark allocation 3 as VACATED
        mockMvc.perform(post("/api/v1/allocations/{id}/vacate", allocation3Id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @AfterAll
    void cleanup() {
        List.of(adminEmail, tenant1Email, tenant2Email, tenant3Email).forEach(email ->
                notificationRepository.deleteAll(notificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(email))
        );
        List.of(overdueInvoiceId, paidInvoiceId, vacatedInvoiceId).forEach(invId -> {
            if (invId != null) {
                paymentRepository.deleteAll(paymentRepository.findByInvoiceIdOrderByPaidAtDesc(invId));
                rentInvoiceRepository.findById(invId).ifPresent(rentInvoiceRepository::delete);
            }
        });
        List.of(allocation1Id, allocation2Id, allocation3Id).forEach(allocId -> {
            if (allocId != null) {
                bedAllocationRepository.findById(allocId).ifPresent(bedAllocationRepository::delete);
            }
        });
        tenantProfileRepository.findByUserEmail(tenant1Email).ifPresent(tenantProfileRepository::delete);
        tenantProfileRepository.findByUserEmail(tenant2Email).ifPresent(tenantProfileRepository::delete);
        tenantProfileRepository.findByUserEmail(tenant3Email).ifPresent(tenantProfileRepository::delete);
        if (propertyId != null) {
            propertyRepository.findById(propertyId).ifPresent(propertyRepository::delete);
        }
        List.of(adminEmail, tenant1Email, tenant2Email, tenant3Email).forEach(email ->
                userRepository.findByEmail(email).ifPresent(userRepository::delete)
        );
    }

    @Test
    @Order(1)
    @DisplayName("REM-01: ROLE_TENANT is blocked from POST /billing/reminders/run with 403")
    void rem01_tenantBlockedFromReminderRun() throws Exception {
        mockMvc.perform(post("/api/v1/billing/reminders/run")
                        .header("Authorization", "Bearer " + tenant1Token))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(2)
    @DisplayName("REM-02: Overdue invoice flips to OVERDUE, sends tenant notification, skips PAID and VACATED")
    void rem02_overdueFlipAndAutoStopForPaidAndVacated() throws Exception {
        mockMvc.perform(post("/api/v1/billing/reminders/run")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.markedOverdueCount").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.remindersSentCount").value(greaterThanOrEqualTo(1)));

        RentInvoice overdue = rentInvoiceRepository.findById(overdueInvoiceId).orElseThrow();
        assertEquals(InvoiceStatus.OVERDUE, overdue.getStatus());
        assertEquals(1, overdue.getReminderCount());

        // Paid invoice must remain untouched
        RentInvoice paid = rentInvoiceRepository.findById(paidInvoiceId).orElseThrow();
        assertEquals(InvoiceStatus.PAID, paid.getStatus());
        assertEquals(0, paid.getReminderCount());

        // Vacated allocation invoice must be skipped
        RentInvoice vacated = rentInvoiceRepository.findById(vacatedInvoiceId).orElseThrow();
        var vacatedAllocation = bedAllocationRepository.findById(allocation3Id).orElseThrow();
        assertEquals(AllocationStatus.VACATED, vacatedAllocation.getStatus());
        assertEquals(0, vacated.getReminderCount());
    }

    @Test
    @Order(3)
    @DisplayName("REM-03: Manual remind on PAID invoice returns 400")
    void rem03_manualRemindOnPaidInvoiceRejected() throws Exception {
        mockMvc.perform(post("/api/v1/billing/invoices/{id}/remind", paidInvoiceId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("fully paid")));
    }

    @Test
    @Order(4)
    @DisplayName("REM-04: Anti-spam guard skips invoice already reminded today when forceManualRun is false")
    void rem04_antiSpamGuardSkipsSameDayReminder() {
        var summary = billingReminderService.runDueReminders(false);
        assertTrue(summary.getSkippedAlreadyRemindedCount() >= 1);

        RentInvoice overdue = rentInvoiceRepository.findById(overdueInvoiceId).orElseThrow();
        assertEquals(1, overdue.getReminderCount());
    }

    @Test
    @Order(5)
    @DisplayName("REM-05: 7+ days overdue with reminderCount >= 3 creates OVERDUE_ESCALATION for Admin")
    void rem05_escalationCreatedForStaffAfterThreeReminders() {
        RentInvoice overdue = rentInvoiceRepository.findById(overdueInvoiceId).orElseThrow();
        overdue.setReminderCount(3);
        rentInvoiceRepository.save(overdue);

        var summary = billingReminderService.runDueReminders(true);
        assertTrue(summary.getEscalationsSentCount() >= 1);

        var adminNotifications = notificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(adminEmail);
        assertTrue(adminNotifications.stream()
                .anyMatch(n -> n.getType() == NotificationType.OVERDUE_ESCALATION
                        && overdueInvoiceId.equals(n.getRelatedInvoiceId())));
    }

    @Test
    @Order(6)
    @DisplayName("REM-06: Tenant fetches notifications, marks one read, and cannot mark another user's notification")
    void rem06_tenantNotificationsAndOwnershipCheck() throws Exception {
        MvcResult myRes = mockMvc.perform(get("/api/v1/notifications/my")
                        .header("Authorization", "Bearer " + tenant1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifications", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.unreadCount").value(greaterThanOrEqualTo(1)))
                .andReturn();

        tenant1NotificationId = ((Number) JsonPath.read(
                myRes.getResponse().getContentAsString(), "$.data.notifications[0].id")).longValue();

        // Tenant 2 cannot mark Tenant 1's notification read
        mockMvc.perform(patch("/api/v1/notifications/{id}/read", tenant1NotificationId)
                        .header("Authorization", "Bearer " + tenant2Token))
                .andExpect(status().isNotFound());

        // Tenant 1 marks their own notification read
        mockMvc.perform(patch("/api/v1/notifications/{id}/read", tenant1NotificationId)
                        .header("Authorization", "Bearer " + tenant1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readFlag").value(true));
    }

    private String registerUser(String fullName, String email, String phone, String role) {
        User user = userRepository.save(User.builder()
                .fullName(fullName)
                .email(email)
                .phone(phone)
                .password(passwordEncoder.encode("password123"))
                .role(Role.valueOf(role))
                .active(true)
                .build());
        return jwtService.generateToken(user);
    }

    private Long onboardTenant(String fullName, String email, String phone, String idProof) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/tenants/onboard")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "%s",
                                  "email": "%s",
                                  "phone": "%s",
                                  "password": "password123",
                                  "idProofType": "PAN",
                                  "idProofNumber": "%s",
                                  "emergencyContactName": "Emergency Contact",
                                  "emergencyContactPhone": "9876500000",
                                  "occupationOrCollege": "Engineer",
                                  "joiningDate": "%s"
                                }
                                """.formatted(fullName, email, phone, idProof, LocalDate.now().minusDays(20))))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.data.tenantId")).longValue();
    }

    private String login(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(res.getResponse().getContentAsString(), "$.data.token");
    }

    private Long allocateBed(Long tenantId, Long bedId) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/allocations")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tenantId": %d,
                                  "bedId": %d,
                                  "checkInDate": "%s"
                                }
                                """.formatted(tenantId, bedId, LocalDate.now().minusDays(20))))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.data.activeAllocationId")).longValue();
    }
}
