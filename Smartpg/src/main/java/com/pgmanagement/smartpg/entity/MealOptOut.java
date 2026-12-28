package com.pgmanagement.smartpg.entity;

import com.pgmanagement.smartpg.entity.enums.MealType;
import com.pgmanagement.smartpg.exception.BadRequestException;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "meal_opt_outs", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"tenant_id", "meal_date", "meal_type"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MealOptOut extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private TenantProfile tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id", nullable = false)
    private Property property;

    @Column(name = "meal_date", nullable = false)
    private LocalDate mealDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "meal_type", nullable = false, length = 20)
    private MealType mealType;

    @Column(nullable = false)
    @Builder.Default
    private boolean skipped = false;

    @Column(length = 250)
    private String reason;

    public void updateOptOutStatus(boolean skipped, String reason, LocalDateTime now) {
        if (mealType.isCutoffPassed(this.mealDate, now)) {
            throw new BadRequestException("Cutoff time has passed for " + mealType + " on " + mealDate);
        }
        this.skipped = skipped;
        this.reason = skipped && reason != null && !reason.isBlank() ? reason.trim() : null;
    }
}
