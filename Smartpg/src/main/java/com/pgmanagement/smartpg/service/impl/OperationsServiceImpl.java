package com.pgmanagement.smartpg.service.impl;

import com.pgmanagement.smartpg.dto.operations.*;
import com.pgmanagement.smartpg.entity.*;
import com.pgmanagement.smartpg.exception.BadRequestException;
import com.pgmanagement.smartpg.exception.ResourceNotFoundException;
import com.pgmanagement.smartpg.repository.*;
import com.pgmanagement.smartpg.service.OperationsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OperationsServiceImpl implements OperationsService {

    private final ComplaintRepository complaintRepository;
    private final NoticeRepository noticeRepository;
    private final TenantProfileRepository tenantProfileRepository;
    private final BedAllocationRepository bedAllocationRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public ComplaintResponse createComplaint(String tenantEmail, CreateComplaintRequest request) {
        TenantProfile tenant = findTenantByEmailOrThrow(tenantEmail);
        BedAllocation activeAllocation = findActiveAllocationOrThrow(tenant.getId());
        Complaint complaint = buildComplaint(tenant, activeAllocation, request);
        return toComplaintResponse(complaintRepository.save(complaint));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ComplaintResponse> getComplaints(ComplaintStatus status) {
        List<Complaint> complaints = status != null
                ? complaintRepository.findByStatusOrderByCreatedAtDesc(status)
                : complaintRepository.findAllByOrderByCreatedAtDesc();
        return complaints.stream().map(this::toComplaintResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ComplaintResponse> getMyComplaints(String tenantEmail) {
        return complaintRepository.findByTenantUserEmailOrderByCreatedAtDesc(tenantEmail).stream()
                .map(this::toComplaintResponse)
                .toList();
    }

    @Override
    @Transactional
    public ComplaintResponse updateComplaintStatus(Long complaintId, UpdateComplaintStatusRequest request) {
        Complaint complaint = findComplaintOrThrow(complaintId);
        complaint.updateStatus(request.getStatus(), request.getAdminRemarks());
        return toComplaintResponse(complaintRepository.save(complaint));
    }

    @Override
    @Transactional
    public NoticeResponse createNotice(String userEmail, CreateNoticeRequest request) {
        User postedBy = findUserByEmailOrThrow(userEmail);
        Property property = resolveOptionalProperty(request.getPropertyId());
        Notice notice = buildNotice(request, property, postedBy);
        return toNoticeResponse(noticeRepository.save(notice));
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoticeResponse> getActiveNotices(String userEmail) {
        User caller = findUserByEmailOrThrow(userEmail);
        List<Notice> activeNotices = noticeRepository.findByActiveTrueOrderByCreatedAtDesc();

        if (caller.getRole() != Role.ROLE_TENANT) {
            return activeNotices.stream().map(this::toNoticeResponse).toList();
        }

        Long tenantPropertyId = bedAllocationRepository
                .findFirstByTenantUserEmailIgnoreCaseAndStatusIn(
                        userEmail,
                        List.of(AllocationStatus.ACTIVE, AllocationStatus.NOTICE_PERIOD)
                )
                .map(allocation -> allocation.getBed().getRoom().getProperty().getId())
                .orElse(null);

        return activeNotices.stream()
                .filter(notice -> isNoticeVisibleToTenant(notice, tenantPropertyId))
                .map(this::toNoticeResponse)
                .toList();
    }

    private boolean isNoticeVisibleToTenant(Notice notice, Long tenantPropertyId) {
        if (notice.getProperty() == null) {
            return true;
        }
        return tenantPropertyId != null && notice.getProperty().getId().equals(tenantPropertyId);
    }

    @Override
    @Transactional
    public void archiveNotice(Long noticeId) {
        Notice notice = findNoticeOrThrow(noticeId);
        notice.archive();
        noticeRepository.save(notice);
    }

    private TenantProfile findTenantByEmailOrThrow(String email) {
        return tenantProfileRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant profile not found for user: " + email));
    }

    private BedAllocation findActiveAllocationOrThrow(Long tenantId) {
        return bedAllocationRepository.findByTenantIdAndStatus(tenantId, AllocationStatus.ACTIVE)
                .orElseThrow(() -> new BadRequestException("Active bed allocation is required to raise a complaint"));
    }

    private Complaint findComplaintOrThrow(Long complaintId) {
        return complaintRepository.findById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found with id: " + complaintId));
    }

    private User findUserByEmailOrThrow(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    private Property resolveOptionalProperty(Long propertyId) {
        if (propertyId == null) {
            return null;
        }
        return propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found with id: " + propertyId));
    }

    private Notice findNoticeOrThrow(Long noticeId) {
        return noticeRepository.findById(noticeId)
                .orElseThrow(() -> new ResourceNotFoundException("Notice not found with id: " + noticeId));
    }

    private Complaint buildComplaint(TenantProfile tenant, BedAllocation allocation, CreateComplaintRequest request) {
        Room room = allocation.getBed().getRoom();
        String ticketNumber = "CMP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ComplaintPriority priority = request.getPriority() != null
                ? request.getPriority()
                : ComplaintPriority.MEDIUM;

        return Complaint.builder()
                .ticketNumber(ticketNumber)
                .tenant(tenant)
                .property(room.getProperty())
                .roomNumber(room.getRoomNumber())
                .category(request.getCategory())
                .priority(priority)
                .title(request.getTitle().trim())
                .description(request.getDescription().trim())
                .status(ComplaintStatus.OPEN)
                .build();
    }

    private Notice buildNotice(CreateNoticeRequest request, Property property, User postedBy) {
        return Notice.builder()
                .title(request.getTitle().trim())
                .content(request.getContent().trim())
                .noticeType(request.getNoticeType().toUpperCase().trim())
                .property(property)
                .postedBy(postedBy)
                .active(true)
                .build();
    }

    private ComplaintResponse toComplaintResponse(Complaint c) {
        return ComplaintResponse.builder()
                .id(c.getId())
                .ticketNumber(c.getTicketNumber())
                .tenantId(c.getTenant().getId())
                .tenantName(c.getTenant().getUser().getFullName())
                .propertyId(c.getProperty().getId())
                .propertyName(c.getProperty().getName())
                .roomNumber(c.getRoomNumber())
                .category(c.getCategory())
                .priority(c.getPriority())
                .title(c.getTitle())
                .description(c.getDescription())
                .status(c.getStatus())
                .adminRemarks(c.getAdminRemarks())
                .resolvedAt(c.getResolvedAt())
                .createdAt(c.getCreatedAt())
                .build();
    }

    private NoticeResponse toNoticeResponse(Notice n) {
        Property prop = n.getProperty();
        return NoticeResponse.builder()
                .id(n.getId())
                .title(n.getTitle())
                .content(n.getContent())
                .noticeType(n.getNoticeType())
                .propertyId(prop != null ? prop.getId() : null)
                .propertyName(prop != null ? prop.getName() : "All Properties")
                .postedByName(n.getPostedBy().getFullName())
                .active(n.getActive())
                .createdAt(n.getCreatedAt())
                .build();
    }
}
