package com.pgmanagement.smartpg.repository;

import com.pgmanagement.smartpg.entity.MessMenu;
import com.pgmanagement.smartpg.entity.enums.MealType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;

public interface MessMenuRepository extends JpaRepository<MessMenu, Long> {
    List<MessMenu> findByPropertyIdOrderByDayOfWeekAscMealTypeAsc(Long propertyId);
    List<MessMenu> findByPropertyIdAndDayOfWeekOrderByMealTypeAsc(Long propertyId, DayOfWeek dayOfWeek);
    Optional<MessMenu> findByPropertyIdAndDayOfWeekAndMealType(Long propertyId, DayOfWeek dayOfWeek, MealType mealType);
}
