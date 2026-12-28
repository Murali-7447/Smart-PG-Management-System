package com.pgmanagement.smartpg.repository;

import com.pgmanagement.smartpg.entity.Room;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoomRepository extends JpaRepository<Room, Long> {
    List<Room> findByPropertyIdOrderByFloorNumberAscRoomNumberAsc(Long propertyId);
    boolean existsByPropertyIdAndRoomNumber(Long propertyId, String roomNumber);
}
