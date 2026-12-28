package com.pgmanagement.smartpg.service;

import com.pgmanagement.smartpg.dto.operations.*;
import com.pgmanagement.smartpg.entity.ComplaintStatus;

import java.util.List;

public interface OperationsService {
    ComplaintResponse createComplaint(String tenantEmail, CreateComplaintRequest request);
    List<ComplaintResponse> getComplaints(ComplaintStatus status);
    List<ComplaintResponse> getMyComplaints(String tenantEmail);
    ComplaintResponse updateComplaintStatus(Long complaintId, UpdateComplaintStatusRequest request);
    NoticeResponse createNotice(String userEmail, CreateNoticeRequest request);
    List<NoticeResponse> getActiveNotices(String userEmail);
    void archiveNotice(Long noticeId);
}
