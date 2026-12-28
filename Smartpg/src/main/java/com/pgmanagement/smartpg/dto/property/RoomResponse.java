package com.pgmanagement.smartpg.dto.property;

import com.pgmanagement.smartpg.entity.SharingType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class RoomResponse {
    private Long id;
    private Long propertyId;
    private String roomNumber;
    private Integer floorNumber;
    private SharingType sharingType;
    private BigDecimal monthlyRentPerBed;
    private BigDecimal securityDeposit;
    private Boolean acAvailable;
    private int totalBeds;
    private long availableBeds;
    private List<BedResponse> beds;
}
