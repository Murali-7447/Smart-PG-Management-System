package com.pgmanagement.smartpg;

import com.jayway.jsonpath.JsonPath;
import com.pgmanagement.smartpg.entity.Role;
import com.pgmanagement.smartpg.entity.User;
import com.pgmanagement.smartpg.repository.*;
import com.pgmanagement.smartpg.security.JwtService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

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
class SmartPgEndToEndIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private RentInvoiceRepository rentInvoiceRepository;

    @Autowired
    private BedAllocationRepository bedAllocationRepository;

    @Autowired
    private TenantProfileRepository tenantProfileRepository;

    @Autowired
    private BedRepository bedRepository;

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private PropertyRepository propertyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private InAppNotificationRepository inAppNotificationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private final String runId = UUID.randomUUID().toString().substring(0, 6);
    private final String adminEmail = "admin_" + runId + "@smartpg.com";
    private final String wardenEmail = "warden_" + runId + "@smartpg.com";
    private final String tenant1Email = "tenant1_" + runId + "@smartpg.com";
    private final String tenant2Email = "tenant2_" + runId + "@smartpg.com";
    private final String tenant1IdProof = "AADHAAR-" + runId.toUpperCase() + "-001";
    private final String tenant2IdProof = "AADHAAR-" + runId.toUpperCase() + "-002";

    private String adminToken;
    private String wardenToken;
    private String tenant1Token;

    private Long propertyId;
    private Long bed101AId;
    private Long bed101BId;
    private Long tenant1Id;
    private Long tenant1AllocationId;
    private Long invoiceId;

    @AfterAll
    void cleanupTestData() {
        // Delete test records in reverse foreign-key order to keep smart_pg_db clean
        if (invoiceId != null) {
            paymentRepository.deleteAll(paymentRepository.findByInvoiceIdOrderByPaidAtDesc(invoiceId));
            rentInvoiceRepository.findById(invoiceId).ifPresent(rentInvoiceRepository::delete);
        }
        if (tenant1AllocationId != null) {
            bedAllocationRepository.findById(tenant1AllocationId).ifPresent(bedAllocationRepository::delete);
        }
        tenantProfileRepository.findByUserEmail(tenant1Email).ifPresent(tenantProfileRepository::delete);
        tenantProfileRepository.findByUserEmail(tenant2Email).ifPresent(tenantProfileRepository::delete);
        if (propertyId != null) {
            propertyRepository.findById(propertyId).ifPresent(propertyRepository::delete); // cascades rooms -> beds
        }
        List.of(adminEmail, wardenEmail, tenant1Email, tenant2Email).forEach(email -> {
            inAppNotificationRepository.deleteAll(
                    inAppNotificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(email));
            userRepository.findByEmail(email).ifPresent(userRepository::delete);
        });
    }

    // ==================== PHASE 1: AUTHENTICATION & RBAC ====================

    @Test
    @Order(1)
    @DisplayName("TC-01: Seed Admin and Warden accounts")
    void tc01_registerAdminAndWarden() {
        User admin = userRepository.save(User.builder()
                .fullName("Test Admin")
                .email(adminEmail)
                .phone("9876543210")
                .password(passwordEncoder.encode("password123"))
                .role(Role.ROLE_ADMIN)
                .active(true)
                .build());
        adminToken = jwtService.generateToken(admin);
        assertNotNull(adminToken);

        User warden = userRepository.save(User.builder()
                .fullName("Test Warden")
                .email(wardenEmail)
                .phone("9876543211")
                .password(passwordEncoder.encode("password123"))
                .role(Role.ROLE_WARDEN)
                .active(true)
                .build());
        wardenToken = jwtService.generateToken(warden);
        assertNotNull(wardenToken);
    }

    @Test
    @Order(2)
    @DisplayName("TC-02: Duplicate email registration (case-insensitive)")
    void tc02_duplicateEmailRegistration() throws Exception {
        String payload = """
                {
                  "fullName": "Duplicate Admin",
                  "email": "%s",
                  "phone": "9999999999",
                  "password": "password123",
                  "role": "ROLE_ADMIN"
                }
                """.formatted(adminEmail.toUpperCase());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("Email is already registered")));
    }

    @Test
    @Order(3)
    @DisplayName("TC-03: Register validation errors")
    void tc03_registerValidationErrors() throws Exception {
        String invalidPayload = """
                {
                  "fullName": "Invalid User",
                  "email": "not-an-email",
                  "phone": "",
                  "password": "123",
                  "role": "ROLE_TENANT"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.data.email").exists())
                .andExpect(jsonPath("$.data.password").exists())
                .andExpect(jsonPath("$.data.phone").exists());
    }

    @Test
    @Order(4)
    @DisplayName("TC-04: Login valid and invalid credentials")
    void tc04_loginValidAndBadCredentials() throws Exception {
        String validLogin = """
                {
                  "email": "%s",
                  "password": "password123"
                }
                """.formatted(adminEmail);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validLogin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").isNotEmpty());

        String badLogin = """
                {
                  "email": "%s",
                  "password": "wrongpassword"
                }
                """.formatted(adminEmail);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badLogin))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    @Order(5)
    @DisplayName("TC-05: /me endpoint with and without Bearer token")
    void tc05_meEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value(adminEmail));

        MvcResult unauthResult = mockMvc.perform(get("/api/v1/auth/me")).andReturn();
        int status = unauthResult.getResponse().getStatus();
        assertTrue(status == 401 || status == 403,
                "Expected 401 or 403 without token, got " + status);
    }

    // ==================== PHASE 2: PROPERTY, ROOM & BED INVENTORY ====================

    @Test
    @Order(6)
    @DisplayName("TC-06: RBAC enforcement - Warden cannot create property")
    void tc06_wardenCannotCreateProperty() throws Exception {
        String payload = """
                {
                  "name": "Unauthorized PG",
                  "address": "123 Main St",
                  "city": "Hyderabad",
                  "genderType": "BOYS",
                  "amenities": "WiFi,AC"
                }
                """;

        mockMvc.perform(post("/api/v1/properties")
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(7)
    @DisplayName("TC-07: Admin creates property")
    void tc07_adminCreatesProperty() throws Exception {
        String payload = """
                {
                  "name": "SmartPG Elite " + "%s",
                  "address": "Plot 42, Hitech City",
                  "city": "Hyderabad",
                  "genderType": "CO_LIVING",
                  "amenities": "WiFi,AC,Food,Laundry"
                }
                """.formatted(runId).replace("\" + \"", "");

        MvcResult res = mockMvc.perform(post("/api/v1/properties")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalRooms").value(0))
                .andExpect(jsonPath("$.data.totalBeds").value(0))
                .andReturn();

        Number id = JsonPath.read(res.getResponse().getContentAsString(), "$.data.id");
        propertyId = id.longValue();
    }

    @Test
    @Order(8)
    @DisplayName("TC-08: Add DOUBLE room with auto-generated beds 101-A and 101-B")
    void tc08_addRoomWithAutoBeds() throws Exception {
        String payload = """
                {
                  "roomNumber": "101",
                  "floorNumber": 1,
                  "sharingType": "DOUBLE",
                  "monthlyRentPerBed": 9500,
                  "securityDeposit": 15000,
                  "acAvailable": true
                }
                """;

        MvcResult res = mockMvc.perform(post("/api/v1/properties/{propertyId}/rooms", propertyId)
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalBeds").value(2))
                .andExpect(jsonPath("$.data.availableBeds").value(2))
                .andExpect(jsonPath("$.data.beds", hasSize(2)))
                .andExpect(jsonPath("$.data.beds[0].bedCode").value("101-A"))
                .andExpect(jsonPath("$.data.beds[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$.data.beds[1].bedCode").value("101-B"))
                .andExpect(jsonPath("$.data.beds[1].status").value("AVAILABLE"))
                .andReturn();

        String body = res.getResponse().getContentAsString();
        bed101AId = ((Number) JsonPath.read(body, "$.data.beds[0].id")).longValue();
        bed101BId = ((Number) JsonPath.read(body, "$.data.beds[1].id")).longValue();
    }

    @Test
    @Order(9)
    @DisplayName("TC-09: Duplicate room number in same property")
    void tc09_duplicateRoomNumber() throws Exception {
        String payload = """
                {
                  "roomNumber": "101",
                  "floorNumber": 1,
                  "sharingType": "DOUBLE",
                  "monthlyRentPerBed": 9500,
                  "securityDeposit": 15000,
                  "acAvailable": true
                }
                """;

        mockMvc.perform(post("/api/v1/properties/{propertyId}/rooms", propertyId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("Room 101 already exists")));
    }

    @Test
    @Order(10)
    @DisplayName("TC-10: Add room to non-existent property returns 404")
    void tc10_nonExistentProperty() throws Exception {
        String payload = """
                {
                  "roomNumber": "201",
                  "floorNumber": 2,
                  "sharingType": "SINGLE",
                  "monthlyRentPerBed": 12000,
                  "securityDeposit": 20000,
                  "acAvailable": false
                }
                """;

        mockMvc.perform(post("/api/v1/properties/{propertyId}/rooms", 999999L)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    // ==================== PHASE 3: TENANT ONBOARDING, KYC & ALLOCATION ====================

    @Test
    @Order(11)
    @DisplayName("TC-11: Onboard Tenant 1 with ROLE_TENANT and PENDING KYC")
    void tc11_onboardTenant1() throws Exception {
        String payload = """
                {
                  "fullName": "Rahul Sharma",
                  "email": "%s",
                  "phone": "9123456780",
                  "password": "tenantPassword1",
                  "idProofType": "AADHAAR",
                  "idProofNumber": "%s",
                  "emergencyContactName": "Suresh Sharma",
                  "emergencyContactPhone": "9123456789",
                  "occupationOrCollege": "Software Engineer",
                  "joiningDate": "2026-12-01"
                }
                """.formatted(tenant1Email, tenant1IdProof);

        MvcResult res = mockMvc.perform(post("/api/v1/tenants/onboard")
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.kycStatus").value("PENDING"))
                .andReturn();

        tenant1Id = ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.data.tenantId")).longValue();
        var user = userRepository.findByEmail(tenant1Email).orElseThrow();
        assertEquals(Role.ROLE_TENANT, user.getRole());
    }

    @Test
    @Order(12)
    @DisplayName("TC-12: Duplicate ID proof number (case-insensitive)")
    void tc12_duplicateIdProofNumber() throws Exception {
        String payload = """
                {
                  "fullName": "Clone Tenant",
                  "email": "clone_%s@smartpg.com",
                  "phone": "9123456781",
                  "password": "tenantPassword2",
                  "idProofType": "AADHAAR",
                  "idProofNumber": "%s",
                  "emergencyContactName": "Guardian",
                  "emergencyContactPhone": "9123456788",
                  "occupationOrCollege": "Student",
                  "joiningDate": "2026-12-01"
                }
                """.formatted(runId, tenant1IdProof.toLowerCase());

        mockMvc.perform(post("/api/v1/tenants/onboard")
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("ID proof number is already registered")));
    }

    @Test
    @Order(13)
    @DisplayName("TC-13: Warden verifies Tenant 1 KYC")
    void tc13_verifyTenant1Kyc() throws Exception {
        mockMvc.perform(patch("/api/v1/tenants/{tenantId}/kyc", tenant1Id)
                        .header("Authorization", "Bearer " + wardenToken)
                        .param("status", "VERIFIED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.kycStatus").value("VERIFIED"));
    }

    @Test
    @Order(14)
    @DisplayName("TC-14: Allocate bed 101-A to Tenant 1")
    void tc14_allocateBedToTenant1() throws Exception {
        String payload = """
                {
                  "tenantId": %d,
                  "bedId": %d,
                  "checkInDate": "2026-12-01"
                }
                """.formatted(tenant1Id, bed101AId);

        MvcResult res = mockMvc.perform(post("/api/v1/allocations")
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.bedCode").value("101-A"))
                .andExpect(jsonPath("$.data.activeAllocationId").isNumber())
                .andReturn();

        tenant1AllocationId = ((Number) JsonPath.read(
                res.getResponse().getContentAsString(), "$.data.activeAllocationId")).longValue();

        var bed = bedRepository.findById(bed101AId).orElseThrow();
        assertEquals("OCCUPIED", bed.getStatus().name());

        mockMvc.perform(get("/api/v1/properties")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == %d)].availableBeds".formatted(propertyId), contains(1)));
    }

    @Test
    @Order(15)
    @DisplayName("TC-15: Cannot double-book already occupied bed 101-A")
    void tc15_doubleBookOccupiedBed() throws Exception {
        String onboardPayload = """
                {
                  "fullName": "Priya Verma",
                  "email": "%s",
                  "phone": "9123456782",
                  "password": "tenantPassword2",
                  "idProofType": "AADHAAR",
                  "idProofNumber": "%s",
                  "emergencyContactName": "Anil Verma",
                  "emergencyContactPhone": "9123456787",
                  "occupationOrCollege": "Student",
                  "joiningDate": "2026-12-02"
                }
                """.formatted(tenant2Email, tenant2IdProof);

        MvcResult onboardRes = mockMvc.perform(post("/api/v1/tenants/onboard")
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(onboardPayload))
                .andExpect(status().isCreated())
                .andReturn();

        long tenant2Id = ((Number) JsonPath.read(
                onboardRes.getResponse().getContentAsString(), "$.data.tenantId")).longValue();

        String allocPayload = """
                {
                  "tenantId": %d,
                  "bedId": %d,
                  "checkInDate": "2026-12-02"
                }
                """.formatted(tenant2Id, bed101AId);

        mockMvc.perform(post("/api/v1/allocations")
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(allocPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("Selected bed 101-A is currently OCCUPIED")));
    }

    @Test
    @Order(16)
    @DisplayName("TC-16: Cannot allocate second active bed to Tenant 1")
    void tc16_doubleAllocateTenant() throws Exception {
        String payload = """
                {
                  "tenantId": %d,
                  "bedId": %d,
                  "checkInDate": "2026-12-02"
                }
                """.formatted(tenant1Id, bed101BId);

        mockMvc.perform(post("/api/v1/allocations")
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("Tenant already has an active bed allocation")));
    }

    @Test
    @Order(17)
    @DisplayName("TC-17: Cannot manually change status of occupied bed")
    void tc17_cannotChangeOccupiedBedStatus() throws Exception {
        mockMvc.perform(patch("/api/v1/beds/{bedId}/status", bed101AId)
                        .header("Authorization", "Bearer " + wardenToken)
                        .param("status", "MAINTENANCE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("Cannot manually change status of an OCCUPIED bed")));
    }

    @Test
    @Order(18)
    @DisplayName("TC-18: Tenant role RBAC on /tenants vs /tenants/me")
    void tc18_tenantRoleRbac() throws Exception {
        String loginPayload = """
                {
                  "email": "%s",
                  "password": "tenantPassword1"
                }
                """.formatted(tenant1Email);

        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginPayload))
                .andExpect(status().isOk())
                .andReturn();

        tenant1Token = JsonPath.read(loginRes.getResponse().getContentAsString(), "$.data.token");

        mockMvc.perform(get("/api/v1/tenants")
                        .header("Authorization", "Bearer " + tenant1Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/tenants/me")
                        .header("Authorization", "Bearer " + tenant1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value(tenant1Email));
    }

    // ==================== PHASE 4: BILLING, PAYMENTS & ANALYTICS ====================

    @Test
    @Order(19)
    @DisplayName("TC-19: Batch monthly invoice generation and idempotency")
    void tc19_generateMonthlyInvoicesIdempotent() throws Exception {
        String payload = """
                {
                  "billingMonth": "2026-12",
                  "dueDate": "2026-12-05",
                  "defaultElectricityCharges": 500
                }
                """;

        MvcResult firstRes = mockMvc.perform(post("/api/v1/billing/invoices/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].totalAmount").value(10000))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"))
                .andReturn();

        invoiceId = ((Number) JsonPath.read(
                firstRes.getResponse().getContentAsString(), "$.data[0].id")).longValue();

        // Second call for the same month must skip existing allocation (idempotent)
        mockMvc.perform(post("/api/v1/billing/invoices/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    @Order(20)
    @DisplayName("TC-20: Strict full-amount-only payment rejects partial and overpayment, accepts exact full amount")
    void tc20_partialOverpaymentAndFinalPayment() throws Exception {
        String partialPayload = """
                {
                  "invoiceId": %d,
                  "amount": 4000,
                  "paymentMode": "UPI",
                  "transactionReference": "UPI-REF-001",
                  "remarks": "Partial attempt"
                }
                """.formatted(invoiceId);

        mockMvc.perform(post("/api/v1/billing/payments")
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(partialPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("Partial payments are not allowed")));

        String overPayload = """
                {
                  "invoiceId": %d,
                  "amount": 15000,
                  "paymentMode": "CASH"
                }
                """.formatted(invoiceId);

        mockMvc.perform(post("/api/v1/billing/payments")
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("Overpayment is not allowed")));

        String finalPayload = """
                {
                  "invoiceId": %d,
                  "amount": 10000,
                  "paymentMode": "CASH",
                  "remarks": "Full balance"
                }
                """.formatted(invoiceId);

        mockMvc.perform(post("/api/v1/billing/payments")
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(finalPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.balanceDue").value(0));
    }

    @Test
    @Order(21)
    @DisplayName("TC-21: Reject payment on already PAID invoice")
    void tc21_payAlreadyPaidInvoice() throws Exception {
        String payload = """
                {
                  "invoiceId": %d,
                  "amount": 100,
                  "paymentMode": "UPI"
                }
                """.formatted(invoiceId);

        mockMvc.perform(post("/api/v1/billing/payments")
                        .header("Authorization", "Bearer " + wardenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("This invoice is already fully paid")));
    }

    @Test
    @Order(22)
    @DisplayName("TC-22: Financial summary and vacate bed lifecycle")
    void tc22_financialSummaryAndVacateBed() throws Exception {
        mockMvc.perform(get("/api/v1/billing/summary")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("billingMonth", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalBilledAmount").value(10000))
                .andExpect(jsonPath("$.data.totalCollectedAmount").value(10000))
                .andExpect(jsonPath("$.data.totalPendingAmount").value(0))
                .andExpect(jsonPath("$.data.occupiedBeds").value(1))
                .andExpect(jsonPath("$.data.occupancyPercentage").value(50.0));

        mockMvc.perform(post("/api/v1/allocations/{allocationId}/vacate", tenant1AllocationId)
                        .header("Authorization", "Bearer " + wardenToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        var bed = bedRepository.findById(bed101AId).orElseThrow();
        assertEquals("AVAILABLE", bed.getStatus().name());
    }
}
