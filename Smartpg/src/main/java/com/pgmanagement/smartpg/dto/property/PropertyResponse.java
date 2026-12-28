package com.pgmanagement.smartpg.dto.property;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class PropertyResponse {
    private Long id;
    private String name;
    private String address;
    private String city;
    private String genderType;
    private String amenities;
    private Boolean active;
    private int totalRooms;
    private int totalBeds;
    private long availableBeds;
    private LocalDateTime createdAt;
}
