// Mirrors the Scheduling API contract (docs/contracts/scheduling-api.md in
// the backend repo) for epic MUSYNC-51.

export type DayColor = "GREEN" | "YELLOW" | "RED";

export type DayOfWeek =
  | "MONDAY"
  | "TUESDAY"
  | "WEDNESDAY"
  | "THURSDAY"
  | "FRIDAY"
  | "SATURDAY"
  | "SUNDAY";

// Order matches java.time.DayOfWeek and the weekday-rules panel layout.
export const DAYS_OF_WEEK: DayOfWeek[] = [
  "MONDAY",
  "TUESDAY",
  "WEDNESDAY",
  "THURSDAY",
  "FRIDAY",
  "SATURDAY",
  "SUNDAY",
];

export const DAY_OF_WEEK_LABELS: Record<DayOfWeek, string> = {
  MONDAY: "Monday",
  TUESDAY: "Tuesday",
  WEDNESDAY: "Wednesday",
  THURSDAY: "Thursday",
  FRIDAY: "Friday",
  SATURDAY: "Saturday",
  SUNDAY: "Sunday",
};

export interface DayColorDTO {
  date: string; // ISO-8601, e.g. "2026-09-07"
  color: DayColor;
}

export interface WeekdayRuleDTO {
  dayOfWeek: DayOfWeek;
  // Both null when allDay is true — the server ignores/clears any times
  // sent alongside allDay: true.
  startTime: string | null; // "HH:mm:ss"
  endTime: string | null;
  allDay: boolean;
}

export interface DayOverrideDTO {
  date: string;
  // Both null clears the override, reverting that date to the weekday
  // rule. Sending only one is a 400 — always send both or neither.
  startTime: string | null;
  endTime: string | null;
}

export interface SchedulingSheetDTO {
  dayColors: DayColorDTO[];
  weekdayRules: WeekdayRuleDTO[];
  dayOverrides: DayOverrideDTO[];
}

// Same 3-list shape as SchedulingSheetDTO; the SAVE button always sends
// the form's full current state for all 3 lists (per the contract, no
// need to diff), so all fields are effectively required from the FE side.
export type UpsertSchedulingSheetRequestDTO = SchedulingSheetDTO;

export interface PossibleDateDTO {
  date: string;
  startTime: string | null;
  endTime: string | null;
  allDay: boolean;
}
