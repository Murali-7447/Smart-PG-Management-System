package com.pgmanagement.smartpg.repository;

import com.pgmanagement.smartpg.entity.MealOptOut;
import com.pgmanagement.smartpg.entity.enums.MealType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MealOptOutRepository extends JpaRepository<MealOptOut, Long> {
    Optional<MealOptOut> findByTenantIdAndMealDateAndMealType(Long tenantId, LocalDate mealDate, MealType mealType);
    List<MealOptOut> findByTenantIdAndMealDateBetweenOrderByMealDateAscMealTypeAsc(Long tenantId, LocalDate start, LocalDate end);
    List<MealOptOut> findByPropertyIdAndMealDateAndSkippedTrue(Long propertyId, LocalDate mealDate);
    long countByPropertyIdAndMealDateAndMealTypeAndSkippedTrue(Long propertyId, LocalDate mealDate, MealType mealType);
}
