import { DayColorCounts } from "@/hooks/useSchedulingDayColorCounts";
import { DayColor } from "@/types/SchedulingTypes";

const COLOR_ORDER: DayColor[] = ["GREEN", "YELLOW", "RED"];

const BUTTON_FILL: Record<DayColor, string> = {
  GREEN: "bg-green-700",
  YELLOW: "bg-yellow-600",
  RED: "bg-red-800",
};

interface DMStrikeoutCalendarDayProps {
  date: Date;
  struckOut: boolean;
  onToggle: () => void;
  // GREEN/YELLOW/RED tally among the currently-considered players
  // (right-side checklist), undefined while still loading.
  counts: DayColorCounts | undefined;
}

// A single DM-View calendar day: click the date to toggle a strike-out
// on/off (MUSYNC-69), with a clear visual indicator for struck-out days.
// On non-struck-out days, shows how many considered players picked each
// color that day.
export default function DMStrikeoutCalendarDay({
  date,
  struckOut,
  onToggle,
  counts,
}: DMStrikeoutCalendarDayProps) {
  if (struckOut) {
    return (
      <button
        onClick={onToggle}
        title="Struck out — click to un-strike"
        className="flex min-h-[64px] w-full flex-col items-center justify-center border border-red-800 bg-red-950/60 text-red-400 transition"
      >
        <span className="text-xs line-through">{date.getDate()}</span>
      </button>
    );
  }

  return (
    <div className="flex min-h-[64px] flex-col items-center justify-center gap-1 border border-black bg-[#0B0B0B] p-1">
      <button
        onClick={onToggle}
        title="Click to strike out"
        className="text-xs text-gray-400 transition hover:text-red-400"
      >
        {date.getDate()}
      </button>
      <div className="flex w-full gap-0.5">
        {COLOR_ORDER.map((c) => (
          <div
            key={c}
            className={`flex-1 py-0.5 text-center text-[10px] font-semibold text-white ${BUTTON_FILL[c]}`}
          >
            {counts?.[c] ?? 0}
          </div>
        ))}
      </div>
    </div>
  );
}
