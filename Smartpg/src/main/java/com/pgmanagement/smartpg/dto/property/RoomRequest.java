package com.pgmanagement.smartpg.dto.property;

import com.pgmanagement.smartpg.entity.SharingType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class RoomRequest {
    @NotBlank(message = "Room number is required")
    private String roomNumber;

    @NotNull(message = "Floor number is required")
    private Integer floorNumber;

    @NotNull(message = "Sharing type is required")
    private SharingType sharingType;

    @NotNull(message = "Monthly rent per bed is required")
    @DecimalMin(value = "500.0", message = "Rent must be at least 500")
    private BigDecimal monthlyRentPerBed;

    @NotNull(message = "Security deposit is required")
    @DecimalMin(value = "0.0", message = "Deposit cannot be negative")
    private BigDecimal securityDeposit;

    private Boolean acAvailable = false;
}
