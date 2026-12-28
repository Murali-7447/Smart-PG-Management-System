package com.pgmanagement.smartpg.dto.mess;

import com.pgmanagement.smartpg.entity.enums.DietaryTag;
import com.pgmanagement.smartpg.entity.enums.MealType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.DayOfWeek;

@Data
public class UpsertMessMenuRequest {

    @NotNull(message = "Property ID is required")
    private Long propertyId;

    @NotNull(message = "Day of week is required")
    private DayOfWeek dayOfWeek;

    @NotNull(message = "Meal type is required")
    private MealType mealType;

    @NotBlank(message = "Menu items are required")
    @Size(max = 500, message = "Menu items cannot exceed 500 characters")
    private String items;

    @NotNull(message = "Dietary tag is required")
    private DietaryTag dietaryTag;

    @Size(max = 50, message = "Serving window cannot exceed 50 characters")
    private String servingWindow;
}
