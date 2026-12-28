package com.pgmanagement.smartpg.entity;

import com.pgmanagement.smartpg.entity.enums.DietaryTag;
import com.pgmanagement.smartpg.entity.enums.MealType;
import jakarta.persistence.*;
import lombok.*;

import java.time.DayOfWeek;

@Entity
@Table(name = "mess_menus", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"property_id", "day_of_week", "meal_type"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MessMenu extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id", nullable = false)
    private Property property;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", nullable = false, length = 15)
    private DayOfWeek dayOfWeek;

    @Enumerated(EnumType.STRING)
    @Column(name = "meal_type", nullable = false, length = 20)
    private MealType mealType;

    @Column(nullable = false, length = 500)
    private String items;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private DietaryTag dietaryTag = DietaryTag.VEG;

    @Column(length = 50)
    private String servingWindow;

    public void updateDetails(String items, DietaryTag dietaryTag, String servingWindow) {
        this.items = items;
        this.dietaryTag = dietaryTag != null ? dietaryTag : DietaryTag.VEG;
        this.servingWindow = (servingWindow != null && !servingWindow.isBlank()) ? servingWindow.trim() : null;
    }

    public String resolveServingWindow() {
        return (servingWindow != null && !servingWindow.isBlank())
                ? servingWindow
                : mealType.getDefaultServingWindow();
    }
}
