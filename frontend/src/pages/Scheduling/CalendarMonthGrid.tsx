import { ReactNode } from "react";
import { CalendarMonthData, toISODate } from "@/utils/schedulingCalendar";

const WEEKDAY_HEADERS = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];

interface CalendarMonthGridProps {
  month: CalendarMonthData;
  renderDay: (date: Date) => ReactNode;
}

// Presentational month grid shared by the Player-View day-color calendar
// and the DM-View strike-out calendar — only the day-cell content differs.
export default function CalendarMonthGrid({
  month,
  renderDay,
}: CalendarMonthGridProps) {
  return (
    <div className="border border-[#1E1E1E] bg-[#111111] p-3">
      <p className="mb-2 text-center text-sm tracking-wide text-gray-400">
        {month.label}
      </p>
      <div className="grid grid-cols-7 gap-1 text-center text-[10px] text-gray-600">
        {WEEKDAY_HEADERS.map((label) => (
          <div key={label}>{label}</div>
        ))}
      </div>
      <div className="mt-1 grid grid-cols-7 gap-1">
        {month.weeks.flatMap((week, weekIndex) =>
          week.map((date, dayIndex) => (
            <div key={date ? toISODate(date) : `blank-${weekIndex}-${dayIndex}`}>
              {date ? renderDay(date) : null}
            </div>
          )),
        )}
      </div>
    </div>
  );
}
