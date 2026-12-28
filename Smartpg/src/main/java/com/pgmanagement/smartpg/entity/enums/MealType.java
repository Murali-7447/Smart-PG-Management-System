package com.pgmanagement.smartpg.entity.enums;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public enum MealType {
    BREAKFAST("Breakfast", "07:30 - 09:30", 1, LocalTime.of(21, 0)),
    LUNCH("Lunch", "12:30 - 14:30", 0, LocalTime.of(10, 0)),
    DINNER("Dinner", "19:30 - 21:30", 0, LocalTime.of(16, 0));

    private final String displayLabel;
    private final String defaultServingWindow;
    private final int cutoffDaysBefore;
    private final LocalTime cutoffTime;

    MealType(String displayLabel, String defaultServingWindow, int cutoffDaysBefore, LocalTime cutoffTime) {
        this.displayLabel = displayLabel;
        this.defaultServingWindow = defaultServingWindow;
        this.cutoffDaysBefore = cutoffDaysBefore;
        this.cutoffTime = cutoffTime;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }

    public String getDefaultServingWindow() {
        return defaultServingWindow;
    }

    public LocalDateTime cutoffDateTimeFor(LocalDate mealDate) {
        return LocalDateTime.of(mealDate.minusDays(cutoffDaysBefore), cutoffTime);
    }

    public boolean isCutoffPassed(LocalDate mealDate, LocalDateTime now) {
        return !now.isBefore(cutoffDateTimeFor(mealDate));
    }
}
