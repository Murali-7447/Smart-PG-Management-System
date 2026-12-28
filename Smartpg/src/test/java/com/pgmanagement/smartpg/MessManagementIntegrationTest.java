package com.pgmanagement.smartpg;

import com.jayway.jsonpath.JsonPath;
import com.pgmanagement.smartpg.entity.MealOptOut;
import com.pgmanagement.smartpg.entity.Role;
import com.pgmanagement.smartpg.entity.User;
import com.pgmanagement.smartpg.entity.enums.MealType;
import com.pgmanagement.smartpg.exception.BadRequestException;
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

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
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
class MessManagementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Clock smartPgClock;

    @Autowired
    private MessMenuRepository messMenuRepository;

    @Autowired
    private MealOptOutRepository mealOptOutRepository;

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
    private final String adminEmail = "mess_admin_" + runId + "@smartpg.com";
    private final String tenantEmail = "mess_t1_" + runId + "@smartpg.com";
    private final String unassignedTenantEmail = "mess_unassigned_" + runId + "@smartpg.com";

    private String adminToken;
    private String tenantToken;
    private String unassignedTenantToken;

    private Long propertyId;
    private Long tenantId;
    private Long allocationId;

    @BeforeAll
    void setupFixtures() throws Exception {
        adminToken = registerUser("Mess Admin", adminEmail, "9876503333", "ROLE_ADMIN");

        String propRes = mockMvc.perform(post("/api/v1/properties")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "SmartPG Mess Test %s",
                                  "address": "Indiranagar",
                                  "city": "Bengaluru",
                                  "genderType": "CO_LIVING",
                                  "amenities": "WiFi,Mess"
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
                                  "sharingType": "DOUBLE",
                                  "monthlyRentPerBed": 11000,
                                  "securityDeposit": 15000,
                                  "acAvailable": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long bedAId = ((Number) JsonPath.read(roomRes, "$.data.beds[0].id")).longValue();

        tenantId = onboardTenant("Mess Resident One", tenantEmail, "9876543211", "PAN-MESS-1-" + runId);
        onboardTenant("Unassigned Resident", unassignedTenantEmail, "9876543212", "PAN-MESS-2-" + runId);

        tenantToken = login(tenantEmail, "password123");
        unassignedTenantToken = login(unassignedTenantEmail, "password123");

        allocationId = allocateBed(tenantId, bedAId);
    }

    @AfterAll
    void cleanup() {
        if (tenantId != null) {
            mealOptOutRepository.deleteAll(
                    mealOptOutRepository.findByTenantIdAndMealDateBetweenOrderByMealDateAscMealTypeAsc(
                            tenantId,
                            LocalDate.now(smartPgClock).minusYears(1),
                            LocalDate.now(smartPgClock).plusYears(1)
                    )
            );
        }
        if (propertyId != null) {
            messMenuRepository.deleteAll(messMenuRepository.findByPropertyIdOrderByDayOfWeekAscMealTypeAsc(propertyId));
        }
        if (allocationId != null) {
            bedAllocationRepository.findById(allocationId).ifPresent(bedAllocationRepository::delete);
        }
        tenantProfileRepository.findByUserEmail(tenantEmail).ifPresent(tenantProfileRepository::delete);
        tenantProfileRepository.findByUserEmail(unassignedTenantEmail).ifPresent(tenantProfileRepository::delete);
        if (propertyId != null) {
            propertyRepository.findById(propertyId).ifPresent(propertyRepository::delete);
        }
        List.of(adminEmail, tenantEmail, unassignedTenantEmail).forEach(email ->
                userRepository.findByEmail(email).ifPresent(userRepository::delete)
        );
    }

    @Test
    @Order(1)
    @DisplayName("MESS-01: Admin upserts menu idempotently without creating duplicates")
    void mess01_adminUpsertsMenuIdempotently() throws Exception {
        mockMvc.perform(put("/api/v1/mess/menu")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "propertyId": %d,
                                  "dayOfWeek": "MONDAY",
                                  "mealType": "BREAKFAST",
                                  "items": "Poha & Chai",
                                  "dietaryTag": "VEG"
                                }
                                """.formatted(propertyId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").value("Poha & Chai"));

        mockMvc.perform(put("/api/v1/mess/menu")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "propertyId": %d,
                                  "dayOfWeek": "MONDAY",
                                  "mealType": "BREAKFAST",
                                  "items": "Custom Masala Dosa & Filter Coffee",
                                  "dietaryTag": "SPECIAL",
                                  "servingWindow": "08:00 - 10:00"
                                }
                                """.formatted(propertyId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").value("Custom Masala Dosa & Filter Coffee"))
                .andExpect(jsonPath("$.data.dietaryTag").value("SPECIAL"))
                .andExpect(jsonPath("$.data.servingWindow").value("08:00 - 10:00"));

        assertEquals(1, messMenuRepository.findByPropertyIdOrderByDayOfWeekAscMealTypeAsc(propertyId).size());
    }

    @Test
    @Order(2)
    @DisplayName("MESS-02: Seed default populates 21 slots idempotently without overwriting customized slots")
    void mess02_seedDefaultWeeklyMenuIdempotent() throws Exception {
        mockMvc.perform(post("/api/v1/mess/menu/seed-default/{propertyId}", propertyId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(21)))
                .andExpect(jsonPath("$.data[?(@.dayOfWeek == 'MONDAY' && @.mealType == 'BREAKFAST')].items",
                        hasItem("Custom Masala Dosa & Filter Coffee")));

        mockMvc.perform(post("/api/v1/mess/menu/seed-default/{propertyId}", propertyId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(21)));
    }

    @Test
    @Order(3)
    @DisplayName("MESS-03: ROLE_TENANT is blocked from staff menu & headcount endpoints with 403")
    void mess03_tenantBlockedFromStaffEndpoints() throws Exception {
        mockMvc.perform(put("/api/v1/mess/menu")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "propertyId": %d,
                                  "dayOfWeek": "TUESDAY",
                                  "mealType": "LUNCH",
                                  "items": "Unauthorized",
                                  "dietaryTag": "VEG"
                                }
                                """.formatted(propertyId)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/mess/menu/seed-default/{propertyId}", propertyId)
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/mess/headcount")
                        .header("Authorization", "Bearer " + tenantToken)
                        .param("propertyId", String.valueOf(propertyId)))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(4)
    @DisplayName("MESS-04: Tenant opt-out toggles ON/OFF update Admin live kitchen headcount")
    void mess04_tenantOptOutUpdatesHeadcount() throws Exception {
        LocalDate futureDate = LocalDate.now(smartPgClock).plusDays(2);

        mockMvc.perform(post("/api/v1/mess/opt-out")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "mealDate": "%s",
                                  "mealType": "LUNCH",
                                  "skipped": true,
                                  "reason": "Team lunch"
                                }
                                """.formatted(futureDate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skipped").value(true));

        mockMvc.perform(get("/api/v1/mess/headcount")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("propertyId", String.valueOf(propertyId))
                        .param("date", futureDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalActiveResidents").value(1))
                .andExpect(jsonPath("$.data.meals[?(@.mealType == 'LUNCH')].platesToCook", hasItem(0)))
                .andExpect(jsonPath("$.data.meals[?(@.mealType == 'LUNCH')].optedOutCount", hasItem(1)))
                .andExpect(jsonPath("$.data.meals[?(@.mealType == 'LUNCH')].skippedTenants[0]", hasItem("Mess Resident One")));

        mockMvc.perform(post("/api/v1/mess/opt-out")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "mealDate": "%s",
                                  "mealType": "LUNCH",
                                  "skipped": false
                                }
                                """.formatted(futureDate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skipped").value(false));

        mockMvc.perform(get("/api/v1/mess/headcount")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("propertyId", String.valueOf(propertyId))
                        .param("date", futureDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meals[?(@.mealType == 'LUNCH')].platesToCook", hasItem(1)))
                .andExpect(jsonPath("$.data.meals[?(@.mealType == 'LUNCH')].optedOutCount", hasItem(0)));
    }

    @Test
    @Order(5)
    @DisplayName("MESS-05: Cutoff guard rejects past date and post-cutoff meal modifications")
    void mess05_cutoffGuardRejectsPastAndPostCutoff() throws Exception {
        LocalDate pastDate = LocalDate.now(smartPgClock).minusDays(1);

        mockMvc.perform(post("/api/v1/mess/opt-out")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "mealDate": "%s",
                                  "mealType": "DINNER",
                                  "skipped": true
                                }
                                """.formatted(pastDate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        LocalDate sampleDate = LocalDate.of(2027, 1, 10);
        MealOptOut optOut = MealOptOut.builder()
                .mealDate(sampleDate)
                .mealType(MealType.BREAKFAST)
                .build();
        LocalDateTime afterBreakfastCutoff = LocalDateTime.of(2027, 1, 9, 21, 5);
        assertThrows(BadRequestException.class,
                () -> optOut.updateOptOutStatus(true, "Late", afterBreakfastCutoff));
    }

    @Test
    @Order(6)
    @DisplayName("MESS-06: Unassigned tenant is blocked from meal opt-out with 400")
    void mess06_unassignedTenantBlocked() throws Exception {
        LocalDate futureDate = LocalDate.now(smartPgClock).plusDays(2);

        mockMvc.perform(post("/api/v1/mess/opt-out")
                        .header("Authorization", "Bearer " + unassignedTenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "mealDate": "%s",
                                  "mealType": "DINNER",
                                  "skipped": true
                                }
                                """.formatted(futureDate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("No active bed allocation")));
    }

    @Test
    @Order(7)
    @DisplayName("MESS-07: Date-range opt-out across 5 consecutive days qualifies for mess rebate")
    void mess07_dateRangeOptOutAndRebateSummary() throws Exception {
        LocalDate rangeStart = LocalDate.now(smartPgClock).plusDays(6);
        LocalDate rangeEnd = rangeStart.plusDays(4);
        YearMonth targetMonth = YearMonth.from(rangeStart);

        mockMvc.perform(post("/api/v1/mess/opt-out/range")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "reason": "Hometown visit"
                                }
                                """.formatted(rangeStart, rangeEnd)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skippedCount").value(15))
                .andExpect(jsonPath("$.data.lockedPastCutoffCount").value(0))
                .andExpect(jsonPath("$.data.skippedDates", hasSize(5)));

        mockMvc.perform(get("/api/v1/mess/my-rebate-summary")
                        .header("Authorization", "Bearer " + tenantToken)
                        .param("month", targetMonth.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullSkippedDaysCount").value(greaterThanOrEqualTo(5)))
                .andExpect(jsonPath("$.data.longestConsecutiveStreak").value(greaterThanOrEqualTo(5)))
                .andExpect(jsonPath("$.data.eligible").value(true))
                .andExpect(jsonPath("$.data.estimatedRebateAmount").value(greaterThanOrEqualTo(600.0)));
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
                                  "occupationOrCollege": "Student",
                                  "joiningDate": "2026-12-01"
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
                                  "checkInDate": "2026-12-01"
                                }
                                """.formatted(tenantId, bedId)))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.data.activeAllocationId")).longValue();
    }
}
