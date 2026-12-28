import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  Award,
  CalendarDays,
  ChevronDown,
  ChevronUp,
  Clock,
  Lock,
  Pencil,
  Sparkles,
  Users,
  UtensilsCrossed,
} from 'lucide-react';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { Modal } from '../components/ui/Modal';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { extractApiErrorMessage } from '../lib/errorHandler';
import {
  formatCurrency,
  formatDateTime,
  getCurrentBillingMonth,
  getTodayIsoDate,
} from '../lib/formatters';
import { messService } from '../services/messService';
import { propertyService } from '../services/propertyService';
import type {
  DayOfWeek,
  DietaryTag,
  KitchenHeadcountResponse,
  MealType,
  MessMenuResponse,
  MessRebateSummaryResponse,
  PropertyResponse,
  TenantMealStatusResponse,
} from '../types/api';

const DAYS_OF_WEEK: DayOfWeek[] = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
  'SUNDAY',
];

const MEAL_TYPES: MealType[] = ['BREAKFAST', 'LUNCH', 'DINNER'];

const DIETARY_BADGE_CLASSES: Record<DietaryTag, string> = {
  VEG: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  NON_VEG: 'bg-rose-50 text-rose-700 border-rose-200',
  SPECIAL: 'bg-purple-50 text-purple-700 border-purple-200',
};

