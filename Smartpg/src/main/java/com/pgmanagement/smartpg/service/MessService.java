package com.pgmanagement.smartpg.service;

import com.pgmanagement.smartpg.dto.mess.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public interface MessService {
    MessMenuResponse upsertMenuItem(UpsertMessMenuRequest request);
    List<MessMenuResponse> seedDefaultWeeklyMenu(Long propertyId);
    List<MessMenuResponse> getWeeklyMenu(Long propertyId, String requesterEmail);
    List<TenantMealStatusResponse> getMyDailyMeals(String tenantEmail, LocalDate date);
    TenantMealStatusResponse toggleMealOptOut(String tenantEmail, ToggleMealOptOutRequest request);
    DateRangeOptOutResponse skipDateRange(String tenantEmail, DateRangeOptOutRequest request);
    KitchenHeadcountResponse getKitchenHeadcount(Long propertyId, LocalDate date);
    MessRebateSummaryResponse getMyRebateSummary(String tenantEmail, YearMonth yearMonth);
}
