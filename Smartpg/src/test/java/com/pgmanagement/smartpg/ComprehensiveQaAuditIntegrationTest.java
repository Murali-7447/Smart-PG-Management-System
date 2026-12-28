package com.pgmanagement.smartpg;

import com.jayway.jsonpath.JsonPath;
import com.pgmanagement.smartpg.entity.BedStatus;
import com.pgmanagement.smartpg.entity.InvoiceStatus;
import com.pgmanagement.smartpg.entity.Role;
import com.pgmanagement.smartpg.entity.User;
import com.pgmanagement.smartpg.entity.enums.NotificationType;
import com.pgmanagement.smartpg.repository.*;
import com.pgmanagement.smartpg.scheduler.FeeReminderScheduler;
import com.pgmanagement.smartpg.scheduler.MonthlyInvoiceScheduler;
import com.pgmanagement.smartpg.security.JwtService;
import com.pgmanagement.smartpg.service.BillingService;
import org.springframework.scheduling.annotation.Scheduled;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Date;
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
class ComprehensiveQaAuditIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private RentInvoiceRepository rentInvoiceRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private InAppNotificationRepository inAppNotificationRepository;

    @Autowired
    private BillingService billingService;

    @Autowired
    private Clock smartPgClock;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private final String runId = UUID.randomUUID().toString().substring(0, 6);
    private final String adminEmail = "qa_admin_" + runId + "@smartpg.com";
    private final String wardenEmail = "qa_warden_" + runId + "@smartpg.com";
    private final String tenantEmail = "qa_tenant_" + runId + "@smartpg.com";
    private final String tenant2Email = "qa_tenant2_" + runId + "@smartpg.com";

    private String adminToken;
    private String wardenToken;
    private String tenantToken;
    private String tenant2Token;
    private Long wardenId;
    private Long property1Id;
    private Long property2Id;
    private Long bed1AId;
    private Long bed1BId;
    private Long tenant1Id;
    private Long tenant2Id;
    private Long allocation1Id;
    private Long invoice1Id;

    @BeforeAll
    void setupBaseFixtures() throws Exception {
        User admin = userRepository.save(User.builder()
                .fullName("QA Admin")
                .email(adminEmail)
                .phone("9876509001")
                .password(passwordEncoder.encode("password123"))
                .role(Role.ROLE_ADMIN)
                .active(true)
                .build());
        adminToken = jwtService.generateToken(admin);
    }

    @Test
    @Order(1)
    @DisplayName("QA-AUTH-01: Wrong password, unknown email, malformed/expired JWT, and unauthenticated requests are rejected")
    void qa01_authAndJwtNegativeCases() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "wrong-password"
                                }
                                """.formatted(adminEmail)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "nonexistent_%s@smartpg.com",
                                  "password": "password123"
                                }
                                """.formatted(runId)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/properties"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/properties")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isForbidden());

        String expiredToken = Jwts.builder()
                .subject(adminEmail)
                .issuedAt(new Date(System.currentTimeMillis() - 10_000))
                .expiration(new Date(System.currentTimeMillis() - 5_000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret)))
                .compact();

        mockMvc.perform(get("/api/v1/properties")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(2)
    @DisplayName("QA-STAFF-01: Admin creates/lists/toggles warden; deactivated warden cannot login; tenant/warden blocked")
    void qa02_staffWardenLifecycleAndRbac() throws Exception {
        MvcResult createRes = mockMvc.perform(post("/api/v1/staff/wardens")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "QA Warden",
                                  "email": "%s",
                                  "phone": "9876509002",
                                  "password": "password123"
                                }
                                """.formatted(wardenEmail)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.active").value(true))
                .andReturn();
        wardenId = ((Number) JsonPath.read(createRes.getResponse().getContentAsString(), "$.data.id")).longValue();

        // Duplicate warden email rejected
        mockMvc.perform(post("/api/v1/staff/wardens")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "QA Warden Dup",
                                  "email": "%s",
                                  "phone": "9876509003",
                                  "password": "password123"
                                }
                                """.formatted(wardenEmail)))
                .andExpect(status().isBadRequest());

        wardenToken = login(wardenEmail, "password123");

        // Warden blocked from Admin-only staff endpoints
        mockMvc.perform(get("/api/v1/staff/wardens")
                        .header("Authorization", "Bearer " + wardenToken))
                .andExpect(status().isForbidden());

        // Non-existent warden toggle returns 404
        mockMvc.perform(patch("/api/v1/staff/wardens/999999/toggle-status")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        // Deactivate warden -> login blocked
        mockMvc.perform(patch("/api/v1/staff/wardens/{id}/toggle-status", wardenId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123"
                                }
                                """.formatted(wardenEmail)))
                .andExpect(status().isUnauthorized());

        // Reactivate warden for subsequent tests
        mockMvc.perform(patch("/api/v1/staff/wardens/{id}/toggle-status", wardenId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));
        wardenToken = login(wardenEmail, "password123");
    }

    @Test
    @Order(3)
    @DisplayName("QA-PROP-01: Property/Room/Bed creation, duplicate room guard, cross-property room allowed, and 404s")
    void qa03_propertyRoomBedAudit() throws Exception {
        property1Id = createProperty("QA Block A " + runId);
        property2Id = createProperty("QA Block B " + runId);

        String room1Res = mockMvc.perform(post("/api/v1/properties/{id}/rooms", property1Id)
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roomNumber": "101",
                                  "floorNumber": 1,
                                  "sharingType": "DOUBLE",
                                  "monthlyRentPerBed": 9000,
                                  "securityDeposit": 12000,
                                  "acAvailable": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalBeds").value(2))
                .andReturn().getResponse().getContentAsString();

        bed1AId = ((Number) JsonPath.read(room1Res, "$.data.beds[0].id")).longValue();
        bed1BId = ((Number) JsonPath.read(room1Res, "$.data.beds[1].id")).longValue();

        // Duplicate room in same property rejected
        mockMvc.perform(post("/api/v1/properties/{id}/rooms", property1Id)
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roomNumber": "101",
                                  "floorNumber": 1,
                                  "sharingType": "SINGLE",
                                  "monthlyRentPerBed": 9000,
                                  "securityDeposit": 12000,
                                  "acAvailable": false
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Same room number in different property allowed
        mockMvc.perform(post("/api/v1/properties/{id}/rooms", property2Id)
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roomNumber": "101",
                                  "floorNumber": 1,
                                  "sharingType": "TRIPLE",
                                  "monthlyRentPerBed": 8000,
                                  "securityDeposit": 10000,
                                  "acAvailable": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalBeds").value(3));

        // Non-existent property 404
        mockMvc.perform(get("/api/v1/properties/999999/rooms")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(4)
    @DisplayName("QA-TENANT-01: Tenant onboarding, double-allocation block, occupied bed guard, and RBAC")
    void qa04_tenantAllocationAndGuards() throws Exception {
        tenant1Id = onboardTenant("QA Tenant 1", tenantEmail, "9876509010", "PAN-QA1-" + runId);
        tenant2Id = onboardTenant("QA Tenant 2", tenant2Email, "9876509011", "PAN-QA2-" + runId);
        tenantToken = login(tenantEmail, "password123");
        tenant2Token = login(tenant2Email, "password123");

        // Tenant cannot create property or list all tenants
        mockMvc.perform(post("/api/v1/properties")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Unauthorized PG",
                                  "address": "Addr",
                                  "city": "City",
                                  "genderType": "CO_LIVING"
                                }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/tenants")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());

        // Allocate bed1A to tenant1
        allocation1Id = allocateBed(tenant1Id, bed1AId);

        // Manually setting OCCUPIED bed to AVAILABLE/MAINTENANCE is blocked
        mockMvc.perform(patch("/api/v1/beds/{bedId}/status", bed1AId)
                        .header("Authorization", "Bearer " + adminToken)
                        .param("status", BedStatus.MAINTENANCE.name()))
                .andExpect(status().isBadRequest());

        // Double-allocating tenant1 to bed1B is blocked
        mockMvc.perform(post("/api/v1/allocations")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tenantId": %d,
                                  "bedId": %d,
                                  "checkInDate": "%s"
                                }
                                """.formatted(tenant1Id, bed1BId, LocalDate.now(smartPgClock))))
                .andExpect(status().isBadRequest());

        // Allocating already OCCUPIED bed1A to tenant2 is blocked
        mockMvc.perform(post("/api/v1/allocations")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tenantId": %d,
                                  "bedId": %d,
                                  "checkInDate": "%s"
                                }
                                """.formatted(tenant2Id, bed1AId, LocalDate.now(smartPgClock))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(5)
    @DisplayName("QA-BILL-01: Invoice idempotency, overpayment guard, Razorpay tampered orderId, and RBAC")
    void qa05_billingAndRazorpayEdgeCases() throws Exception {
        LocalDate today = LocalDate.now(smartPgClock);
        String billingMonth = today.getYear() + "-" + String.format("%02d", today.getMonthValue());

        String invRes = mockMvc.perform(post("/api/v1/billing/invoices/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "billingMonth": "%s",
                                  "dueDate": "%s",
                                  "defaultElectricityCharges": 500
                                }
                                """.formatted(billingMonth, today.plusDays(5))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        List<Number> ids = JsonPath.read(invRes, "$.data[?(@.tenantId == %d)].id".formatted(tenant1Id));
        assertFalse(ids.isEmpty());
        invoice1Id = ids.get(0).longValue();

        // Repeat generate creates 0 duplicate invoices
        mockMvc.perform(post("/api/v1/billing/invoices/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "billingMonth": "%s",
                                  "dueDate": "%s",
                                  "defaultElectricityCharges": 500
                                }
                                """.formatted(billingMonth, today.plusDays(5))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data", hasSize(0)));

        // Overpayment rejected
        mockMvc.perform(post("/api/v1/billing/payments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "invoiceId": %d,
                                  "amount": 999999,
                                  "paymentMode": "UPI"
                                }
                                """.formatted(invoice1Id)))
                .andExpect(status().isBadRequest());

        // Razorpay mismatched orderId rejected and invoice stays unpaid with 0 payments
        var invoice = rentInvoiceRepository.findById(invoice1Id).orElseThrow();
        invoice.setRazorpayOrderId("order_expected_" + runId);
        rentInvoiceRepository.save(invoice);

        mockMvc.perform(post("/api/v1/billing/razorpay/verify")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "invoiceId": %d,
                                  "razorpayOrderId": "order_tampered_%s",
                                  "razorpayPaymentId": "pay_123",
                                  "razorpaySignature": "sig_123"
                                }
                                """.formatted(invoice1Id, runId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("does not match")));

        assertEquals(InvoiceStatus.PENDING, rentInvoiceRepository.findById(invoice1Id).orElseThrow().getStatus());
        assertEquals(0, paymentRepository.findByInvoiceIdOrderByPaidAtDesc(invoice1Id).size());

        // Tenant blocked from mark-cash-paid and billing summary
        mockMvc.perform(post("/api/v1/billing/invoices/{id}/mark-cash-paid", invoice1Id)
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/billing/summary")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(6)
    @DisplayName("QA-OPS-01: Complaints & Notices validation, RBAC, and GlobalExceptionHandler malformed JSON/param handling")
    void qa06_operationsAndGlobalExceptionHandler() throws Exception {
        // Malformed JSON body -> 400 (never 500)
        mockMvc.perform(post("/api/v1/operations/complaints")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ malformed json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Invalid query param type -> 400 (never 500)
        mockMvc.perform(get("/api/v1/mess/headcount")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("propertyId", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Tenant creates valid complaint
        mockMvc.perform(post("/api/v1/operations/complaints")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "category": "ELECTRICAL",
                                  "priority": "HIGH",
                                  "title": "Fan regulator issue",
                                  "description": "Ceiling fan runs only at max speed"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("OPEN"));

        // Tenant2 has 0 complaints (isolation)
        mockMvc.perform(get("/api/v1/operations/complaints/my")
                        .header("Authorization", "Bearer " + tenant2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));

        // Tenant blocked from creating notices
        mockMvc.perform(post("/api/v1/operations/notices")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Unauthorized Notice",
                                  "content": "Should fail",
                                  "noticeType": "GENERAL"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(7)
    @DisplayName("QA-MESS-01: Empty property headcount (no divide-by-zero), >30 days guard, and partial-day rebate exclusion")
    void qa07_messEdgeCases() throws Exception {
        LocalDate today = LocalDate.now(smartPgClock);

        // Empty property2 has 0 residents -> platesToCook = 0, optOutPercentage = 0.0
        mockMvc.perform(get("/api/v1/mess/headcount")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("propertyId", String.valueOf(property2Id))
                        .param("date", today.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalActiveResidents").value(0))
                .andExpect(jsonPath("$.data.meals[0].platesToCook").value(0))
                .andExpect(jsonPath("$.data.meals[0].optOutPercentage").value(0.0));

        // > 30 days ahead opt-out rejected
        mockMvc.perform(post("/api/v1/mess/opt-out")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "mealDate": "%s",
                                  "mealType": "DINNER",
                                  "skipped": true
                                }
                                """.formatted(today.plusDays(35))))
                .andExpect(status().isBadRequest());

        // Skipping only 2 of 3 meals does NOT count as a full skipped day for rebate
        LocalDate partialDay = today.plusDays(3);
        for (String meal : List.of("BREAKFAST", "LUNCH")) {
            mockMvc.perform(post("/api/v1/mess/opt-out")
                            .header("Authorization", "Bearer " + tenantToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "mealDate": "%s",
                                      "mealType": "%s",
                                      "skipped": true
                                    }
                                    """.formatted(partialDay, meal)))
                    .andExpect(status().isOk());
        }

        String month = partialDay.getYear() + "-" + String.format("%02d", partialDay.getMonthValue());
        mockMvc.perform(get("/api/v1/mess/my-rebate-summary")
                        .header("Authorization", "Bearer " + tenantToken)
                        .param("month", month))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullSkippedDaysCount").value(0))
                .andExpect(jsonPath("$.data.eligible").value(false));
    }

    @Test
    @Order(8)
    @DisplayName("QA-SEC-01: Public registration forces ROLE_TENANT even if ROLE_ADMIN or ROLE_WARDEN is passed")
    void qa08_publicRegisterForcesTenantRole() throws Exception {
        String escalatedEmail = "qa_escalate_" + runId + "@smartpg.com";
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Attempted Admin",
                                  "email": "%s",
                                  "phone": "9876509099",
                                  "password": "password123",
                                  "role": "ROLE_ADMIN"
                                }
                                """.formatted(escalatedEmail)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("ROLE_TENANT"))
                .andReturn();

        String token = JsonPath.read(res.getResponse().getContentAsString(), "$.data.token");
        mockMvc.perform(get("/api/v1/staff/wardens")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(9)
    @DisplayName("QA-SEC-02: Property-specific notice isolation for assigned tenants, unassigned tenants, and staff")
    void qa09_propertySpecificNoticeIsolation() throws Exception {
        String globalTitle = "Global Notice " + runId;
        String prop1Title = "Property 1 Notice " + runId;
        String prop2Title = "Property 2 Notice " + runId;

        mockMvc.perform(post("/api/v1/operations/notices")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "content": "Visible to all",
                                  "noticeType": "GENERAL"
                                }
                                """.formatted(globalTitle)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/operations/notices")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "content": "Only Property 1",
                                  "noticeType": "MAINTENANCE",
                                  "propertyId": %d
                                }
                                """.formatted(prop1Title, property1Id)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/operations/notices")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "content": "Only Property 2",
                                  "noticeType": "MAINTENANCE",
                                  "propertyId": %d
                                }
                                """.formatted(prop2Title, property2Id)))
                .andExpect(status().isCreated());

        // Tenant 1 (allocated to property1) sees global + property1, NOT property2
        mockMvc.perform(get("/api/v1/operations/notices")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", hasItems(globalTitle, prop1Title)))
                .andExpect(jsonPath("$.data[*].title", not(hasItem(prop2Title))));

        // Tenant 2 (unassigned) sees global ONLY, NOT property1 or property2
        mockMvc.perform(get("/api/v1/operations/notices")
                        .header("Authorization", "Bearer " + tenant2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", hasItem(globalTitle)))
                .andExpect(jsonPath("$.data[*].title", not(hasItem(prop1Title))))
                .andExpect(jsonPath("$.data[*].title", not(hasItem(prop2Title))));

        // Admin and Warden see all 3 notices
        mockMvc.perform(get("/api/v1/operations/notices")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", hasItems(globalTitle, prop1Title, prop2Title)));

        mockMvc.perform(get("/api/v1/operations/notices")
                        .header("Authorization", "Bearer " + wardenToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", hasItems(globalTitle, prop1Title, prop2Title)));
    }

    @Test
    @Order(10)
    @DisplayName("QA-PAY-01: Bill generation creates BILL_GENERATED (no receipt), strict full-amount-only + legacy PARTIAL clearance, PAYMENT_RECEIPT post-payment, and scheduler IST checks")
    void qa10_strictFullAmountAndPostPaymentReceiptAndSchedulers() throws Exception {
        var invoice = rentInvoiceRepository.findById(invoice1Id).orElseThrow();

        // 1. Invoice generation created BILL_GENERATED notification and 0 PAYMENT_RECEIPT / Payment rows
        var billNotifications = inAppNotificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(tenantEmail);
        assertTrue(billNotifications.stream().anyMatch(n -> n.getType() == NotificationType.BILL_GENERATED));
        assertTrue(billNotifications.stream().noneMatch(n -> n.getType() == NotificationType.PAYMENT_RECEIPT));
        assertEquals(0, paymentRepository.findByInvoiceIdOrderByPaidAtDesc(invoice1Id).size());

        // 2. Partial payment (< remaining) rejected with 400 and 0 Payment rows created
        mockMvc.perform(post("/api/v1/billing/payments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "invoiceId": %d,
                                  "amount": 1000,
                                  "paymentMode": "UPI"
                                }
                                """.formatted(invoice1Id)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Partial payments are not allowed")));
        assertEquals(0, paymentRepository.findByInvoiceIdOrderByPaidAtDesc(invoice1Id).size());

        // 3. Seed legacy PARTIAL state (e.g., 2000 paid out of 9500 -> remaining 7500)
        invoice.setAmountPaid(new BigDecimal("2000.00"));
        invoice.setStatus(InvoiceStatus.PARTIAL);
        rentInvoiceRepository.save(invoice);

        // Less than remaining (5000 < 7500) rejected
        mockMvc.perform(post("/api/v1/billing/payments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "invoiceId": %d,
                                  "amount": 5000,
                                  "paymentMode": "CASH"
                                }
                                """.formatted(invoice1Id)))
                .andExpect(status().isBadRequest());

        // Exact remaining (7500) via mark-cash-paid succeeds, flips to PAID, creates PAYMENT_RECEIPT notification
        mockMvc.perform(post("/api/v1/billing/invoices/{id}/mark-cash-paid", invoice1Id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.receiptNumber").value(startsWith("RCPT-")))
                .andExpect(jsonPath("$.data.whatsappShareUrl").value(startsWith("https://wa.me/91")));

        assertEquals(InvoiceStatus.PAID, rentInvoiceRepository.findById(invoice1Id).orElseThrow().getStatus());
        var afterPayNotifications = inAppNotificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(tenantEmail);
        assertTrue(afterPayNotifications.stream().anyMatch(n -> n.getType() == NotificationType.PAYMENT_RECEIPT));

        // 4. Reminders auto-stop on PAID invoice (manual remind rejected with 400)
        mockMvc.perform(post("/api/v1/billing/invoices/{id}/remind", invoice1Id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        // 5. Verify MonthlyInvoiceScheduler runs idempotently and FeeReminderScheduler has Asia/Kolkata zone
        MonthlyInvoiceScheduler monthlyScheduler = new MonthlyInvoiceScheduler(billingService, smartPgClock);
        int generated = monthlyScheduler.generateForMonth(YearMonth.now(smartPgClock));
        assertEquals(0, generated);

        Scheduled feeScheduled = FeeReminderScheduler.class
                .getMethod("executeDailyFeeReminders")
                .getAnnotation(Scheduled.class);
        assertNotNull(feeScheduled);
        assertEquals("Asia/Kolkata", feeScheduled.zone());
    }

    private Long createProperty(String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/properties")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "address": "100 Feet Road",
                                  "city": "Bengaluru",
                                  "genderType": "CO_LIVING",
                                  "amenities": "WiFi,Laundry"
                                }
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.data.id")).longValue();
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
                                """.formatted(fullName, email, phone, idProof, LocalDate.now(smartPgClock))))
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
                                """.formatted(tenantId, bedId, LocalDate.now(smartPgClock))))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.data.activeAllocationId")).longValue();
    }
}
