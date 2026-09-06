import { useCallback, useEffect, useState } from "react";
import {
  getSchedulingSheet,
  saveSchedulingSheet,
} from "@/services/schedulingService";
import {
  DayColor,
  DayColorDTO,
  DayOfWeek,
  DayOverrideDTO,
  WeekdayRuleDTO,
} from "@/types/SchedulingTypes";
import { dayOfWeekOf } from "@/utils/schedulingCalendar";
import { loadAuthData } from "@/utils/storage";

// A day override needs both start and end, or neither (400 otherwise —
// see SchedulingService.validateDayOverrides on the BE). The FE lets a
// player fill in just one side for convenience; this fills the other
// side in before it's sent, preferring that weekday's own rule (if it
// still leaves start < end) and otherwise falling back to a wide-open
// default.
function fillPartialOverride(
  override: DayOverrideDTO,
  weekdayRules: WeekdayRuleDTO[],
): DayOverrideDTO {
  const bothSet = override.startTime !== null && override.endTime !== null;
  const bothEmpty = override.startTime === null && override.endTime === null;
  if (bothSet || bothEmpty) return override;

  const rule = weekdayRules.find(
    (r) => r.dayOfWeek === dayOfWeekOf(override.date),
  );
  const ruleStart = rule && !rule.allDay ? rule.startTime : null;
  const ruleEnd = rule && !rule.allDay ? rule.endTime : null;

  if (override.startTime === null) {
    const candidate = ruleStart && ruleStart < override.endTime! ? ruleStart : "00:00:00";
    return { ...override, startTime: candidate };
  }
  const candidate = ruleEnd && ruleEnd > override.startTime! ? ruleEnd : "23:59:00";
  return { ...override, endTime: candidate };
}

type DayOverridePatch = Partial<Pick<DayOverrideDTO, "startTime" | "endTime">>;

type WeekdayRulePatch = Partial<
  Pick<WeekdayRuleDTO, "startTime" | "endTime" | "allDay">
>;

// Manages the Player-View's scheduling sheet: loads and pre-fills it on
// mount (MUSYNC-65), keeps the 3 slices (day colors, weekday rules,
// day overrides) in memory for the calendar (MUSYNC-61/64) and the
// weekday-rules panel (MUSYNC-63) to read/write, and saves it back
// (MUSYNC-66).
export function useSchedulingPlayerData(campaignId: number) {
  const [userId, setUserId] = useState<number | null>(null);
  const [dayColors, setDayColors] = useState<DayColorDTO[]>([]);
  const [weekdayRules, setWeekdayRules] = useState<WeekdayRuleDTO[]>([]);
  const [dayOverrides, setDayOverrides] = useState<DayOverrideDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [saveSuccess, setSaveSuccess] = useState(false);

  useEffect(() => {
    if (Number.isNaN(campaignId)) {
      setError("Invalid campaign.");
      setLoading(false);
      return;
    }

    let cancelled = false;

    async function init() {
      const auth = await loadAuthData();
      if (cancelled) return;
      if (!auth) {
        setError("Not logged in.");
        setLoading(false);
        return;
      }
      setUserId(auth.id);
      try {
        // 200 OK always, even with nothing saved yet — each list is
        // sparse, so an empty array here just means "nothing set yet".
        const sheet = await getSchedulingSheet(campaignId, auth.id);
        if (!cancelled) {
          setDayColors(sheet.dayColors);
          setWeekdayRules(sheet.weekdayRules);
          setDayOverrides(sheet.dayOverrides);
        }
      } catch (err) {
        console.error("Failed to load scheduling sheet:", err);
        if (!cancelled) setError("Failed to load scheduling sheet.");
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    init();

    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  function selectDayColor(date: string, color: DayColor) {
    setDayColors((prev) => {
      const existing = prev.find((entry) => entry.date === date);
      if (existing) {
        return prev.map((entry) =>
          entry.date === date ? { ...entry, color } : entry,
        );
      }
      return [...prev, { date, color }];
    });
  }

  function getDayColor(date: string): DayColor | null {
    return dayColors.find((entry) => entry.date === date)?.color ?? null;
  }

  function updateWeekdayRule(day: DayOfWeek, patch: WeekdayRulePatch) {
    setWeekdayRules((prev) => {
      const existing = prev.find((rule) => rule.dayOfWeek === day);
      if (existing) {
        return prev.map((rule) =>
          rule.dayOfWeek === day ? { ...rule, ...patch } : rule,
        );
      }
      return [
        ...prev,
        {
          dayOfWeek: day,
          startTime: null,
          endTime: null,
          allDay: false,
          ...patch,
        },
      ];
    });
  }

  // Per-day override: overwrites the weekday rule's start/end for that one
  // date. Leaving both fields empty ({startTime: null, endTime: null})
  // reverts the date back to the weekday rule once saved, so this always
  // upserts the entry rather than removing it — the null/null state is
  // itself the "use the weekday rule" signal the BE expects.
  function updateDayOverride(date: string, patch: DayOverridePatch) {
    setDayOverrides((prev) => {
      const existing = prev.find((entry) => entry.date === date);
      if (existing) {
        return prev.map((entry) =>
          entry.date === date ? { ...entry, ...patch } : entry,
        );
      }
      return [...prev, { date, startTime: null, endTime: null, ...patch }];
    });
  }

  function getDayOverride(date: string): DayOverrideDTO | undefined {
    return dayOverrides.find((entry) => entry.date === date);
  }

  // Sends the form's full current state for all 3 lists every time — per
  // the contract there's no need to diff, the SAVE button just resends
  // everything. On success, resyncs from the server's authoritative,
  // refreshed sheet; on failure, the user's in-progress changes are left
  // untouched so nothing is lost.
  const save = useCallback(async () => {
    if (userId === null) return;
    setSaving(true);
    setSaveError(null);
    setSaveSuccess(false);
    try {
      const refreshed = await saveSchedulingSheet(campaignId, userId, {
        dayColors,
        weekdayRules,
        dayOverrides: dayOverrides.map((o) =>
          fillPartialOverride(o, weekdayRules),
        ),
      });
      setDayColors(refreshed.dayColors);
      setWeekdayRules(refreshed.weekdayRules);
      setDayOverrides(refreshed.dayOverrides);
      setSaveSuccess(true);
    } catch (err) {
      console.error("Failed to save scheduling sheet:", err);
      setSaveError(
        "Failed to save. Your changes have not been lost — try again.",
      );
    } finally {
      setSaving(false);
    }
  }, [campaignId, userId, dayColors, weekdayRules, dayOverrides]);

  return {
    userId,
    loading,
    error,
    dayColors,
    getDayColor,
    selectDayColor,
    weekdayRules,
    updateWeekdayRule,
    dayOverrides,
    getDayOverride,
    updateDayOverride,
    saving,
    saveError,
    saveSuccess,
    save,
  };
}
