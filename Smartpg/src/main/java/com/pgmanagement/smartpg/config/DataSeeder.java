package com.pgmanagement.smartpg.config;

import com.pgmanagement.smartpg.entity.*;
import com.pgmanagement.smartpg.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Component
@Profile("!test")
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private static final String DEFAULT_PASSWORD = "Password@123";
    private static final BigDecimal DEFAULT_ELECTRICITY = new BigDecimal("500.00");

    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;
    private final RoomRepository roomRepository;
    private final BedRepository bedRepository;
    private final TenantProfileRepository tenantProfileRepository;
    private final BedAllocationRepository allocationRepository;
    private final RentInvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final ComplaintRepository complaintRepository;
    private final NoticeRepository noticeRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (propertyRepository.count() > 0) {
            log.info("SmartPG seed data already exists. Skipping DataSeeder.");
            return;
        }

        String encodedPassword = passwordEncoder.encode(DEFAULT_PASSWORD);
        User admin = seedStaffUsers(encodedPassword);

        Property btm = createProperty(
                "SmartPG BTM Grand",
                "2nd Stage, BTM Layout",
                "Bengaluru",
                "CO_LIVING",
                "WiFi,AC,Food,Laundry,PowerBackup,CCTV"
        );
        Property koramangala = createProperty(
                "SmartPG Koramangala Executive",
                "4th Block, Koramangala",
                "Bengaluru",
                "BOYS",
                "WiFi,Food,Gym,PowerBackup"
        );
        Property indiranagar = createProperty(
                "SmartPG Indiranagar Elite",
                "100 Feet Road, Indiranagar",
                "Bengaluru",
                "GIRLS",
                "WiFi,AC,Food,Laundry,BiometricSecurity"
        );

        Room btm101 = createRoomWithBeds(btm, "101", 1, SharingType.SINGLE, 15000, 25000, true);
        Room btm102 = createRoomWithBeds(btm, "102", 1, SharingType.DOUBLE, 9500, 15000, true);
        Room btm201 = createRoomWithBeds(btm, "201", 2, SharingType.TRIPLE, 7500, 12000, false);

        Room kora101 = createRoomWithBeds(koramangala, "101", 1, SharingType.DOUBLE, 8500, 14000, false);
        createRoomWithBeds(koramangala, "201", 2, SharingType.FOUR_SHARING, 6500, 10000, false);

        Room ind301 = createRoomWithBeds(indiranagar, "301", 3, SharingType.SINGLE, 16500, 30000, true);
        Room ind302 = createRoomWithBeds(indiranagar, "302", 3, SharingType.DOUBLE, 11000, 20000, true);

        updateBedStatus(btm201, "201-C", BedStatus.MAINTENANCE);
        updateBedStatus(ind302, "302-B", BedStatus.RESERVED);

        TenantProfile rahul = createTenant(
                "Rahul Verma", "rahul@smartpg.com", "9876543221", encodedPassword,
                "PASSPORT", "ID-TEST-0001", KycStatus.VERIFIED,
                "Rajesh Verma", "9876500001", "Software Engineer at Infosys",
                LocalDate.of(2026, 9, 1)
        );
        TenantProfile ananya = createTenant(
                "Ananya Iyer", "ananya@smartpg.com", "9876543222", encodedPassword,
                "PAN", "ID-TEST-0002", KycStatus.VERIFIED,
                "Lakshmi Iyer", "9876500002", "Product Analyst at Flipkart",
                LocalDate.of(2026, 9, 10)
        );
        TenantProfile vikram = createTenant(
                "Vikram Reddy", "vikram@smartpg.com", "9876543223", encodedPassword,
                "DRIVING_LICENSE", "ID-TEST-0003", KycStatus.VERIFIED,
                "Srinivas Reddy", "9876500003", "Data Engineer at Swiggy",
                LocalDate.of(2026, 10, 1)
        );
        TenantProfile priya = createTenant(
                "Priya Menon", "priya@smartpg.com", "9876543224", encodedPassword,
                "PASSPORT", "ID-TEST-0004", KycStatus.VERIFIED,
                "Madhav Menon", "9876500004", "UX Designer at Razorpay",
                LocalDate.of(2026, 10, 5)
        );
        TenantProfile karthik = createTenant(
                "Karthik Hegde", "karthik@smartpg.com", "9876543225", encodedPassword,
                "PAN", "ID-TEST-0005", KycStatus.VERIFIED,
                "Prakash Hegde", "9876500005", "QA Lead at Zoho",
                LocalDate.of(2026, 10, 15)
        );
        TenantProfile arjun = createTenant(
                "Arjun Nair", "arjun@smartpg.com", "9876543226", encodedPassword,
                "DRIVING_LICENSE", "ID-TEST-0006", KycStatus.PENDING,
                "Geetha Nair", "9876500006", "MBA Student at IIM-B",
                LocalDate.of(2026, 11, 1)
        );
        createTenant(
                "Meera Krishnan", "meera@smartpg.com", "9876543227", encodedPassword,
                "PASSPORT", "ID-TEST-0007", KycStatus.PENDING,
                "Venkat Krishnan", "9876500007", "Intern at SAP Labs",
                LocalDate.of(2026, 12, 1)
        );
        createTenant(
                "Rohan Deshmukh", "rohan@smartpg.com", "9876543228", encodedPassword,
                "PAN", "ID-TEST-0008", KycStatus.REJECTED,
                "Anil Deshmukh", "9876500008", "Freelance Developer",
                LocalDate.of(2026, 12, 2)
        );

        BedAllocation allocRahul = allocateBed(rahul, findBed(btm101, "101-A"), LocalDate.of(2026, 9, 1));
        BedAllocation allocAnanya = allocateBed(ananya, findBed(btm102, "102-A"), LocalDate.of(2026, 9, 10));
        BedAllocation allocVikram = allocateBed(vikram, findBed(btm102, "102-B"), LocalDate.of(2026, 10, 1));
        BedAllocation allocPriya = allocateBed(priya, findBed(ind301, "301-A"), LocalDate.of(2026, 10, 5));
        BedAllocation allocKarthik = allocateBed(karthik, findBed(kora101, "101-A"), LocalDate.of(2026, 10, 15));
        BedAllocation allocArjun = allocateBed(arjun, findBed(btm201, "201-A"), LocalDate.of(2026, 11, 1));

        List<BedAllocation> activeAllocations = List.of(
                allocRahul, allocAnanya, allocVikram, allocPriya, allocKarthik, allocArjun
        );
        seedInvoicesAndPayments(activeAllocations);

        seedComplaints(rahul, ananya, vikram, priya, arjun, btm, indiranagar);
        seedNotices(admin, btm, indiranagar);

        log.info("SmartPG DataSeeder completed: 11 users, 3 properties, 7 rooms, 8 tenants, 12 invoices, 5 complaints, 4 notices.");
    }

    private User seedStaffUsers(String encodedPassword) {
        User admin = findOrCreateUser(
                "Haripriya Admin", "admin@smartpg.com", "9876543210", encodedPassword, Role.ROLE_ADMIN
        );
        findOrCreateUser(
                "Ramesh Kumar", "warden.btm@smartpg.com", "9876543211", encodedPassword, Role.ROLE_WARDEN
        );
        findOrCreateUser(
                "Suresh Nair", "warden.indiranagar@smartpg.com", "9876543212", encodedPassword, Role.ROLE_WARDEN
        );
        return admin;
    }

    private User findOrCreateUser(
            String fullName,
            String email,
            String phone,
            String encodedPassword,
            Role role
    ) {
        return userRepository.findByEmail(email)
                .orElseGet(() -> userRepository.save(User.builder()
                        .fullName(fullName)
                        .email(email)
                        .phone(phone)
                        .password(encodedPassword)
                        .role(role)
                        .build()));
    }

    private Property createProperty(String name, String address, String city, String genderType, String amenities) {
        return propertyRepository.save(Property.builder()
                .name(name)
                .address(address)
                .city(city)
                .genderType(genderType)
                .amenities(amenities)
                .active(true)
                .build());
    }

    private Room createRoomWithBeds(
            Property property,
            String roomNumber,
            int floorNumber,
            SharingType sharingType,
            int monthlyRent,
            int securityDeposit,
            boolean acAvailable
    ) {
        Room room = Room.builder()
                .property(property)
                .roomNumber(roomNumber)
                .floorNumber(floorNumber)
                .sharingType(sharingType)
                .monthlyRentPerBed(BigDecimal.valueOf(monthlyRent))
                .securityDeposit(BigDecimal.valueOf(securityDeposit))
                .acAvailable(acAvailable)
                .build();

        for (int i = 0; i < sharingType.getCapacity(); i++) {
            char suffix = (char) ('A' + i);
            room.getBeds().add(Bed.builder()
                    .room(room)
                    .bedCode(roomNumber + "-" + suffix)
                    .status(BedStatus.AVAILABLE)
                    .build());
        }

        return roomRepository.save(room);
    }

    private Bed findBed(Room room, String bedCode) {
        return room.getBeds().stream()
                .filter(b -> b.getBedCode().equals(bedCode))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Bed not found: " + bedCode));
    }

    private void updateBedStatus(Room room, String bedCode, BedStatus status) {
        Bed bed = findBed(room, bedCode);
        bed.changeStatus(status);
        bedRepository.save(bed);
    }

    private TenantProfile createTenant(
            String fullName,
            String email,
            String phone,
            String encodedPassword,
            String idProofType,
            String idProofNumber,
            KycStatus kycStatus,
            String emergencyName,
            String emergencyPhone,
            String occupation,
            LocalDate joiningDate
    ) {
        User user = findOrCreateUser(
                fullName, email, phone, encodedPassword, Role.ROLE_TENANT
        );

        return tenantProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> tenantProfileRepository.save(TenantProfile.builder()
                        .user(user)
                        .idProofType(idProofType)
                        .idProofNumber(idProofNumber)
                        .kycStatus(kycStatus)
                        .emergencyContactName(emergencyName)
                        .emergencyContactPhone(emergencyPhone)
                        .occupationOrCollege(occupation)
                        .joiningDate(joiningDate)
                        .build()));
    }

    private BedAllocation allocateBed(TenantProfile tenant, Bed bed, LocalDate checkInDate) {
        bed.occupy();
        bedRepository.save(bed);

        return allocationRepository.save(BedAllocation.builder()
                .tenant(tenant)
                .bed(bed)
                .checkInDate(checkInDate)
                .agreedMonthlyRent(bed.getRoom().getMonthlyRentPerBed())
                .securityDepositPaid(bed.getRoom().getSecurityDeposit())
                .status(AllocationStatus.ACTIVE)
                .build());
    }

    private void seedInvoicesAndPayments(List<BedAllocation> allocations) {
        for (int i = 0; i < allocations.size(); i++) {
            BedAllocation allocation = allocations.get(i);
            RentInvoice novInvoice = createInvoice(
                    allocation,
                    "2026-11",
                    LocalDate.of(2026, 11, 5),
                    "INV-202611-00" + (i + 1)
            );
            PaymentMode novMode = (i % 2 == 0) ? PaymentMode.UPI : PaymentMode.BANK_TRANSFER;
            recordSeedPayment(
                    novInvoice,
                    novInvoice.getTotalAmount(),
                    novMode,
                    "TXN-NOV-100" + (i + 1),
                    "November 2026 rent settled",
                    "RCP-202611-00" + (i + 1)
            );

            RentInvoice decInvoice = createInvoice(
                    allocation,
                    "2026-12",
                    LocalDate.of(2026, 12, 5),
                    "INV-202612-00" + (i + 1)
            );

            if (i < 2) {
                recordSeedPayment(
                        decInvoice,
                        decInvoice.getTotalAmount(),
                        PaymentMode.UPI,
                        "UPI-DEC-200" + (i + 1),
                        "December 2026 full rent",
                        "RCP-202612-00" + (i + 1)
                );
            } else if (i < 4) {
                recordSeedPayment(
                        decInvoice,
                        new BigDecimal("4000.00"),
                        PaymentMode.UPI,
                        "UPI-DEC-PART-" + (i + 1),
                        "Partial December rent payment",
                        "RCP-202612-00" + (i + 1)
                );
            }
        }
    }

    private RentInvoice createInvoice(
            BedAllocation allocation,
            String billingMonth,
            LocalDate dueDate,
            String invoiceNumber
    ) {
        BigDecimal baseRent = allocation.getAgreedMonthlyRent();
        BigDecimal total = baseRent.add(DEFAULT_ELECTRICITY);

        return invoiceRepository.save(RentInvoice.builder()
                .invoiceNumber(invoiceNumber)
                .allocation(allocation)
                .billingMonth(billingMonth)
                .baseRent(baseRent)
                .electricityCharges(DEFAULT_ELECTRICITY)
                .lateFee(BigDecimal.ZERO)
                .totalAmount(total)
                .amountPaid(BigDecimal.ZERO)
                .dueDate(dueDate)
                .status(InvoiceStatus.PENDING)
                .build());
    }

    private void recordSeedPayment(
            RentInvoice invoice,
            BigDecimal amount,
            PaymentMode mode,
            String reference,
            String remarks,
            String receiptNumber
    ) {
        invoice.recordPaymentAmount(amount);
        invoiceRepository.save(invoice);

        paymentRepository.save(Payment.builder()
                .receiptNumber(receiptNumber)
                .invoice(invoice)
                .amount(amount)
                .paymentMode(mode)
                .transactionReference(reference)
                .remarks(remarks)
                .build());
    }

    private void seedComplaints(
            TenantProfile rahul,
            TenantProfile ananya,
            TenantProfile vikram,
            TenantProfile priya,
            TenantProfile arjun,
            Property btm,
            Property indiranagar
    ) {
        complaintRepository.saveAll(List.of(
                Complaint.builder()
                        .ticketNumber("TKT-2026-001")
                        .tenant(ananya)
                        .property(btm)
                        .roomNumber("102")
                        .category(ComplaintCategory.WIFI_INTERNET)
                        .priority(ComplaintPriority.HIGH)
                        .title("Frequent WiFi drops in Room 102")
                        .description("The 5GHz router disconnects every 20 minutes during work calls.")
                        .status(ComplaintStatus.OPEN)
                        .build(),
                Complaint.builder()
                        .ticketNumber("TKT-2026-002")
                        .tenant(vikram)
                        .property(btm)
                        .roomNumber("102")
                        .category(ComplaintCategory.PLUMBING)
                        .priority(ComplaintPriority.URGENT)
                        .title("Bathroom tap leaking continuously")
                        .description("Washbasin tap in Room 102 is dripping non-stop since morning.")
                        .status(ComplaintStatus.IN_PROGRESS)
                        .adminRemarks("Plumber assigned for evening visit")
                        .build(),
                Complaint.builder()
                        .ticketNumber("TKT-2026-003")
                        .tenant(priya)
                        .property(indiranagar)
                        .roomNumber("301")
                        .category(ComplaintCategory.ELECTRICAL)
                        .priority(ComplaintPriority.MEDIUM)
                        .title("Tube light flickering near study table")
                        .description("LED tube light flickers when switched on.")
                        .status(ComplaintStatus.RESOLVED)
                        .adminRemarks("Replaced LED tube light and starter")
                        .resolvedAt(LocalDateTime.now().minusDays(1))
                        .build(),
                Complaint.builder()
                        .ticketNumber("TKT-2026-004")
                        .tenant(arjun)
                        .property(btm)
                        .roomNumber("201")
                        .category(ComplaintCategory.HOUSEKEEPING)
                        .priority(ComplaintPriority.LOW)
                        .title("Corridor mopping missed on Floor 2")
                        .description("Floor 2 common corridor was not cleaned this morning.")
                        .status(ComplaintStatus.OPEN)
                        .build(),
                Complaint.builder()
                        .ticketNumber("TKT-2026-005")
                        .tenant(rahul)
                        .property(btm)
                        .roomNumber("101")
                        .category(ComplaintCategory.FOOD_MESS)
                        .priority(ComplaintPriority.MEDIUM)
                        .title("Dinner timing delayed on Sunday")
                        .description("Sunday dinner service started 45 minutes past schedule.")
                        .status(ComplaintStatus.CLOSED)
                        .adminRemarks("Discussed with kitchen vendor to ensure 8 PM service")
                        .resolvedAt(LocalDateTime.now().minusDays(3))
                        .build()
        ));
    }

    private void seedNotices(User admin, Property btm, Property indiranagar) {
        noticeRepository.saveAll(List.of(
                Notice.builder()
                        .title("Rent Due Reminder — December 2026")
                        .content("Kindly clear your December 2026 rent invoices on or before the due date to avoid late fee charges.")
                        .noticeType("GENERAL")
                        .property(null)
                        .postedBy(admin)
                        .active(true)
                        .build(),
                Notice.builder()
                        .title("Quiet Hours After 10:30 PM & Gate Policy")
                        .content("Residents are requested to maintain quiet hours after 10:30 PM and carry their biometric/keycard for late entry.")
                        .noticeType("RULES")
                        .property(null)
                        .postedBy(admin)
                        .active(true)
                        .build(),
                Notice.builder()
                        .title("Overhead Water Tank Cleaning — Sunday 10 AM to 1 PM")
                        .content("Water supply in BTM Grand will be paused briefly on Sunday between 10:00 AM and 1:00 PM for scheduled tank sanitization.")
                        .noticeType("MAINTENANCE")
                        .property(btm)
                        .postedBy(admin)
                        .active(true)
                        .build(),
                Notice.builder()
                        .title("Updated Weekend Special Menu")
                        .content("Indiranagar Elite dining hall will serve Paneer Butter Masala & Pulao on Saturday night and Masala Dosa on Sunday morning.")
                        .noticeType("FOOD_MENU")
                        .property(indiranagar)
                        .postedBy(admin)
                        .active(true)
                        .build()
        ));
    }
}
