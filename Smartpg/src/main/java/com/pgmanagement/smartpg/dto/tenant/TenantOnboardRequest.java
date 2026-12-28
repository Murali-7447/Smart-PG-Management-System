package com.pgmanagement.smartpg.dto.tenant;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class TenantOnboardRequest {
    @NotBlank(message = "Full name is required")
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Phone is required")
    @Size(min = 10, max = 15)
    private String phone;

    @NotBlank(message = "Initial password is required")
    @Size(min = 6)
    private String password;

    @NotBlank(message = "ID proof type is required (AADHAAR, PAN, PASSPORT)")
    private String idProofType;

    @NotBlank(message = "ID proof number is required")
    private String idProofNumber;

    @NotBlank(message = "Emergency contact name is required")
    private String emergencyContactName;

    @NotBlank(message = "Emergency contact phone is required")
    private String emergencyContactPhone;

    private String occupationOrCollege;

    @NotNull(message = "Joining date is required")
    private LocalDate joiningDate;
}
