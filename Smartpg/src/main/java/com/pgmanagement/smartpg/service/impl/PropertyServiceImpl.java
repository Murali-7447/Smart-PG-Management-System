package com.pgmanagement.smartpg.service.impl;

import com.pgmanagement.smartpg.dto.property.*;
import com.pgmanagement.smartpg.entity.*;
import com.pgmanagement.smartpg.exception.BadRequestException;
import com.pgmanagement.smartpg.exception.ResourceNotFoundException;
import com.pgmanagement.smartpg.repository.BedRepository;
import com.pgmanagement.smartpg.repository.PropertyRepository;
import com.pgmanagement.smartpg.repository.RoomRepository;
import com.pgmanagement.smartpg.service.PropertyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PropertyServiceImpl implements PropertyService {

    private final PropertyRepository propertyRepository;
    private final RoomRepository roomRepository;
    private final BedRepository bedRepository;

    @Override
    @Transactional
    public PropertyResponse createProperty(PropertyRequest request) {
        Property property = buildProperty(request);
        return toPropertyResponse(propertyRepository.save(property));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PropertyResponse> getAllProperties() {
        return propertyRepository.findByActiveTrue().stream()
                .map(this::toPropertyResponse)
                .toList();
    }

    @Override
    @Transactional
    public RoomResponse addRoomWithAutoBeds(Long propertyId, RoomRequest request) {
        Property property = findPropertyOrThrow(propertyId);
        String roomNumber = request.getRoomNumber().trim();
        ensureRoomDoesNotExist(propertyId, roomNumber);

        Room room = buildRoom(property, roomNumber, request);
        room.setBeds(generateBedsForRoom(room, roomNumber, request.getSharingType().getCapacity()));
        return toRoomResponse(roomRepository.save(room));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoomResponse> getRoomsByProperty(Long propertyId) {
        ensurePropertyExists(propertyId);
        return roomRepository.findByPropertyIdOrderByFloorNumberAscRoomNumberAsc(propertyId).stream()
                .map(this::toRoomResponse)
                .toList();
    }

    @Override
    @Transactional
    public BedResponse updateBedStatus(Long bedId, BedStatus status) {
        Bed bed = findBedOrThrow(bedId);
        bed.changeStatus(status);
        return toBedResponse(bedRepository.save(bed));
    }

    private Property findPropertyOrThrow(Long propertyId) {
        return propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found with id: " + propertyId));
    }

    private void ensurePropertyExists(Long propertyId) {
        if (!propertyRepository.existsById(propertyId)) {
            throw new ResourceNotFoundException("Property not found with id: " + propertyId);
        }
    }

    private void ensureRoomDoesNotExist(Long propertyId, String roomNumber) {
        if (roomRepository.existsByPropertyIdAndRoomNumber(propertyId, roomNumber)) {
            throw new BadRequestException("Room " + roomNumber + " already exists in this property");
        }
    }

    private Bed findBedOrThrow(Long bedId) {
        return bedRepository.findById(bedId)
                .orElseThrow(() -> new ResourceNotFoundException("Bed not found with id: " + bedId));
    }

    private Property buildProperty(PropertyRequest request) {
        return Property.builder()
                .name(request.getName().trim())
                .address(request.getAddress().trim())
                .city(request.getCity().trim())
                .genderType(request.getGenderType().toUpperCase().trim())
                .amenities(request.getAmenities())
                .active(true)
                .build();
    }

    private Room buildRoom(Property property, String roomNumber, RoomRequest request) {
        return Room.builder()
                .property(property)
                .roomNumber(roomNumber)
                .floorNumber(request.getFloorNumber())
                .sharingType(request.getSharingType())
                .monthlyRentPerBed(request.getMonthlyRentPerBed())
                .securityDeposit(request.getSecurityDeposit())
                .acAvailable(Boolean.TRUE.equals(request.getAcAvailable()))
                .build();
    }

    private List<Bed> generateBedsForRoom(Room room, String roomNumber, int capacity) {
        List<Bed> beds = new ArrayList<>(capacity);
        for (int i = 0; i < capacity; i++) {
            char suffix = (char) ('A' + i);
            beds.add(Bed.builder()
                    .room(room)
                    .bedCode(roomNumber + "-" + suffix)
                    .status(BedStatus.AVAILABLE)
                    .build());
        }
        return beds;
    }

    private PropertyResponse toPropertyResponse(Property property) {
        int totalBeds = property.getRooms().stream().mapToInt(r -> r.getBeds().size()).sum();
        long availableBeds = property.getRooms().stream()
                .flatMap(r -> r.getBeds().stream())
                .filter(b -> b.getStatus() == BedStatus.AVAILABLE)
                .count();
        return PropertyResponse.builder()
                .id(property.getId())
                .name(property.getName())
                .address(property.getAddress())
                .city(property.getCity())
                .genderType(property.getGenderType())
                .amenities(property.getAmenities())
                .active(property.getActive())
                .totalRooms(property.getRooms().size())
                .totalBeds(totalBeds)
                .availableBeds(availableBeds)
                .createdAt(property.getCreatedAt())
                .build();
    }

    private RoomResponse toRoomResponse(Room room) {
        List<BedResponse> bedDtos = room.getBeds().stream().map(this::toBedResponse).toList();
        long available = bedDtos.stream().filter(b -> b.getStatus() == BedStatus.AVAILABLE).count();
        return RoomResponse.builder()
                .id(room.getId())
                .propertyId(room.getProperty().getId())
                .roomNumber(room.getRoomNumber())
                .floorNumber(room.getFloorNumber())
                .sharingType(room.getSharingType())
                .monthlyRentPerBed(room.getMonthlyRentPerBed())
                .securityDeposit(room.getSecurityDeposit())
                .acAvailable(room.getAcAvailable())
                .totalBeds(bedDtos.size())
                .availableBeds(available)
                .beds(bedDtos)
                .build();
    }

    private BedResponse toBedResponse(Bed bed) {
        return BedResponse.builder()
                .id(bed.getId())
                .bedCode(bed.getBedCode())
                .status(bed.getStatus())
                .build();
    }
}
