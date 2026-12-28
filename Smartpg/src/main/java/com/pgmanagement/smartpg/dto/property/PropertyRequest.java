package com.pgmanagement.smartpg.dto.property;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PropertyRequest {
    @NotBlank(message = "Property name is required")
    private String name;

    @NotBlank(message = "Address is required")
    private String address;

    @NotBlank(message = "City is required")
    private String city;

    @NotBlank(message = "Gender type is required (BOYS, GIRLS, CO_LIVING)")
    private String genderType;

    private String amenities;
}
