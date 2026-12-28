package com.pgmanagement.smartpg.service.impl;

import com.pgmanagement.smartpg.dto.mess.*;
import com.pgmanagement.smartpg.entity.*;
import com.pgmanagement.smartpg.entity.enums.DietaryTag;
import com.pgmanagement.smartpg.entity.enums.MealType;
import com.pgmanagement.smartpg.exception.BadRequestException;
import com.pgmanagement.smartpg.exception.ResourceNotFoundException;
import com.pgmanagement.smartpg.repository.*;
import com.pgmanagement.smartpg.service.MessService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MessServiceImpl implements MessService {

    private static final int MAX_ADVANCE_DAYS = 30;
    private static final String MENU_NOT_UPDATED = "Menu not updated yet";
    private static final List<AllocationStatus> ACTIVE_MESS_STATUSES =
            List.of(AllocationStatus.ACTIVE, AllocationStatus.NOTICE_PERIOD);

    private static final Map<DayOfWeek, Map<MealType, DefaultMenuSlot>> DEFAULT_WEEKLY_MENU = buildDefaultWeeklyMenu();

    private final MessMenuRepository messMenuRepository;
    private final MealOptOutRepository mealOptOutRepository;
    private final PropertyRepository propertyRepository;
    private final BedAllocationRepository bedAllocationRepository;
    private final TenantProfileRepository tenantProfileRepository;
    private final Clock clock;

    @Value("${smartpg.mess.rebate-per-full-day:120.00}")
    private BigDecimal dailyRebateRate;

    @Value("${smartpg.mess.min-consecutive-days-for-rebate:5}")
    private int minConsecutiveDaysForRebate;

    @Override
    @Transactional
    public MessMenuResponse upsertMenuItem(UpsertMessMenuRequest request) {
        Property property = findPropertyOrThrow(request.getPropertyId());
        MessMenu menu = messMenuRepository
                .findByPropertyIdAndDayOfWeekAndMealType(property.getId(), request.getDayOfWeek(), request.getMealType())
                .orElseGet(() -> MessMenu.builder()
                        .property(property)
                        .dayOfWeek(request.getDayOfWeek())
                        .mealType(request.getMealType())
                        .build());

        menu.updateDetails(request.getItems().trim(), request.getDietaryTag(), request.getServingWindow());
        return toMenuResponse(messMenuRepository.save(menu));
    }

    @Override
    @Transactional
    public List<MessMenuResponse> seedDefaultWeeklyMenu(Long propertyId) {
        Property property = findPropertyOrThrow(propertyId);
        List<MessMenu> toCreate = new ArrayList<>();

        for (DayOfWeek day : DayOfWeek.values()) {
            Map<MealType, DefaultMenuSlot> daySlots = DEFAULT_WEEKLY_MENU.get(day);
            for (MealType mealType : MealType.values()) {
                boolean exists = messMenuRepository
                        .findByPropertyIdAndDayOfWeekAndMealType(propertyId, day, mealType)
                        .isPresent();
                if (!exists) {
                    DefaultMenuSlot slot = daySlots.get(mealType);
                    toCreate.add(MessMenu.builder()
                            .property(property)
                            .dayOfWeek(day)
                            .mealType(mealType)
                            .items(slot.items())
                            .dietaryTag(slot.dietaryTag())
                            .build());
                }
            }
        }

        if (!toCreate.isEmpty()) {
            messMenuRepository.saveAll(toCreate);
        }

        return messMenuRepository.findByPropertyIdOrderByDayOfWeekAscMealTypeAsc(propertyId)
                .stream()
                .map(this::toMenuResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessMenuResponse> getWeeklyMenu(Long propertyId, String requesterEmail) {
        Long resolvedPropertyId = propertyId != null
                ? propertyId
                : resolveActiveAllocationOrThrow(requesterEmail).getBed().getRoom().getProperty().getId();

        findPropertyOrThrow(resolvedPropertyId);
        return messMenuRepository.findByPropertyIdOrderByDayOfWeekAscMealTypeAsc(resolvedPropertyId)
                .stream()
                .map(this::toMenuResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TenantMealStatusResponse> getMyDailyMeals(String tenantEmail, LocalDate date) {
        BedAllocation allocation = resolveActiveAllocationOrThrow(tenantEmail);
        LocalDate targetDate = date != null ? date : LocalDate.now(clock);
        LocalDateTime now = LocalDateTime.now(clock);
        Long propertyId = allocation.getBed().getRoom().getProperty().getId();
        Long tenantId = allocation.getTenant().getId();

        Map<MealType, MessMenu> menuByMeal = messMenuRepository
                .findByPropertyIdAndDayOfWeekOrderByMealTypeAsc(propertyId, targetDate.getDayOfWeek())
                .stream()
                .collect(Collectors.toMap(MessMenu::getMealType, m -> m));

        Map<MealType, MealOptOut> optOutByMeal = mealOptOutRepository
                .findByTenantIdAndMealDateBetweenOrderByMealDateAscMealTypeAsc(tenantId, targetDate, targetDate)
                .stream()
                .collect(Collectors.toMap(MealOptOut::getMealType, o -> o));

        return Arrays.stream(MealType.values())
                .map(mealType -> toTenantMealStatus(
                        targetDate,
                        mealType,
                        menuByMeal.get(mealType),
                        optOutByMeal.get(mealType),
                        now
                ))
                .toList();
    }

    @Override
    @Transactional
    public TenantMealStatusResponse toggleMealOptOut(String tenantEmail, ToggleMealOptOutRequest request) {
        BedAllocation allocation = resolveActiveAllocationOrThrow(tenantEmail);
        LocalDateTime now = LocalDateTime.now(clock);
        validateOptOutDateWindow(request.getMealDate(), now.toLocalDate());

        TenantProfile tenant = allocation.getTenant();
        Property property = allocation.getBed().getRoom().getProperty();

        MealOptOut optOut = findOrCreateOptOut(tenant, property, request.getMealDate(), request.getMealType());
        optOut.updateOptOutStatus(request.isSkipped(), request.getReason(), now);
        MealOptOut saved = mealOptOutRepository.save(optOut);

        MessMenu menu = messMenuRepository
                .findByPropertyIdAndDayOfWeekAndMealType(property.getId(), request.getMealDate().getDayOfWeek(), request.getMealType())
                .orElse(null);

        return toTenantMealStatus(request.getMealDate(), request.getMealType(), menu, saved, now);
    }

    @Override
    @Transactional
    public DateRangeOptOutResponse skipDateRange(String tenantEmail, DateRangeOptOutRequest request) {
        BedAllocation allocation = resolveActiveAllocationOrThrow(tenantEmail);
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();

        validateDateRange(request.getStartDate(), request.getEndDate(), today);

        TenantProfile tenant = allocation.getTenant();
        Property property = allocation.getBed().getRoom().getProperty();

        int skippedCount = 0;
        int lockedPastCutoffCount = 0;
        Set<LocalDate> skippedDates = new LinkedHashSet<>();

        for (LocalDate date = request.getStartDate(); !date.isAfter(request.getEndDate()); date = date.plusDays(1)) {
            for (MealType mealType : MealType.values()) {
                if (date.isBefore(today) || mealType.isCutoffPassed(date, now)) {
                    lockedPastCutoffCount++;
                    continue;
                }
                MealOptOut optOut = findOrCreateOptOut(tenant, property, date, mealType);
                optOut.updateOptOutStatus(true, request.getReason(), now);
                mealOptOutRepository.save(optOut);
                skippedCount++;
                skippedDates.add(date);
            }
        }

        return DateRangeOptOutResponse.builder()
                .skippedCount(skippedCount)
                .lockedPastCutoffCount(lockedPastCutoffCount)
                .skippedDates(new ArrayList<>(skippedDates))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public KitchenHeadcountResponse getKitchenHeadcount(Long propertyId, LocalDate date) {
        Property property = findPropertyOrThrow(propertyId);
        LocalDate targetDate = date != null ? date : LocalDate.now(clock);
        LocalDateTime now = LocalDateTime.now(clock);

        int totalActiveResidents = (int) bedAllocationRepository
                .findByBedRoomPropertyIdAndStatusIn(propertyId, ACTIVE_MESS_STATUSES)
                .stream()
                .map(allocation -> allocation.getTenant().getId())
                .distinct()
                .count();

        Map<MealType, MessMenu> menuByMeal = messMenuRepository
                .findByPropertyIdAndDayOfWeekOrderByMealTypeAsc(propertyId, targetDate.getDayOfWeek())
                .stream()
                .collect(Collectors.toMap(MessMenu::getMealType, m -> m));

        Map<MealType, List<MealOptOut>> skippedByMeal = mealOptOutRepository
                .findByPropertyIdAndMealDateAndSkippedTrue(propertyId, targetDate)
                .stream()
                .collect(Collectors.groupingBy(MealOptOut::getMealType));

        List<MealHeadcountItem> meals = Arrays.stream(MealType.values())
                .map(mealType -> toMealHeadcountItem(
                        targetDate,
                        mealType,
                        menuByMeal.get(mealType),
                        skippedByMeal.getOrDefault(mealType, List.of()),
                        totalActiveResidents,
                        now
                ))
                .toList();

        return KitchenHeadcountResponse.builder()
                .propertyId(property.getId())
                .propertyName(property.getName())
                .date(targetDate)
                .dayOfWeek(targetDate.getDayOfWeek())
                .totalActiveResidents(totalActiveResidents)
                .meals(meals)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public MessRebateSummaryResponse getMyRebateSummary(String tenantEmail, YearMonth yearMonth) {
        TenantProfile tenant = tenantProfileRepository.findByUserEmail(tenantEmail)
                .orElseThrow(() -> new BadRequestException("Tenant profile not found"));

        YearMonth targetMonth = yearMonth != null ? yearMonth : YearMonth.now(clock);
        LocalDate start = targetMonth.atDay(1);
        LocalDate end = targetMonth.atEndOfMonth();

        Map<LocalDate, Set<MealType>> skippedMealsByDate = mealOptOutRepository
                .findByTenantIdAndMealDateBetweenOrderByMealDateAscMealTypeAsc(tenant.getId(), start, end)
                .stream()
                .filter(MealOptOut::isSkipped)
                .collect(Collectors.groupingBy(
                        MealOptOut::getMealDate,
                        TreeMap::new,
                        Collectors.mapping(MealOptOut::getMealType, Collectors.toSet())
                ));

        List<LocalDate> fullSkippedDates = new ArrayList<>();
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            if (skippedMealsByDate.getOrDefault(date, Set.of()).size() == MealType.values().length) {
                fullSkippedDates.add(date);
            }
        }

        RebateStreakResult streakResult = evaluateConsecutiveStreaks(fullSkippedDates);
        boolean eligible = streakResult.longestStreak() >= minConsecutiveDaysForRebate;
        BigDecimal estimatedRebate = eligible
                ? dailyRebateRate.multiply(BigDecimal.valueOf(streakResult.qualifyingDates().size()))
                : BigDecimal.ZERO;

        return MessRebateSummaryResponse.builder()
                .yearMonth(targetMonth.toString())
                .minConsecutiveDaysRequired(minConsecutiveDaysForRebate)
                .dailyRebateRate(dailyRebateRate)
                .fullSkippedDaysCount(fullSkippedDates.size())
                .longestConsecutiveStreak(streakResult.longestStreak())
                .eligible(eligible)
                .estimatedRebateAmount(estimatedRebate)
                .qualifyingDates(streakResult.qualifyingDates())
                .build();
    }

    private Property findPropertyOrThrow(Long propertyId) {
        return propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found with id: " + propertyId));
    }

    private BedAllocation resolveActiveAllocationOrThrow(String tenantEmail) {
        return bedAllocationRepository
                .findFirstByTenantUserEmailIgnoreCaseAndStatusIn(tenantEmail, ACTIVE_MESS_STATUSES)
                .orElseThrow(() -> new BadRequestException("No active bed allocation found for mess access"));
    }

    private void validateOptOutDateWindow(LocalDate mealDate, LocalDate today) {
        if (mealDate.isBefore(today)) {
            throw new BadRequestException("Cannot modify meal opt-out for past date: " + mealDate);
        }
        if (mealDate.isAfter(today.plusDays(MAX_ADVANCE_DAYS))) {
            throw new BadRequestException("Meal opt-out can only be scheduled up to " + MAX_ADVANCE_DAYS + " days in advance");
        }
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate, LocalDate today) {
        if (endDate.isBefore(startDate)) {
            throw new BadRequestException("End date cannot be before start date");
        }
        long totalDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (totalDays > MAX_ADVANCE_DAYS) {
            throw new BadRequestException("Date range cannot exceed " + MAX_ADVANCE_DAYS + " days");
        }
        if (endDate.isAfter(today.plusDays(MAX_ADVANCE_DAYS))) {
            throw new BadRequestException("End date cannot be more than " + MAX_ADVANCE_DAYS + " days ahead");
        }
    }

    private MealOptOut findOrCreateOptOut(TenantProfile tenant, Property property, LocalDate mealDate, MealType mealType) {
        return mealOptOutRepository
                .findByTenantIdAndMealDateAndMealType(tenant.getId(), mealDate, mealType)
                .orElseGet(() -> MealOptOut.builder()
                        .tenant(tenant)
                        .property(property)
                        .mealDate(mealDate)
                        .mealType(mealType)
                        .build());
    }

    private RebateStreakResult evaluateConsecutiveStreaks(List<LocalDate> fullSkippedDates) {
        if (fullSkippedDates.isEmpty()) {
            return new RebateStreakResult(0, List.of());
        }

        int longestStreak = 0;
        List<LocalDate> qualifyingDates = new ArrayList<>();
        List<LocalDate> currentStreak = new ArrayList<>();

        for (LocalDate date : fullSkippedDates) {
            if (currentStreak.isEmpty() || currentStreak.get(currentStreak.size() - 1).plusDays(1).equals(date)) {
                currentStreak.add(date);
            } else {
                longestStreak = Math.max(longestStreak, currentStreak.size());
                if (currentStreak.size() >= minConsecutiveDaysForRebate) {
                    qualifyingDates.addAll(currentStreak);
                }
                currentStreak = new ArrayList<>();
                currentStreak.add(date);
            }
        }

        longestStreak = Math.max(longestStreak, currentStreak.size());
        if (currentStreak.size() >= minConsecutiveDaysForRebate) {
            qualifyingDates.addAll(currentStreak);
        }

        return new RebateStreakResult(longestStreak, qualifyingDates);
    }

    private MessMenuResponse toMenuResponse(MessMenu menu) {
        return MessMenuResponse.builder()
                .id(menu.getId())
                .propertyId(menu.getProperty().getId())
                .propertyName(menu.getProperty().getName())
                .dayOfWeek(menu.getDayOfWeek())
                .mealType(menu.getMealType())
                .items(menu.getItems())
                .dietaryTag(menu.getDietaryTag())
                .servingWindow(menu.resolveServingWindow())
                .build();
    }

    private TenantMealStatusResponse toTenantMealStatus(
            LocalDate mealDate,
            MealType mealType,
            MessMenu menu,
            MealOptOut optOut,
            LocalDateTime now
    ) {
        return TenantMealStatusResponse.builder()
                .mealDate(mealDate)
                .mealType(mealType)
                .menuItems(menu != null ? menu.getItems() : MENU_NOT_UPDATED)
                .dietaryTag(menu != null ? menu.getDietaryTag() : DietaryTag.VEG)
                .servingWindow(menu != null ? menu.resolveServingWindow() : mealType.getDefaultServingWindow())
                .cutoffDateTime(mealType.cutoffDateTimeFor(mealDate))
                .cutoffPassed(mealType.isCutoffPassed(mealDate, now))
                .skipped(optOut != null && optOut.isSkipped())
                .reason(optOut != null ? optOut.getReason() : null)
                .build();
    }

    private MealHeadcountItem toMealHeadcountItem(
            LocalDate targetDate,
            MealType mealType,
            MessMenu menu,
            List<MealOptOut> skippedOptOuts,
            int totalActiveResidents,
            LocalDateTime now
    ) {
        int optedOutCount = skippedOptOuts.size();
        int platesToCook = Math.max(0, totalActiveResidents - optedOutCount);
        double optOutPercentage = totalActiveResidents == 0
                ? 0.0
                : Math.round((optedOutCount * 1000.0 / totalActiveResidents)) / 10.0;

        List<String> skippedTenants = skippedOptOuts.stream()
                .map(optOut -> optOut.getTenant().getUser().getFullName())
                .distinct()
                .sorted()
                .toList();

        return MealHeadcountItem.builder()
                .mealType(mealType)
                .menuItems(menu != null ? menu.getItems() : MENU_NOT_UPDATED)
                .dietaryTag(menu != null ? menu.getDietaryTag() : DietaryTag.VEG)
                .servingWindow(menu != null ? menu.resolveServingWindow() : mealType.getDefaultServingWindow())
                .cutoffDateTime(mealType.cutoffDateTimeFor(targetDate))
                .cutoffPassed(mealType.isCutoffPassed(targetDate, now))
                .totalActiveResidents(totalActiveResidents)
                .optedOutCount(optedOutCount)
                .platesToCook(platesToCook)
                .optOutPercentage(optOutPercentage)
                .skippedTenants(skippedTenants)
                .build();
    }

    private static Map<DayOfWeek, Map<MealType, DefaultMenuSlot>> buildDefaultWeeklyMenu() {
        Map<DayOfWeek, Map<MealType, DefaultMenuSlot>> menu = new EnumMap<>(DayOfWeek.class);
        menu.put(DayOfWeek.MONDAY, Map.of(
                MealType.BREAKFAST, new DefaultMenuSlot("Idli, Vada, Sambar & Coconut Chutney, Tea/Coffee", DietaryTag.VEG),
                MealType.LUNCH, new DefaultMenuSlot("Steamed Rice, Phulka, Dal Tadka, Aloo Gobi, Curd", DietaryTag.VEG),
                MealType.DINNER, new DefaultMenuSlot("Chapati, Jeera Rice, Paneer Butter Masala, Salad", DietaryTag.VEG)
        ));
        menu.put(DayOfWeek.TUESDAY, Map.of(
                MealType.BREAKFAST, new DefaultMenuSlot("Aloo Paratha, Curd, Pickle, Tea/Coffee", DietaryTag.VEG),
                MealType.LUNCH, new DefaultMenuSlot("Steamed Rice, Roti, Rajma Masala, Bhindi Fry, Buttermilk", DietaryTag.VEG),
                MealType.DINNER, new DefaultMenuSlot("Phulka, Egg Curry / Veg Kofta, Dal Fry, Rice", DietaryTag.NON_VEG)
        ));
        menu.put(DayOfWeek.WEDNESDAY, Map.of(
                MealType.BREAKFAST, new DefaultMenuSlot("Poha with Peanuts, Boiled Eggs / Banana, Tea/Coffee", DietaryTag.VEG),
                MealType.LUNCH, new DefaultMenuSlot("Steamed Rice, Chapati, Chole Masala, Mix Veg, Curd", DietaryTag.VEG),
                MealType.DINNER, new DefaultMenuSlot("Roti, Chicken Curry / Kadai Paneer, Jeera Rice", DietaryTag.NON_VEG)
        ));
        menu.put(DayOfWeek.THURSDAY, Map.of(
                MealType.BREAKFAST, new DefaultMenuSlot("Masala Dosa, Sambar, Red Chutney, Tea/Coffee", DietaryTag.VEG),
                MealType.LUNCH, new DefaultMenuSlot("Steamed Rice, Phulka, Sambar, Cabbage Poriyal, Papad", DietaryTag.VEG),
                MealType.DINNER, new DefaultMenuSlot("Chapati, Veg Pulao, Dal Makhani, Raita", DietaryTag.VEG)
        ));
        menu.put(DayOfWeek.FRIDAY, Map.of(
                MealType.BREAKFAST, new DefaultMenuSlot("Upma, Kesari Bath, Coconut Chutney, Tea/Coffee", DietaryTag.VEG),
                MealType.LUNCH, new DefaultMenuSlot("Steamed Rice, Roti, Kadhi Pakora, Aloo Matar, Curd", DietaryTag.VEG),
                MealType.DINNER, new DefaultMenuSlot("Veg Fried Rice, Gobi Manchurian, Hot & Sour Soup", DietaryTag.SPECIAL)
        ));
        menu.put(DayOfWeek.SATURDAY, Map.of(
                MealType.BREAKFAST, new DefaultMenuSlot("Poori, Chana Masala, Halwa, Tea/Coffee", DietaryTag.VEG),
                MealType.LUNCH, new DefaultMenuSlot("Steamed Rice, Phulka, Moong Dal, Baingan Bharta, Curd", DietaryTag.VEG),
                MealType.DINNER, new DefaultMenuSlot("Chapati, Dal Tadka, Matar Paneer, Steamed Rice", DietaryTag.VEG)
        ));
        menu.put(DayOfWeek.SUNDAY, Map.of(
                MealType.BREAKFAST, new DefaultMenuSlot("Chole Bhature, Sweet Lassi, Tea/Coffee", DietaryTag.SPECIAL),
                MealType.LUNCH, new DefaultMenuSlot("Hyderabadi Chicken / Veg Dum Biryani, Mirchi Ka Salan, Raita", DietaryTag.SPECIAL),
                MealType.DINNER, new DefaultMenuSlot("Phulka, Khichdi, Aloo Jeera, Gulab Jamun", DietaryTag.VEG)
        ));
        return Collections.unmodifiableMap(menu);
    }

    private record DefaultMenuSlot(String items, DietaryTag dietaryTag) {}

    private record RebateStreakResult(int longestStreak, List<LocalDate> qualifyingDates) {}
}
