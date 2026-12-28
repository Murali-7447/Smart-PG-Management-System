package com.pgmanagement.smartpg.dto.mess;

import com.pgmanagement.smartpg.entity.enums.DietaryTag;
import com.pgmanagement.smartpg.entity.enums.MealType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class TenantMealStatusResponse {
    private LocalDate mealDate;
    private MealType mealType;
    private String menuItems;
    private DietaryTag dietaryTag;
    private String servingWindow;
    private LocalDateTime cutoffDateTime;
    private boolean cutoffPassed;
    private boolean skipped;
    private String reason;
}
