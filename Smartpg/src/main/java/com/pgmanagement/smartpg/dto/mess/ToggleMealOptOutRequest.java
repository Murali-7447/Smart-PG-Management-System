package com.pgmanagement.smartpg.dto.mess;

import com.pgmanagement.smartpg.entity.enums.MealType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class ToggleMealOptOutRequest {

    @NotNull(message = "Meal date is required")
    private LocalDate mealDate;

    @NotNull(message = "Meal type is required")
    private MealType mealType;

    private boolean skipped;

    @Size(max = 250, message = "Reason cannot exceed 250 characters")
    private String reason;
}
