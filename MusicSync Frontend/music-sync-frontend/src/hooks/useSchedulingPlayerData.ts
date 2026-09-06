import { useState } from "react";
import {
  DayColor,
  DayColorDTO,
  DayOfWeek,
  DayOverrideDTO,
  WeekdayRuleDTO,
} from "@/types/SchedulingTypes";

type DayOverridePatch = Partial<Pick<DayOverrideDTO, "startTime" | "endTime">>;

type WeekdayRulePatch = Partial<
  Pick<WeekdayRuleDTO, "startTime" | "endTime" | "allDay">
>;

// Manages the Player-View's in-memory scheduling sheet. Loading (MUSYNC-65)
// and saving (MUSYNC-66) are layered on in later changes; for now this
// holds the day-colors and weekday-rules slices so the calendar
// (MUSYNC-61) and weekday-rules panel (MUSYNC-63) have somewhere to keep
// their state.
export function useSchedulingPlayerData(_campaignId: number) {
  const [dayColors, setDayColors] = useState<DayColorDTO[]>([]);
  const [weekdayRules, setWeekdayRules] = useState<WeekdayRuleDTO[]>([]);
  const [dayOverrides, setDayOverrides] = useState<DayOverrideDTO[]>([]);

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

  return {
    dayColors,
    getDayColor,
    selectDayColor,
    weekdayRules,
    updateWeekdayRule,
    dayOverrides,
    getDayOverride,
    updateDayOverride,
  };
}
