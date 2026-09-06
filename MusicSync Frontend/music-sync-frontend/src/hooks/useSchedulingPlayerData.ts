import { useState } from "react";
import { DayColor, DayColorDTO } from "@/types/SchedulingTypes";

// Manages the Player-View's in-memory scheduling sheet. Loading (MUSYNC-65)
// and saving (MUSYNC-66) are layered on in later changes; for now this
// holds just the day-colors slice so the calendar (MUSYNC-61) has
// somewhere to keep selections.
export function useSchedulingPlayerData(_campaignId: number) {
  const [dayColors, setDayColors] = useState<DayColorDTO[]>([]);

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

  return {
    dayColors,
    getDayColor,
    selectDayColor,
  };
}