function addDaysToIsoDate(isoDate: string, days: number): string {
  const date = new Date(`${isoDate}T00:00:00`);
  date.setDate(date.getDate() + days);
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

function formatDayLabel(day: DayOfWeek): string {
  return day.charAt(0) + day.slice(1).toLowerCase();
}

function DietaryBadge({ tag }: { tag: DietaryTag }) {
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2 py-0.5 text-[11px] font-semibold ${DIETARY_BADGE_CLASSES[tag]}`}
    >
      {tag === 'NON_VEG' ? 'Non-Veg' : tag === 'SPECIAL' ? 'Special' : 'Veg'}
    </span>
  );
}

function TenantMessView() {
  const { showSuccess, showError } = useToast();
  const today = getTodayIsoDate();
  const tomorrow = addDaysToIsoDate(today, 1);

  const [selectedDate, setSelectedDate] = useState(today);
  const [dailyMeals, setDailyMeals] = useState<TenantMealStatusResponse[]>([]);
  const [weeklyMenu, setWeeklyMenu] = useState<MessMenuResponse[]>([]);
  const [rebateSummary, setRebateSummary] =
    useState<MessRebateSummaryResponse | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [togglingMeal, setTogglingMeal] = useState<MealType | null>(null);

  // Date-range skip modal
  const [isRangeModalOpen, setIsRangeModalOpen] = useState(false);
  const [rangeStartDate, setRangeStartDate] = useState(tomorrow);
  const [rangeEndDate, setRangeEndDate] = useState(addDaysToIsoDate(tomorrow, 4));
  const [rangeReason, setRangeReason] = useState('');
  const [isSubmittingRange, setIsSubmittingRange] = useState(false);

  const loadTenantMess = useCallback(async () => {
    setIsLoading(true);
    try {
      const currentMonth = getCurrentBillingMonth();
      const [meals, menu, rebate] = await Promise.all([
        messService.getMyDailyMeals(selectedDate),
        messService.getWeeklyMenu(),
        messService.getMyRebateSummary(currentMonth),
      ]);
      setDailyMeals(meals);
      setWeeklyMenu(menu);
      setRebateSummary(rebate);
    } catch (error) {
      showError(
        extractApiErrorMessage(error, 'Failed to load mess menu and meals.')
      );
    } finally {
      setIsLoading(false);
    }
  }, [selectedDate, showError]);

  useEffect(() => {
    loadTenantMess();
  }, [loadTenantMess]);

  const handleToggleMeal = async (meal: TenantMealStatusResponse) => {
    if (meal.cutoffPassed || togglingMeal !== null) return;
    setTogglingMeal(meal.mealType);
    try {
      await messService.toggleMealOptOut({
        mealDate: meal.mealDate,
        mealType: meal.mealType,
        skipped: !meal.skipped,
      });
      showSuccess(
        !meal.skipped
          ? `Opted out of ${meal.mealType.toLowerCase()} on ${meal.mealDate}.`
          : `Reinstated ${meal.mealType.toLowerCase()} on ${meal.mealDate}.`
      );
      await loadTenantMess();
    } catch (error) {
      showError(
        extractApiErrorMessage(error, 'Failed to update meal preference.')
      );
    } finally {
      setTogglingMeal(null);
    }
  };

  const handleSkipRange = async (event: FormEvent) => {
    event.preventDefault();
    if (isSubmittingRange) return;
    setIsSubmittingRange(true);
    try {
      const result = await messService.skipDateRange({
        startDate: rangeStartDate,
        endDate: rangeEndDate,
        reason: rangeReason.trim() || undefined,
      });
      showSuccess(
        `Skipped ${result.skippedCount} meal(s) across ${result.skippedDates.length} day(s)${
          result.lockedPastCutoffCount > 0
            ? ` (${result.lockedPastCutoffCount} past-cutoff meal(s) locked)`
            : ''
        }.`
      );
      setIsRangeModalOpen(false);
      setRangeReason('');
      await loadTenantMess();
    } catch (error) {
      showError(
        extractApiErrorMessage(error, 'Failed to skip meals for date range.')
      );
    } finally {
      setIsSubmittingRange(false);
    }
  };

  if (isLoading) {
    return <LoadingSpinner label="Loading your mess menu and meal plan..." />;
  }

  const menuLookup = new Map<string, MessMenuResponse>();
  weeklyMenu.forEach((item) => {
    menuLookup.set(`${item.dayOfWeek}-${item.mealType}`, item);
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Mess & Food
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            View the weekly menu, skip upcoming meals before cutoff, and track
            mess rebate eligibility
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setSelectedDate(today)}
            className={`rounded-lg border px-3 py-2 text-xs font-semibold ${
              selectedDate === today
                ? 'border-indigo-600 bg-indigo-50 text-indigo-700'
                : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
            }`}
          >
            Today
          </button>
          <button
            type="button"
            onClick={() => setSelectedDate(tomorrow)}
            className={`rounded-lg border px-3 py-2 text-xs font-semibold ${
              selectedDate === tomorrow
                ? 'border-indigo-600 bg-indigo-50 text-indigo-700'
                : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
            }`}
          >
            Tomorrow
          </button>
          <input
            type="date"
            value={selectedDate}
            onChange={(e) => setSelectedDate(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 focus:border-indigo-500 focus:outline-none"
          />
          <button
            type="button"
            onClick={() => setIsRangeModalOpen(true)}
            className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
          >
            <CalendarDays className="h-4 w-4" />
            Skip Multiple Days (Hometown Visit)
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
        {dailyMeals.map((meal) => (
          <div
            key={meal.mealType}
            className={`flex flex-col justify-between rounded-xl border p-5 shadow-sm ${
              meal.skipped
                ? 'border-amber-200 bg-amber-50/40'
                : 'border-slate-200 bg-white'
            }`}
          >
            <div>
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <UtensilsCrossed className="h-4 w-4 text-indigo-600" />
                  <h2 className="text-base font-bold text-slate-900">
                    {meal.mealType.charAt(0) +
                      meal.mealType.slice(1).toLowerCase()}
                  </h2>
                </div>
                <DietaryBadge tag={meal.dietaryTag} />
              </div>

              <p className="mt-1 text-xs font-medium text-slate-500">
                Serving: {meal.servingWindow}
              </p>

              <p className="mt-3 text-sm text-slate-800">{meal.menuItems}</p>
            </div>

            <div className="mt-4 space-y-3 border-t border-slate-200/80 pt-3">
              <div className="flex items-center justify-between text-xs">
                {meal.cutoffPassed ? (
                  <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2.5 py-1 font-semibold text-slate-600">
                    <Lock className="h-3 w-3" />
                    Locked (cutoff passed)
                  </span>
                ) : (
                  <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2.5 py-1 font-semibold text-amber-800">
                    <Clock className="h-3 w-3" />
                    Cutoff: {formatDateTime(meal.cutoffDateTime)}
                  </span>
                )}

                <span
                  className={`font-semibold ${
                    meal.skipped ? 'text-amber-700' : 'text-emerald-700'
                  }`}
                >
                  {meal.skipped ? 'Skipped' : 'Eating'}
                </span>
              </div>

              <button
                type="button"
                disabled={meal.cutoffPassed || togglingMeal === meal.mealType}
                onClick={() => handleToggleMeal(meal)}
                className={`w-full rounded-lg px-3 py-2 text-xs font-semibold transition-colors disabled:cursor-not-allowed disabled:opacity-50 ${
                  meal.skipped
                    ? 'border border-emerald-300 bg-white text-emerald-700 hover:bg-emerald-50'
                    : 'bg-amber-600 text-white hover:bg-amber-700'
                }`}
              >
                {togglingMeal === meal.mealType
                  ? 'Updating...'
                  : meal.skipped
                    ? "I'm Eating (Reinstate)"
                    : 'Skip Meal'}
              </button>
            </div>
          </div>
        ))}
      </div>

      {rebateSummary && (
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div className="flex items-center gap-3">
              <div
                className={`flex h-11 w-11 items-center justify-center rounded-xl ${
                  rebateSummary.eligible
                    ? 'bg-emerald-50 text-emerald-600'
                    : 'bg-indigo-50 text-indigo-600'
                }`}
              >
                <Award className="h-5 w-5" />
              </div>
              <div>
                <h2 className="text-base font-semibold text-slate-900">
                  Mess Rebate Eligibility ({rebateSummary.yearMonth})
                </h2>
                <p className="text-xs text-slate-500">
                  Skip all 3 meals for at least{' '}
                  {rebateSummary.minConsecutiveDaysRequired} consecutive days to
                  earn {formatCurrency(rebateSummary.dailyRebateRate)}/day
                  rebate
                </p>
              </div>
            </div>

            <div className="flex items-center gap-6">
              <div className="text-right">
                <p className="text-xs text-slate-500">Full Skipped Days</p>
                <p className="text-lg font-bold text-slate-900">
                  {rebateSummary.fullSkippedDaysCount}
                </p>
              </div>
              <div className="text-right">
                <p className="text-xs text-slate-500">Consecutive Streak</p>
                <p className="text-lg font-bold text-indigo-700">
                  {rebateSummary.longestConsecutiveStreak} /{' '}
                  {rebateSummary.minConsecutiveDaysRequired} days
                </p>
              </div>
              <div className="text-right">
                <p className="text-xs text-slate-500">Estimated Rebate</p>
                <p
                  className={`text-lg font-bold ${
                    rebateSummary.eligible
                      ? 'text-emerald-700'
                      : 'text-slate-400'
                  }`}
                >
                  {formatCurrency(rebateSummary.estimatedRebateAmount)}
                </p>
              </div>
            </div>
          </div>
        </section>
      )}

      <section className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div className="border-b border-slate-200 px-6 py-4">
          <h2 className="text-base font-semibold text-slate-900">
            Full Weekly Menu
          </h2>
        </div>
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wider text-slate-500">
              <tr>
                <th className="px-5 py-3">Day</th>
                {MEAL_TYPES.map((mealType) => (
                  <th key={mealType} className="px-5 py-3">
                    {mealType}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {DAYS_OF_WEEK.map((day) => (
                <tr key={day} className="hover:bg-slate-50/70">
                  <td className="px-5 py-3.5 font-semibold text-slate-900">
                    {formatDayLabel(day)}
                  </td>
                  {MEAL_TYPES.map((mealType) => {
                    const entry = menuLookup.get(`${day}-${mealType}`);
                    return (
                      <td key={mealType} className="px-5 py-3.5 align-top">
                        {entry ? (
                          <div className="space-y-1">
                            <div className="flex items-center gap-2">
                              <DietaryBadge tag={entry.dietaryTag} />
                              <span className="text-[11px] text-slate-400">
                                {entry.servingWindow}
                              </span>
                            </div>
                            <p className="text-xs text-slate-700">
                              {entry.items}
                            </p>
                          </div>
                        ) : (
                          <span className="text-xs text-slate-400">
                            Not configured
                          </span>
                        )}
                      </td>
                    );
                  })}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      <Modal
        isOpen={isRangeModalOpen}
        onClose={() => !isSubmittingRange && setIsRangeModalOpen(false)}
        title="Skip Multiple Days (Hometown Visit)"
        subtitle="Marks Breakfast, Lunch & Dinner as skipped for all upcoming meals before cutoff"
      >
        <form onSubmit={handleSkipRange} className="space-y-4">
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Start Date
              </label>
              <input
                type="date"
                required
                min={today}
                value={rangeStartDate}
                onChange={(e) => setRangeStartDate(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                End Date
              </label>
              <input
                type="date"
                required
                min={rangeStartDate}
                value={rangeEndDate}
                onChange={(e) => setRangeEndDate(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Reason (Optional)
            </label>
            <input
              type="text"
              maxLength={250}
              value={rangeReason}
              onChange={(e) => setRangeReason(e.target.value)}
              placeholder="e.g. Hometown visit / Semester break"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              disabled={isSubmittingRange}
              onClick={() => setIsRangeModalOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmittingRange}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            >
              {isSubmittingRange ? 'Skipping...' : 'Confirm Skip Range'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

function StaffMessView() {
  const { showSuccess, showError } = useToast();
  const [properties, setProperties] = useState<PropertyResponse[]>([]);
  const [selectedPropertyId, setSelectedPropertyId] = useState<number | null>(
    null
  );
  const [selectedDate, setSelectedDate] = useState(getTodayIsoDate());
  const [headcount, setHeadcount] = useState<KitchenHeadcountResponse | null>(
    null
  );
  const [weeklyMenu, setWeeklyMenu] = useState<MessMenuResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [isSeeding, setIsSeeding] = useState(false);
  const [expandedMeal, setExpandedMeal] = useState<MealType | null>(null);

  // Edit menu slot modal
  const [editingSlot, setEditingSlot] = useState<{
    dayOfWeek: DayOfWeek;
    mealType: MealType;
  } | null>(null);
  const [editItems, setEditItems] = useState('');
  const [editDietaryTag, setEditDietaryTag] = useState<DietaryTag>('VEG');
  const [editServingWindow, setEditServingWindow] = useState('');
  const [isSavingSlot, setIsSavingSlot] = useState(false);

  useEffect(() => {
    propertyService
      .getProperties()
      .then((list) => {
        setProperties(list);
        if (list.length > 0) {
          setSelectedPropertyId(list[0].id);
        } else {
          setIsLoading(false);
        }
      })
      .catch((error) => {
        showError(extractApiErrorMessage(error, 'Failed to load properties.'));
        setIsLoading(false);
      });
  }, [showError]);

  const loadPropertyMessData = useCallback(async () => {
    if (!selectedPropertyId) return;
    setIsLoading(true);
    try {
      const [headcountData, menuData] = await Promise.all([
        messService.getKitchenHeadcount(selectedPropertyId, selectedDate),
        messService.getWeeklyMenu(selectedPropertyId),
      ]);
      setHeadcount(headcountData);
      setWeeklyMenu(menuData);
    } catch (error) {
      showError(
        extractApiErrorMessage(error, 'Failed to load kitchen headcount.')
      );
    } finally {
      setIsLoading(false);
    }
  }, [selectedPropertyId, selectedDate, showError]);

  useEffect(() => {
    loadPropertyMessData();
  }, [loadPropertyMessData]);

  const handleSeedDefaultMenu = async () => {
    if (!selectedPropertyId || isSeeding) return;
    setIsSeeding(true);
    try {
      await messService.seedDefaultWeeklyMenu(selectedPropertyId);
      showSuccess('Default weekly menu populated for empty slots.');
      await loadPropertyMessData();
    } catch (error) {
      showError(
        extractApiErrorMessage(error, 'Failed to load default weekly menu.')
      );
    } finally {
      setIsSeeding(false);
    }
  };

  const openEditSlotModal = (
    dayOfWeek: DayOfWeek,
    mealType: MealType,
    existing?: MessMenuResponse
  ) => {
    setEditingSlot({ dayOfWeek, mealType });
    setEditItems(existing?.items ?? '');
    setEditDietaryTag(existing?.dietaryTag ?? 'VEG');
    setEditServingWindow(existing?.servingWindow ?? '');
  };

  const handleSaveSlot = async (event: FormEvent) => {
    event.preventDefault();
    if (!editingSlot || !selectedPropertyId || isSavingSlot) return;
    setIsSavingSlot(true);
    try {
      await messService.upsertMenuItem({
        propertyId: selectedPropertyId,
        dayOfWeek: editingSlot.dayOfWeek,
        mealType: editingSlot.mealType,
        items: editItems.trim(),
        dietaryTag: editDietaryTag,
        servingWindow: editServingWindow.trim() || undefined,
      });
      showSuccess(
        `Updated ${formatDayLabel(editingSlot.dayOfWeek)} ${editingSlot.mealType.toLowerCase()} menu.`
      );
      setEditingSlot(null);
      await loadPropertyMessData();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to update menu slot.'));
    } finally {
      setIsSavingSlot(false);
    }
  };

  if (isLoading) {
    return <LoadingSpinner label="Loading kitchen headcount & weekly menu..." />;
  }

  if (properties.length === 0) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
        Create a property first to manage mess menus and kitchen headcounts.
      </div>
    );
  }

  const menuLookup = new Map<string, MessMenuResponse>();
  weeklyMenu.forEach((item) => {
    menuLookup.set(`${item.dayOfWeek}-${item.mealType}`, item);
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Mess & Kitchen Operations
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Track live plates to cook per meal and manage property-wise weekly
            menus
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <select
            value={selectedPropertyId ?? ''}
            onChange={(e) => setSelectedPropertyId(Number(e.target.value))}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 focus:border-indigo-500 focus:outline-none"
          >
            {properties.map((prop) => (
              <option key={prop.id} value={prop.id}>
                {prop.name}
              </option>
            ))}
          </select>

          <input
            type="date"
            value={selectedDate}
            onChange={(e) => setSelectedDate(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 focus:border-indigo-500 focus:outline-none"
          />

          <button
            type="button"
            disabled={isSeeding}
            onClick={handleSeedDefaultMenu}
            className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700 disabled:opacity-60"
          >
            <Sparkles className="h-4 w-4" />
            {isSeeding ? 'Loading...' : 'Load Default Menu'}
          </button>
        </div>
      </div>

      {headcount && (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
          {headcount.meals.map((meal) => {
            const isExpanded = expandedMeal === meal.mealType;
            return (
              <div
                key={meal.mealType}
                className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm"
              >
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <UtensilsCrossed className="h-4 w-4 text-indigo-600" />
                    <h2 className="text-base font-bold text-slate-900">
                      {meal.mealType.charAt(0) +
                        meal.mealType.slice(1).toLowerCase()}
                    </h2>
                  </div>
                  <span
                    className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                      meal.cutoffPassed
                        ? 'bg-slate-100 text-slate-700'
                        : 'bg-amber-50 text-amber-800'
                    }`}
                  >
                    {meal.cutoffPassed ? 'Finalized' : 'Accepting Opt-Outs'}
                  </span>
                </div>

                <div className="mt-4 flex items-baseline justify-between">
                  <div>
                    <p className="text-xs font-medium uppercase tracking-wider text-slate-400">
                      Plates to Cook
                    </p>
                    <p className="text-3xl font-extrabold text-indigo-700">
                      {meal.platesToCook}
                    </p>
                  </div>
                  <div className="text-right text-xs text-slate-600">
                    <p>Active Residents: {meal.totalActiveResidents}</p>
                    <p className="font-semibold text-amber-700">
                      Skipped: {meal.optedOutCount} ({meal.optOutPercentage}%)
                    </p>
                  </div>
                </div>

                <div className="mt-3 h-2 w-full overflow-hidden rounded-full bg-slate-100">
                  <div
                    className="h-full rounded-full bg-amber-500 transition-all"
                    style={{
                      width: `${Math.min(100, meal.optOutPercentage)}%`,
                    }}
                  />
                </div>

                <p className="mt-3 line-clamp-2 text-xs text-slate-600">
                  {meal.menuItems}
                </p>

                {meal.skippedTenants.length > 0 && (
                  <div className="mt-3 border-t border-slate-100 pt-2">
                    <button
                      type="button"
                      onClick={() =>
                        setExpandedMeal(isExpanded ? null : meal.mealType)
                      }
                      className="flex w-full items-center justify-between text-xs font-semibold text-slate-600 hover:text-slate-900"
                    >
                      <span className="inline-flex items-center gap-1">
                        <Users className="h-3.5 w-3.5" />
                        Skipped Residents ({meal.skippedTenants.length})
                      </span>
                      {isExpanded ? (
                        <ChevronUp className="h-3.5 w-3.5" />
                      ) : (
                        <ChevronDown className="h-3.5 w-3.5" />
                      )}
                    </button>
                    {isExpanded && (
                      <ul className="mt-2 space-y-1 text-xs text-slate-600">
                        {meal.skippedTenants.map((name) => (
                          <li key={name} className="rounded bg-slate-50 px-2 py-1">
                            {name}
                          </li>
                        ))}
                      </ul>
                    )}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}

      <section className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div className="border-b border-slate-200 px-6 py-4">
          <h2 className="text-base font-semibold text-slate-900">
            Weekly Menu Manager (Click any slot to edit)
          </h2>
        </div>
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wider text-slate-500">
              <tr>
                <th className="px-5 py-3">Day</th>
                {MEAL_TYPES.map((mealType) => (
                  <th key={mealType} className="px-5 py-3">
                    {mealType}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {DAYS_OF_WEEK.map((day) => (
                <tr key={day} className="hover:bg-slate-50/70">
                  <td className="px-5 py-3.5 font-semibold text-slate-900">
                    {formatDayLabel(day)}
                  </td>
                  {MEAL_TYPES.map((mealType) => {
                    const entry = menuLookup.get(`${day}-${mealType}`);
                    return (
                      <td key={mealType} className="px-5 py-3.5 align-top">
                        <button
                          type="button"
                          onClick={() => openEditSlotModal(day, mealType, entry)}
                          className="group w-full rounded-lg border border-transparent p-2 text-left transition-colors hover:border-indigo-200 hover:bg-indigo-50/40"
                        >
                          {entry ? (
                            <div className="space-y-1">
                              <div className="flex items-center justify-between gap-2">
                                <DietaryBadge tag={entry.dietaryTag} />
                                <Pencil className="h-3 w-3 text-slate-400 opacity-0 group-hover:opacity-100" />
                              </div>
                              <p className="text-xs text-slate-700">
                                {entry.items}
                              </p>
                            </div>
                          ) : (
                            <div className="flex items-center justify-between text-xs text-slate-400">
                              <span>+ Add menu</span>
                              <Pencil className="h-3 w-3 opacity-0 group-hover:opacity-100" />
                            </div>
                          )}
                        </button>
                      </td>
                    );
                  })}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      <Modal
        isOpen={Boolean(editingSlot)}
        onClose={() => !isSavingSlot && setEditingSlot(null)}
        title={
          editingSlot
            ? `Edit ${formatDayLabel(editingSlot.dayOfWeek)} ${editingSlot.mealType}`
            : 'Edit Menu Slot'
        }
        subtitle="Changes apply immediately to this property's weekly menu"
      >
        <form onSubmit={handleSaveSlot} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-slate-700">
              Menu Items
            </label>
            <textarea
              required
              rows={3}
              maxLength={500}
              value={editItems}
              onChange={(e) => setEditItems(e.target.value)}
              placeholder="e.g. Idli, Vada, Sambar & Coconut Chutney, Tea/Coffee"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Dietary Tag
              </label>
              <select
                value={editDietaryTag}
                onChange={(e) => setEditDietaryTag(e.target.value as DietaryTag)}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              >
                <option value="VEG">Veg</option>
                <option value="NON_VEG">Non-Veg</option>
                <option value="SPECIAL">Special</option>
              </select>
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Serving Window (Optional)
              </label>
              <input
                type="text"
                maxLength={50}
                value={editServingWindow}
                onChange={(e) => setEditServingWindow(e.target.value)}
                placeholder="e.g. 07:30 - 09:30"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              disabled={isSavingSlot}
              onClick={() => setEditingSlot(null)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSavingSlot}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            >
              {isSavingSlot ? 'Saving...' : 'Save Menu'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

export function MessPage() {
  const { isStaff } = useAuth();
  return isStaff ? <StaffMessView /> : <TenantMessView />;
}
