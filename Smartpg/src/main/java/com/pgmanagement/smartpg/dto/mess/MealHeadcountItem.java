package com.pgmanagement.smartpg.dto.mess;

import com.pgmanagement.smartpg.entity.enums.DietaryTag;
import com.pgmanagement.smartpg.entity.enums.MealType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class MealHeadcountItem {
    private MealType mealType;
    private String menuItems;
    private DietaryTag dietaryTag;
    private String servingWindow;
    private LocalDateTime cutoffDateTime;
    private boolean cutoffPassed;
    private int totalActiveResidents;
    private int optedOutCount;
    private int platesToCook;
    private double optOutPercentage;
    private List<String> skippedTenants;
}
