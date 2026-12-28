package com.pgmanagement.smartpg;

import com.jayway.jsonpath.JsonPath;
import com.pgmanagement.smartpg.entity.BedStatus;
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
class ExitSettlementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ExitSettlementRepository exitSettlementRepository;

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
    private final String adminEmail = "exit_admin_" + runId + "@smartpg.com";
    private final String tenant1Email = "exit_t1_" + runId + "@smartpg.com";
    private final String tenant2Email = "exit_t2_" + runId + "@smartpg.com";

    private String adminToken;
    private String tenant1Token;
    private String tenant2Token;

    private Long propertyId;
    private Long bed1Id;
    private Long bed2Id;
    private Long allocation1Id;
    private Long allocation2Id;
    private Long invoice1Id;
    private Long invoice2Id;
    private Long settlement1Id;

    @BeforeAll
    void setupFixtures() throws Exception {
        adminToken = registerUser("Exit Admin", adminEmail, "9876511111", "ROLE_ADMIN");

        String propRes = mockMvc.perform(post("/api/v1/properties")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "SmartPG Exit Test %s",
                                  "address": "Koramangala",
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
                                  "roomNumber": "601",
                                  "floorNumber": 6,
                                  "sharingType": "DOUBLE",
                                  "monthlyRentPerBed": 10000,
                                  "securityDeposit": 15000,
                                  "acAvailable": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        bed1Id = ((Number) JsonPath.read(roomRes, "$.data.beds[0].id")).longValue();
        bed2Id = ((Number) JsonPath.read(roomRes, "$.data.beds[1].id")).longValue();

        Long t1Id = onboardTenant("Exit Tenant 1", tenant1Email, "9876512221", "PAN-EXIT-1-" + runId);
        Long t2Id = onboardTenant("Exit Tenant 2", tenant2Email, "9876512222", "PAN-EXIT-2-" + runId);

        tenant1Token = login(tenant1Email, "password123");
        tenant2Token = login(tenant2Email, "password123");

        allocation1Id = allocateBed(t1Id, bed1Id);
        allocation2Id = allocateBed(t2Id, bed2Id);

        String invRes = mockMvc.perform(post("/api/v1/billing/invoices/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "billingMonth": "2026-10",
                                  "dueDate": "2026-10-05",
                                  "defaultElectricityCharges": 500
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        List<Number> ids1 = JsonPath.read(invRes, "$.data[?(@.tenantId == %d)].id".formatted(t1Id));
        invoice1Id = ids1.get(0).longValue();
        List<Number> ids2 = JsonPath.read(invRes, "$.data[?(@.tenantId == %d)].id".formatted(t2Id));
        invoice2Id = ids2.get(0).longValue();
    }

    @AfterAll
    void cleanup() {
        List.of(allocation1Id, allocation2Id).forEach(allocId -> {
            if (allocId != null) {
                exitSettlementRepository.findByAllocationId(allocId).ifPresent(exitSettlementRepository::delete);
            }
        });
        List.of(invoice1Id, invoice2Id).forEach(invId -> {
            if (invId != null) {
                paymentRepository.deleteAll(paymentRepository.findByInvoiceIdOrderByPaidAtDesc(invId));
                rentInvoiceRepository.findById(invId).ifPresent(rentInvoiceRepository::delete);
            }
        });
        List.of(allocation1Id, allocation2Id).forEach(allocId -> {
            if (allocId != null) {
                bedAllocationRepository.findById(allocId).ifPresent(bedAllocationRepository::delete);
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
    @DisplayName("EX-01: Tenant initiates notice and appears in Admin upcoming vacancies")
    void ex01_initiateNoticeAndAppearInUpcomingVacancies() throws Exception {
        String vacateDate = LocalDate.now().plusDays(15).toString();
        mockMvc.perform(post("/api/v1/exits/notice")
                        .header("Authorization", "Bearer " + tenant1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "expectedVacateDate": "%s",
                                  "reason": "Job relocation"
                                }
                                """.formatted(vacateDate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.allocationId").value(allocation1Id));

        mockMvc.perform(get("/api/v1/exits/upcoming-vacancies")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.allocationId == %d)].tenantName".formatted(allocation1Id),
                        contains("Exit Tenant 1")));
    }

    @Test
    @Order(2)
    @DisplayName("EX-02: Duplicate notice on NOTICE_PERIOD allocation is rejected with 400")
    void ex02_duplicateNoticeRejected() throws Exception {
        String vacateDate = LocalDate.now().plusDays(20).toString();
        mockMvc.perform(post("/api/v1/exits/notice")
                        .header("Authorization", "Bearer " + tenant1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "expectedVacateDate": "%s"
                                }
                                """.formatted(vacateDate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("ACTIVE allocation")));
    }

    @Test
    @Order(3)
    @DisplayName("EX-03: Tenant withdraws notice and re-initiates notice")
    void ex03_withdrawAndReinitiateNotice() throws Exception {
        mockMvc.perform(post("/api/v1/exits/notice/withdraw")
                        .header("Authorization", "Bearer " + tenant1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        String vacateDate = LocalDate.now().plusDays(10).toString();
        mockMvc.perform(post("/api/v1/exits/notice")
                        .header("Authorization", "Bearer " + tenant1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "expectedVacateDate": "%s",
                                  "reason": "Moving out earlier"
                                }
                                """.formatted(vacateDate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @Order(4)
    @DisplayName("EX-04: ROLE_TENANT is blocked from /upcoming-vacancies and /settle with 403")
    void ex04_tenantBlockedFromStaffEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/exits/upcoming-vacancies")
                        .header("Authorization", "Bearer " + tenant1Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/exits/{allocationId}/settle", allocation1Id)
                        .header("Authorization", "Bearer " + tenant1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "actualCheckOutDate": "%s",
                                  "damageDeductions": 0,
                                  "waiveShortNoticePenalty": false,
                                  "markBedForMaintenance": false
                                }
                                """.formatted(LocalDate.now())))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(5)
    @DisplayName("EX-05: Short-notice checkout applies 50% penalty; waiving sets penalty to 0")
    void ex05_previewShortNoticeAndWaiver() throws Exception {
        String checkOutDate = LocalDate.now().plusDays(5).toString();

        mockMvc.perform(get("/api/v1/exits/{allocationId}/preview", allocation1Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .param("actualCheckOutDate", checkOutDate)
                        .param("damageDeductions", "0")
                        .param("waiveShortNoticePenalty", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shortNoticePenalty").value(5000))
                .andExpect(jsonPath("$.data.unpaidInvoiceDues").value(10500))
                .andExpect(jsonPath("$.data.netRefundAmount").value(0))
                .andExpect(jsonPath("$.data.additionalAmountPayable").value(500));

        mockMvc.perform(get("/api/v1/exits/{allocationId}/preview", allocation1Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .param("actualCheckOutDate", checkOutDate)
                        .param("damageDeductions", "0")
                        .param("waiveShortNoticePenalty", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shortNoticePenalty").value(0))
                .andExpect(jsonPath("$.data.unpaidInvoiceDues").value(10500))
                .andExpect(jsonPath("$.data.netRefundAmount").value(4500))
                .andExpect(jsonPath("$.data.additionalAmountPayable").value(0));
    }

    @Test
    @Order(6)
    @DisplayName("EX-06: Final settlement auto-marks unpaid invoices PAID, frees bed, blocks duplicate, and marks refund paid")
    void ex06_completeSettlementAndMarkRefundPaid() throws Exception {
        String checkOutDate = LocalDate.now().plusDays(5).toString();

        MvcResult settleRes = mockMvc.perform(post("/api/v1/exits/{allocationId}/settle", allocation1Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "actualCheckOutDate": "%s",
                                  "damageDeductions": 500,
                                  "waiveShortNoticePenalty": true,
                                  "deductionNotes": "Minor wall touchup",
                                  "markBedForMaintenance": false
                                }
                                """.formatted(checkOutDate)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.netRefundAmount").value(4000))
                .andExpect(jsonPath("$.data.refundStatus").value("PENDING_REFUND"))
                .andReturn();

        settlement1Id = ((Number) JsonPath.read(
                settleRes.getResponse().getContentAsString(), "$.data.id")).longValue();

        var invoice = rentInvoiceRepository.findById(invoice1Id).orElseThrow();
        assertEquals(InvoiceStatus.PAID, invoice.getStatus());

        var bed = bedRepository.findById(bed1Id).orElseThrow();
        assertEquals(BedStatus.AVAILABLE, bed.getStatus());

        // Duplicate settlement must be rejected with 400
        mockMvc.perform(post("/api/v1/exits/{allocationId}/settle", allocation1Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "actualCheckOutDate": "%s",
                                  "damageDeductions": 0,
                                  "waiveShortNoticePenalty": true,
                                  "markBedForMaintenance": false
                                }
                                """.formatted(checkOutDate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("already completed")));

        // Mark refund paid
        mockMvc.perform(patch("/api/v1/exits/{settlementId}/mark-refunded", settlement1Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transactionReference": "UTR-REFUND-9988"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refundStatus").value("REFUNDED"))
                .andExpect(jsonPath("$.data.refundTransactionReference").value("UTR-REFUND-9988"));

        // Tenant can view their own settlement
        mockMvc.perform(get("/api/v1/exits/my-settlement")
                        .header("Authorization", "Bearer " + tenant1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refundStatus").value("REFUNDED"));
    }

    @Test
    @Order(7)
    @DisplayName("EX-07: Deductions exceeding deposit yield additionalAmountPayable and MAINTENANCE bed status")
    void ex07_deductionsExceedingDepositAndMaintenanceBed() throws Exception {
        String checkOutDate = LocalDate.now().toString();
        mockMvc.perform(post("/api/v1/exits/{allocationId}/settle", allocation2Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "actualCheckOutDate": "%s",
                                  "damageDeductions": 2000,
                                  "waiveShortNoticePenalty": false,
                                  "deductionNotes": "Door lock damage",
                                  "markBedForMaintenance": true
                                }
                                """.formatted(checkOutDate)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.netRefundAmount").value(0))
                .andExpect(jsonPath("$.data.additionalAmountPayable").value(2500))
                .andExpect(jsonPath("$.data.refundStatus").value("NO_REFUND_DUE"));

        var bed2 = bedRepository.findById(bed2Id).orElseThrow();
        assertEquals(BedStatus.MAINTENANCE, bed2.getStatus());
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
