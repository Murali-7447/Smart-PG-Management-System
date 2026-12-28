package com.pgmanagement.smartpg;

import com.jayway.jsonpath.JsonPath;
import com.pgmanagement.smartpg.entity.InvoiceStatus;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PaymentFlowIntegrationTest {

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

    private final String runId = UUID.randomUUID().toString().substring(0, 6);
    private final String adminEmail = "pay_admin_" + runId + "@smartpg.com";
    private final String tenant1Email = "pay_t1_" + runId + "@smartpg.com";
    private final String tenant2Email = "pay_t2_" + runId + "@smartpg.com";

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
        adminToken = registerUser("Pay Admin", adminEmail, "9876501111", "ROLE_ADMIN");

        String propRes = mockMvc.perform(post("/api/v1/properties")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "SmartPG Pay Test %s",
                                  "address": "HSR Layout",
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
                                  "roomNumber": "501",
                                  "floorNumber": 5,
                                  "sharingType": "DOUBLE",
                                  "monthlyRentPerBed": 10000,
                                  "securityDeposit": 15000,
                                  "acAvailable": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long bedAId = ((Number) JsonPath.read(roomRes, "$.data.beds[0].id")).longValue();
        Long bedBId = ((Number) JsonPath.read(roomRes, "$.data.beds[1].id")).longValue();

        Long t1Id = onboardTenant("Tenant One", tenant1Email, "9876543210", "PAN-PAY-1-" + runId);
        Long t2Id = onboardTenant("Tenant Two", tenant2Email, "9876543219", "PAN-PAY-2-" + runId);

        tenant1Token = login(tenant1Email, "password123");
        tenant2Token = login(tenant2Email, "password123");

        allocation1Id = allocateBed(t1Id, bedAId);
        allocation2Id = allocateBed(t2Id, bedBId);

        String invRes = mockMvc.perform(post("/api/v1/billing/invoices/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "billingMonth": "2026-11",
                                  "dueDate": "2026-11-05",
                                  "defaultElectricityCharges": 500
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        List<Number> ids = JsonPath.read(invRes, "$.data[?(@.tenantId == %d)].id".formatted(t1Id));
        invoice1Id = ids.get(0).longValue();
        List<Number> ids2 = JsonPath.read(invRes, "$.data[?(@.tenantId == %d)].id".formatted(t2Id));
        invoice2Id = ids2.get(0).longValue();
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
    @DisplayName("PF-01: ROLE_TENANT is blocked from mark-cash-paid endpoint with 403")
    void pf01_tenantBlockedFromMarkCashPaid() throws Exception {
        mockMvc.perform(post("/api/v1/billing/invoices/{invoiceId}/mark-cash-paid", invoice1Id)
                        .header("Authorization", "Bearer " + tenant1Token))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(2)
    @DisplayName("PF-02: Admin one-click mark-cash-paid settles invoice1 with mode CASH and returns WhatsApp link")
    void pf02_adminMarkCashPaidInvoice1Succeeds() throws Exception {
        mockMvc.perform(post("/api/v1/billing/invoices/{invoiceId}/mark-cash-paid", invoice1Id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.amount").value(10500))
                .andExpect(jsonPath("$.data.paymentMode").value("CASH"))
                .andExpect(jsonPath("$.data.receiptNumber").value(startsWith("RCPT-")))
                .andExpect(jsonPath("$.data.receiptDeliveryStatus").value("SIMULATED"))
                .andExpect(jsonPath("$.data.whatsappShareUrl").value(startsWith("https://wa.me/919876543210?text=")));

        var invoice = rentInvoiceRepository.findById(invoice1Id).orElseThrow();
        assertEquals(InvoiceStatus.PAID, invoice.getStatus());
    }

    @Test
    @Order(3)
    @DisplayName("PF-03: Double payment on already PAID invoice is blocked with 400")
    void pf03_doublePaymentBlocked() throws Exception {
        mockMvc.perform(post("/api/v1/billing/invoices/{invoiceId}/mark-cash-paid", invoice1Id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("already fully paid")));
    }

    @Test
    @Order(4)
    @DisplayName("PF-04: Admin one-click mark-cash-paid settles invoice2 with mode CASH and returns WhatsApp link")
    void pf04_adminMarkCashPaidInvoice2Succeeds() throws Exception {
        mockMvc.perform(post("/api/v1/billing/invoices/{invoiceId}/mark-cash-paid", invoice2Id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.amount").value(10500))
                .andExpect(jsonPath("$.data.paymentMode").value("CASH"))
                .andExpect(jsonPath("$.data.receiptNumber").value(startsWith("RCPT-")))
                .andExpect(jsonPath("$.data.receiptDeliveryStatus").value("SIMULATED"))
                .andExpect(jsonPath("$.data.whatsappShareUrl").value(startsWith("https://wa.me/919876543219?text=")));

        var invoice = rentInvoiceRepository.findById(invoice2Id).orElseThrow();
        assertEquals(InvoiceStatus.PAID, invoice.getStatus());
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
                                  "joiningDate": "2026-11-01"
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
                                  "checkInDate": "2026-11-01"
                                }
                                """.formatted(tenantId, bedId)))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.data.activeAllocationId")).longValue();
    }
}
