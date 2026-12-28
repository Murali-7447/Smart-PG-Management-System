package com.pgmanagement.smartpg.dto.staff;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class WardenResponse {
    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private Boolean active;
    private LocalDateTime createdAt;
}
