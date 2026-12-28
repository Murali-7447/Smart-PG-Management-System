package com.pgmanagement.smartpg.service.impl;

import com.pgmanagement.smartpg.dto.tenant.BedAllocationRequest;
import com.pgmanagement.smartpg.dto.tenant.TenantOnboardRequest;
import com.pgmanagement.smartpg.dto.tenant.TenantResponse;
import com.pgmanagement.smartpg.entity.*;
import com.pgmanagement.smartpg.exception.BadRequestException;
import com.pgmanagement.smartpg.exception.ResourceNotFoundException;
import com.pgmanagement.smartpg.repository.*;
import com.pgmanagement.smartpg.service.TenantService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class TenantServiceImpl implements TenantService {

    private final UserRepository userRepository;
    private final TenantProfileRepository tenantProfileRepository;
    private final BedRepository bedRepository;
    private final BedAllocationRepository bedAllocationRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public TenantResponse onboardTenant(TenantOnboardRequest request) {
        String normalizedEmail = request.getEmail().toLowerCase().trim();
        String normalizedIdNumber = request.getIdProofNumber().toUpperCase().trim();
        validateNewTenantCredentials(normalizedEmail, normalizedIdNumber);

        User savedUser = userRepository.save(buildTenantUser(request, normalizedEmail));
        TenantProfile savedProfile = tenantProfileRepository.save(buildTenantProfile(request, savedUser, normalizedIdNumber));
        return toTenantResponse(savedProfile);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TenantResponse> getAllTenants() {
        return tenantProfileRepository.findAll().stream()
                .map(this::toTenantResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TenantResponse getMyProfile(String email) {
        TenantProfile profile = tenantProfileRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant profile not found for user: " + email));
        return toTenantResponse(profile);
    }

    @Override
    @Transactional
    public TenantResponse updateKycStatus(Long tenantId, KycStatus kycStatus) {
        TenantProfile profile = findTenantOrThrow(tenantId);
        profile.setKycStatus(kycStatus);
        return toTenantResponse(tenantProfileRepository.save(profile));
    }

    @Override
    @Transactional
    public TenantResponse allocateBed(BedAllocationRequest request) {
        TenantProfile tenant = findTenantOrThrow(request.getTenantId());
        ensureNoActiveAllocation(tenant.getId());

        Bed bed = findBedOrThrow(request.getBedId());
        bed.occupy();

        BedAllocation allocation = buildAllocation(tenant, bed, request);
        bedRepository.save(bed);
        bedAllocationRepository.save(allocation);
        return toTenantResponse(tenant);
    }

    @Override
    @Transactional
    public TenantResponse vacateBed(Long allocationId, LocalDate checkOutDate) {
        BedAllocation allocation = findAllocationOrThrow(allocationId);
        allocation.closeAllocation(checkOutDate);

        Bed bed = allocation.getBed();
        bed.vacate();

        bedRepository.save(bed);
        bedAllocationRepository.save(allocation);
        return toTenantResponse(allocation.getTenant());
    }

    private void validateNewTenantCredentials(String normalizedEmail, String normalizedIdNumber) {
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new BadRequestException("A user with this email already exists");
        }
        if (tenantProfileRepository.existsByIdProofNumber(normalizedIdNumber)) {
            throw new BadRequestException("ID proof number is already registered");
        }
    }

    private TenantProfile findTenantOrThrow(Long tenantId) {
        return tenantProfileRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found with id: " + tenantId));
    }

    private Bed findBedOrThrow(Long bedId) {
        return bedRepository.findById(bedId)
                .orElseThrow(() -> new ResourceNotFoundException("Bed not found with id: " + bedId));
    }

    private BedAllocation findAllocationOrThrow(Long allocationId) {
        return bedAllocationRepository.findById(allocationId)
                .orElseThrow(() -> new ResourceNotFoundException("Allocation not found with id: " + allocationId));
    }

    private void ensureNoActiveAllocation(Long tenantId) {
        if (bedAllocationRepository.existsByTenantIdAndStatusIn(
                tenantId, List.of(AllocationStatus.ACTIVE, AllocationStatus.NOTICE_PERIOD))) {
            throw new BadRequestException("Tenant already has an active bed allocation. Vacate current bed first.");
        }
    }

    private User buildTenantUser(TenantOnboardRequest request, String normalizedEmail) {
        return User.builder()
                .fullName(request.getFullName().trim())
                .email(normalizedEmail)
                .phone(request.getPhone().trim())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.ROLE_TENANT)
                .active(true)
                .build();
    }

    private TenantProfile buildTenantProfile(TenantOnboardRequest request, User user, String normalizedIdNumber) {
        return TenantProfile.builder()
                .user(user)
                .idProofType(request.getIdProofType().toUpperCase().trim())
                .idProofNumber(normalizedIdNumber)
                .kycStatus(KycStatus.PENDING)
                .emergencyContactName(request.getEmergencyContactName().trim())
                .emergencyContactPhone(request.getEmergencyContactPhone().trim())
                .occupationOrCollege(request.getOccupationOrCollege())
                .joiningDate(request.getJoiningDate())
                .build();
    }

    private BedAllocation buildAllocation(TenantProfile tenant, Bed bed, BedAllocationRequest request) {
        Room room = bed.getRoom();
        BigDecimal rent = request.getCustomMonthlyRent() != null
                ? request.getCustomMonthlyRent()
                : room.getMonthlyRentPerBed();
        BigDecimal deposit = request.getSecurityDepositPaid() != null
                ? request.getSecurityDepositPaid()
                : room.getSecurityDeposit();

        return BedAllocation.builder()
                .tenant(tenant)
                .bed(bed)
                .checkInDate(request.getCheckInDate())
                .agreedMonthlyRent(rent)
                .securityDepositPaid(deposit)
                .status(AllocationStatus.ACTIVE)
                .build();
    }

    private TenantResponse toTenantResponse(TenantProfile profile) {
        User user = profile.getUser();
        TenantResponse.TenantResponseBuilder builder = TenantResponse.builder()
                .tenantId(profile.getId())
                .userId(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .idProofType(profile.getIdProofType())
                .idProofNumber(profile.getIdProofNumber())
                .kycStatus(profile.getKycStatus())
                .emergencyContactName(profile.getEmergencyContactName())
                .emergencyContactPhone(profile.getEmergencyContactPhone())
                .occupationOrCollege(profile.getOccupationOrCollege())
                .joiningDate(profile.getJoiningDate());

        Optional<BedAllocation> activeAlloc = bedAllocationRepository
                .findFirstByTenantIdAndStatusIn(profile.getId(), List.of(AllocationStatus.ACTIVE, AllocationStatus.NOTICE_PERIOD));
        activeAlloc.ifPresent(alloc -> attachAllocationSummary(builder, alloc));
        return builder.build();
    }

    private void attachAllocationSummary(TenantResponse.TenantResponseBuilder builder, BedAllocation alloc) {
        Bed bed = alloc.getBed();
        Room room = bed.getRoom();
        Property prop = room.getProperty();
        builder.activeAllocationId(alloc.getId())
                .propertyId(prop.getId())
                .propertyName(prop.getName())
                .roomNumber(room.getRoomNumber())
                .bedCode(bed.getBedCode())
                .monthlyRent(alloc.getAgreedMonthlyRent())
                .allocationStatus(alloc.getStatus())
                .noticeDate(alloc.getNoticeDate())
                .expectedVacateDate(alloc.getExpectedVacateDate());
    }
}
