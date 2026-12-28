package com.pgmanagement.smartpg.dto.mess;

import lombok.Builder;
import lombok.Data;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
public class KitchenHeadcountResponse {
    private Long propertyId;
    private String propertyName;
    private LocalDate date;
    private DayOfWeek dayOfWeek;
    private int totalActiveResidents;
    private List<MealHeadcountItem> meals;
}
