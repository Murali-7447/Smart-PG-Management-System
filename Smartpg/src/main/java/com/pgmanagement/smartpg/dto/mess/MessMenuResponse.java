package com.pgmanagement.smartpg.dto.mess;

import com.pgmanagement.smartpg.entity.enums.DietaryTag;
import com.pgmanagement.smartpg.entity.enums.MealType;
import lombok.Builder;
import lombok.Data;

import java.time.DayOfWeek;

@Data
@Builder
public class MessMenuResponse {
    private Long id;
    private Long propertyId;
    private String propertyName;
    private DayOfWeek dayOfWeek;
    private MealType mealType;
    private String items;
    private DietaryTag dietaryTag;
    private String servingWindow;
}
