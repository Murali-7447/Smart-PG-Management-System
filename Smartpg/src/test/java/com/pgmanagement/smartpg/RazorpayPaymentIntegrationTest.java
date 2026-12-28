package com.pgmanagement.smartpg;

import com.jayway.jsonpath.JsonPath;
import com.pgmanagement.smartpg.entity.InvoiceStatus;
import com.pgmanagement.smartpg.entity.Role;
import com.pgmanagement.smartpg.entity.User;
import com.pgmanagement.smartpg.repository.*;
import com.pgmanagement.smartpg.security.JwtService;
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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RazorpayPaymentIntegrationTest {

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
    private PropertyRepository propertyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private InAppNotificationRepository inAppNotificationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    private final String runId = UUID.randomUUID().toString().substring(0, 6);
    private final String adminEmail = "rzp_admin_" + runId + "@smartpg.com";
    private final String tenant1Email = "rzp_t1_" + runId + "@smartpg.com";
    private final String tenant2Email = "rzp_t2_" + runId + "@smartpg.com";
    private final String testOrderId = "order_test_" + runId;
    private final String testPaymentId = "pay_test_" + runId;

    private String adminToken;
    private String tenant1Token;
    private String tenant2Token;

    private Long propertyId;
    private Long allocation1Id;
    private Long allocation2Id;
    private Long invoice1Id;
    private Long invoice2Id;

    @BeforeAll
    void setupFixtures() throws Exception {
        adminToken = registerUser("Razorpay Admin", adminEmail, "9876502222", "ROLE_ADMIN");

        String propRes = mockMvc.perform(post("/api/v1/properties")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "SmartPG Razorpay Test %s",
                                  "address": "Koramangala",
                                  "city": "Bengaluru",
                                  "genderType": "CO_LIVING",
                                  "amenities": "WiFi,AC"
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
                                  "roomNumber": "601",
                                  "floorNumber": 6,
                                  "sharingType": "DOUBLE",
                                  "monthlyRentPerBed": 12000,
                                  "securityDeposit": 20000,
                                  "acAvailable": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long bedAId = ((Number) JsonPath.read(roomRes, "$.data.beds[0].id")).longValue();
        Long bedBId = ((Number) JsonPath.read(roomRes, "$.data.beds[1].id")).longValue();

        Long t1Id = onboardTenant("Rzp Tenant One", tenant1Email, "9876543210", "PAN-RZP-1-" + runId);
        Long t2Id = onboardTenant("Rzp Tenant Two", tenant2Email, "9876543219", "PAN-RZP-2-" + runId);

        tenant1Token = login(tenant1Email, "password123");
        tenant2Token = login(tenant2Email, "password123");

        allocation1Id = allocateBed(t1Id, bedAId);
        allocation2Id = allocateBed(t2Id, bedBId);

        String invRes = mockMvc.perform(post("/api/v1/billing/invoices/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "billingMonth": "2027-01",
                                  "dueDate": "2027-01-05",
                                  "defaultElectricityCharges": 500
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        List<Number> ids1 = JsonPath.read(invRes, "$.data[?(@.tenantId == %d)].id".formatted(t1Id));
        invoice1Id = ids1.get(0).longValue();
        List<Number> ids2 = JsonPath.read(invRes, "$.data[?(@.tenantId == %d)].id".formatted(t2Id));
        invoice2Id = ids2.get(0).longValue();

        var invoice1 = rentInvoiceRepository.findById(invoice1Id).orElseThrow();
        invoice1.setRazorpayOrderId(testOrderId);
        rentInvoiceRepository.save(invoice1);
    }

    @AfterAll
    void cleanup() {
        List.of(invoice1Id, invoice2Id).forEach(id -> {
            if (id != null) {
                paymentRepository.deleteAll(paymentRepository.findByInvoiceIdOrderByPaidAtDesc(id));
                rentInvoiceRepository.findById(id).ifPresent(rentInvoiceRepository::delete);
            }
        });
        List.of(allocation1Id, allocation2Id).forEach(id -> {
            if (id != null) {
                bedAllocationRepository.findById(id).ifPresent(bedAllocationRepository::delete);
            }
        });
        tenantProfileRepository.findByUserEmail(tenant1Email).ifPresent(tenantProfileRepository::delete);
        tenantProfileRepository.findByUserEmail(tenant2Email).ifPresent(tenantProfileRepository::delete);
        if (propertyId != null) {
            propertyRepository.findById(propertyId).ifPresent(propertyRepository::delete);
        }
        List.of(adminEmail, tenant1Email, tenant2Email).forEach(email -> {
            inAppNotificationRepository.deleteAll(
                    inAppNotificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(email));
            userRepository.findByEmail(email).ifPresent(userRepository::delete);
        });
    }

    @Test
    @Order(1)
    @DisplayName("RZP-01: ROLE_ADMIN is blocked from tenant Razorpay endpoints with 403")
    void rzp01_adminBlockedFromTenantEndpoints() throws Exception {
        mockMvc.perform(post("/api/v1/billing/razorpay/create-order/{invoiceId}", invoice1Id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/billing/razorpay/verify")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "invoiceId": %d,
                                  "razorpayOrderId": "%s",
                                  "razorpayPaymentId": "%s",
                                  "razorpaySignature": "invalid_sig"
                                }
                                """.formatted(invoice1Id, testOrderId, testPaymentId)))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(2)
    @DisplayName("RZP-02: Cross-tenant Razorpay order creation and verification are blocked with 400")
    void rzp02_crossTenantBlocked() throws Exception {
        mockMvc.perform(post("/api/v1/billing/razorpay/create-order/{invoiceId}", invoice1Id)
                        .header("Authorization", "Bearer " + tenant2Token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("not authorized")));

        mockMvc.perform(post("/api/v1/billing/razorpay/verify")
                        .header("Authorization", "Bearer " + tenant2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "invoiceId": %d,
                                  "razorpayOrderId": "%s",
                                  "razorpayPaymentId": "%s",
                                  "razorpaySignature": "invalid_sig"
                                }
                                """.formatted(invoice1Id, testOrderId, testPaymentId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("not authorized")));
    }

    @Test
    @Order(3)
    @DisplayName("RZP-03: Invalid Razorpay HMAC signature is rejected with 400")
    void rzp03_invalidSignatureRejected() throws Exception {
        mockMvc.perform(post("/api/v1/billing/razorpay/verify")
                        .header("Authorization", "Bearer " + tenant1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "invoiceId": %d,
                                  "razorpayOrderId": "%s",
                                  "razorpayPaymentId": "%s",
                                  "razorpaySignature": "tampered_signature_123"
                                }
                                """.formatted(invoice1Id, testOrderId, testPaymentId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("Invalid Razorpay payment signature")));
    }

    @Test
    @Order(4)
    @DisplayName("RZP-04: Valid HMAC-SHA256 verification returns 200, flips invoice to PAID, and returns WhatsApp share URL")
    void rzp04_validHmacVerificationSucceeds() throws Exception {
        String validSignature = computeHmacSha256(testOrderId + "|" + testPaymentId, razorpayKeySecret);

        mockMvc.perform(post("/api/v1/billing/razorpay/verify")
                        .header("Authorization", "Bearer " + tenant1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "invoiceId": %d,
                                  "razorpayOrderId": "%s",
                                  "razorpayPaymentId": "%s",
                                  "razorpaySignature": "%s"
                                }
                                """.formatted(invoice1Id, testOrderId, testPaymentId, validSignature)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.amount").value(12500))
                .andExpect(jsonPath("$.data.transactionReference").value(testPaymentId))
                .andExpect(jsonPath("$.data.receiptNumber").value(startsWith("RCPT-")))
                .andExpect(jsonPath("$.data.receiptDeliveryStatus").value("SIMULATED"))
                .andExpect(jsonPath("$.data.whatsappShareUrl").value(startsWith("https://wa.me/919876543210?text=")));

        var invoice = rentInvoiceRepository.findById(invoice1Id).orElseThrow();
        assertEquals(InvoiceStatus.PAID, invoice.getStatus());
    }

    @Test
    @Order(5)
    @DisplayName("RZP-05: Already PAID invoice is blocked on create-order and verify with 400")
    void rzp05_alreadyPaidBlocked() throws Exception {
        mockMvc.perform(post("/api/v1/billing/razorpay/create-order/{invoiceId}", invoice1Id)
                        .header("Authorization", "Bearer " + tenant1Token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("already fully paid")));

        String validSignature = computeHmacSha256(testOrderId + "|" + testPaymentId, razorpayKeySecret);

        mockMvc.perform(post("/api/v1/billing/razorpay/verify")
                        .header("Authorization", "Bearer " + tenant1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "invoiceId": %d,
                                  "razorpayOrderId": "%s",
                                  "razorpayPaymentId": "%s",
                                  "razorpaySignature": "%s"
                                }
                                """.formatted(invoice1Id, testOrderId, testPaymentId, validSignature)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("already fully paid")));
    }

    private String computeHmacSha256(String data, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec secretKeySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        mac.init(secretKeySpec);
        byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hash);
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
                                  "joiningDate": "2027-01-01"
                                }
                                """.formatted(fullName, email, phone, idProof)))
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
                                  "checkInDate": "2027-01-01"
                                }
                                """.formatted(tenantId, bedId)))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.data.activeAllocationId")).longValue();
    }
}
