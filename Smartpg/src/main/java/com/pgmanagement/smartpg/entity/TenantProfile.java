package com.pgmanagement.smartpg.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "tenant_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantProfile extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false, length = 30)
    private String idProofType;

    @Column(nullable = false, unique = true, length = 50)
    private String idProofNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private KycStatus kycStatus = KycStatus.PENDING;

    @Column(nullable = false, length = 100)
    private String emergencyContactName;

    @Column(nullable = false, length = 15)
    private String emergencyContactPhone;

    @Column(length = 120)
    private String occupationOrCollege;

    @Column(nullable = false)
    private LocalDate joiningDate;
}
