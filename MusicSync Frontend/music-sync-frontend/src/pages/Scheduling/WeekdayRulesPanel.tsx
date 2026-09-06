import { useState } from "react";
import {
  DAY_OF_WEEK_LABELS,
  DayOfWeek,
  WeekdayRuleDTO,
} from "@/types/SchedulingTypes";
import WeekdayRuleRow from "./WeekdayRuleRow";

type WeekdayRulePatch = Partial<
  Pick<WeekdayRuleDTO, "startTime" | "endTime" | "allDay">
>;

interface WeekdayRulesPanelProps {
  rules: WeekdayRuleDTO[];
  onChange: (day: DayOfWeek, patch: WeekdayRulePatch) => void;
}

// Mon-Fri only, per the "All Weekdays the same" checkbox — Saturday and
// Sunday keep their own rows regardless, since they're commonly
// different from the rest of the week.
const WEEKDAYS: DayOfWeek[] = [
  "MONDAY",
  "TUESDAY",
  "WEDNESDAY",
  "THURSDAY",
  "FRIDAY",
];
const WEEKEND_DAYS: DayOfWeek[] = ["SATURDAY", "SUNDAY"];

// Panel listing MONDAY through SUNDAY, each with a "Start possible from"
// time, a "Session-End until" time, and an All-Day checkbox that
// disables both times for that weekday (MUSYNC-63). A weekday with no
// saved rule yet renders blank, per the contract.
//
// "All Weekdays the same" collapses Monday-Friday into one merged row;
// this is purely a FE convenience — toggling it (or editing the merged
// row) just fans the same patch out to all 5 weekday entries, so the BE
// still sees 5 ordinary, independent WeekdayRule rows.
export default function WeekdayRulesPanel({
  rules,
  onChange,
}: WeekdayRulesPanelProps) {
  const [groupWeekdays, setGroupWeekdays] = useState(false);

  function handleGroupedChange(patch: WeekdayRulePatch) {
    for (const day of WEEKDAYS) onChange(day, patch);
  }

  const mondayRule = rules.find((r) => r.dayOfWeek === "MONDAY");

  return (
    <div className="flex w-full flex-col gap-2 border border-[#1E1E1E] bg-[#111111] p-4">
      <div className="mb-1 flex items-center justify-between">
        <p className="text-sm tracking-wide text-gray-400">Weekday rules</p>
        <label className="flex items-center gap-1.5 text-xs text-gray-500">
          <input
            type="checkbox"
            checked={groupWeekdays}
            onChange={(e) => setGroupWeekdays(e.target.checked)}
          />
          All Weekdays the same
        </label>
      </div>

      {groupWeekdays ? (
        <WeekdayRuleRow
          label="Weekdays (Mon–Fri)"
          rule={mondayRule}
          onChange={handleGroupedChange}
        />
      ) : (
        WEEKDAYS.map((day) => (
          <WeekdayRuleRow
            key={day}
            label={DAY_OF_WEEK_LABELS[day]}
            rule={rules.find((r) => r.dayOfWeek === day)}
            onChange={(patch) => onChange(day, patch)}
          />
        ))
      )}

      {WEEKEND_DAYS.map((day) => (
        <WeekdayRuleRow
          key={day}
          label={DAY_OF_WEEK_LABELS[day]}
          rule={rules.find((r) => r.dayOfWeek === day)}
          onChange={(patch) => onChange(day, patch)}
        />
      ))}
    </div>
  );
}
