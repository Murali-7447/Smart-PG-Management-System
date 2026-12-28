package com.pgmanagement.smartpg.controller;

import com.pgmanagement.smartpg.dto.ApiResponse;
import com.pgmanagement.smartpg.dto.property.*;
import com.pgmanagement.smartpg.entity.BedStatus;
import com.pgmanagement.smartpg.service.PropertyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class PropertyController {

    private final PropertyService propertyService;

    @PostMapping("/properties")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PropertyResponse>> createProperty(@Valid @RequestBody PropertyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Property created successfully", propertyService.createProperty(request)));
    }

    @GetMapping("/properties")
    public ResponseEntity<ApiResponse<List<PropertyResponse>>> getAllProperties() {
        return ResponseEntity.ok(ApiResponse.ok("Properties fetched", propertyService.getAllProperties()));
    }

    @PostMapping("/properties/{propertyId}/rooms")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<RoomResponse>> addRoom(
            @PathVariable Long propertyId,
            @Valid @RequestBody RoomRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Room and beds generated successfully",
                        propertyService.addRoomWithAutoBeds(propertyId, request)));
    }

    @GetMapping("/properties/{propertyId}/rooms")
    public ResponseEntity<ApiResponse<List<RoomResponse>>> getRooms(@PathVariable Long propertyId) {
        return ResponseEntity.ok(ApiResponse.ok("Rooms fetched", propertyService.getRoomsByProperty(propertyId)));
    }

    @PatchMapping("/beds/{bedId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<BedResponse>> updateBedStatus(
            @PathVariable Long bedId,
            @RequestParam BedStatus status
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Bed status updated", propertyService.updateBedStatus(bedId, status)));
    }
}
