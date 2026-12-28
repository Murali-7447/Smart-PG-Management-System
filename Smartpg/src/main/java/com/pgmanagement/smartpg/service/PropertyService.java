package com.pgmanagement.smartpg.service;

import com.pgmanagement.smartpg.dto.property.BedResponse;
import com.pgmanagement.smartpg.dto.property.PropertyRequest;
import com.pgmanagement.smartpg.dto.property.PropertyResponse;
import com.pgmanagement.smartpg.dto.property.RoomRequest;
import com.pgmanagement.smartpg.dto.property.RoomResponse;
import com.pgmanagement.smartpg.entity.BedStatus;

import java.util.List;

public interface PropertyService {
    PropertyResponse createProperty(PropertyRequest request);
    List<PropertyResponse> getAllProperties();
    RoomResponse addRoomWithAutoBeds(Long propertyId, RoomRequest request);
    List<RoomResponse> getRoomsByProperty(Long propertyId);
    BedResponse updateBedStatus(Long bedId, BedStatus status);
}
