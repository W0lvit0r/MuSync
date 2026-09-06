// Shared 2-month (current + next) calendar grid, used by both the
// Player-View day-color calendar and the DM-View strike-out calendar —
// the same horizon the possible-dates endpoint searches over.

import { DAYS_OF_WEEK, DayOfWeek } from "@/types/SchedulingTypes";

export function toISODate(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

// Parsed as local-time components (not via `new Date(isoString)`, which
// parses as UTC midnight and can land on the wrong day in negative-UTC
// timezones) so this always agrees with toISODate's own local construction.
export function dayOfWeekOf(isoDate: string): DayOfWeek {
  const [year, month, day] = isoDate.split("-").map(Number);
  const jsDay = new Date(year, month - 1, day).getDay(); // 0=Sun..6=Sat
  return DAYS_OF_WEEK[(jsDay + 6) % 7]; // shift to 0=Mon..6=Sun
}

export interface CalendarMonthData {
  label: string;
  // Monday-first weeks; null cells pad out the first/last week.
  weeks: (Date | null)[][];
}

export function getTwoMonthCalendar(
  referenceDate: Date = new Date(),
): CalendarMonthData[] {
  return [0, 1].map((offset) =>
    buildMonth(
      new Date(referenceDate.getFullYear(), referenceDate.getMonth() + offset, 1),
    ),
  );
}

function buildMonth(firstOfMonth: Date): CalendarMonthData {
  const year = firstOfMonth.getFullYear();
  const month = firstOfMonth.getMonth();
  const daysInMonth = new Date(year, month + 1, 0).getDate();
  // getDay(): 0=Sun..6=Sat. Shift so 0=Mon..6=Sun to match the weekday
  // rules panel (MONDAY first).
  const leadingBlanks = (firstOfMonth.getDay() + 6) % 7;

  const cells: (Date | null)[] = [];
  for (let i = 0; i < leadingBlanks; i++) cells.push(null);
  for (let day = 1; day <= daysInMonth; day++) cells.push(new Date(year, month, day));
  while (cells.length % 7 !== 0) cells.push(null);

  const weeks: (Date | null)[][] = [];
  for (let i = 0; i < cells.length; i += 7) weeks.push(cells.slice(i, i + 7));

  return {
    label: firstOfMonth.toLocaleDateString("en-US", {
      month: "long",
      year: "numeric",
    }),
    weeks,
  };
}
