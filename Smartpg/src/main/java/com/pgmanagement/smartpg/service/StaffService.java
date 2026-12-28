package com.pgmanagement.smartpg.service;

import com.pgmanagement.smartpg.dto.staff.CreateWardenRequest;
import com.pgmanagement.smartpg.dto.staff.WardenResponse;

import java.util.List;

public interface StaffService {
    WardenResponse createWarden(CreateWardenRequest request);
    List<WardenResponse> getAllWardens();
    WardenResponse toggleWardenStatus(Long wardenId);
}
