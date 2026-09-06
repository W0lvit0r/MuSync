import { DayColorCounts } from "@/hooks/useSchedulingDayColorCounts";
import { DayColor } from "@/types/SchedulingTypes";

const COLOR_ORDER: DayColor[] = ["GREEN", "YELLOW", "RED"];

const BUTTON_FILL: Record<DayColor, string> = {
  GREEN: "bg-green-700",
  YELLOW: "bg-yellow-600",
  RED: "bg-red-800",
};

// The whole box tints to the worst color among the considered players'
// votes for that date (red beats yellow beats green).
const WORST_BOX_STYLES: Record<DayColor, string> = {
  GREEN: "border-green-700 bg-green-950/50",
  YELLOW: "border-yellow-700 bg-yellow-950/50",
  RED: "border-red-800 bg-red-950/50",
};

interface DMStrikeoutCalendarDayProps {
  date: Date;
  struckOut: boolean;
  onToggle: () => void;
  // GREEN/YELLOW/RED tally among the currently-considered players
  // (right-side checklist), undefined while still loading.
  counts: DayColorCounts | undefined;
  // Worst color among the considered players for this date, or null when
  // there are no considered players (renders neutral).
  worst: DayColor | null;
}

// A single DM-View calendar day: the whole box is the strike-out toggle
// (MUSYNC-69) — the date is a plain label, not a nested button. On
// non-struck-out days, the box tints to the considered players' worst
// color for that date, and shows the GREEN/YELLOW/RED tally.
export default function DMStrikeoutCalendarDay({
  date,
  struckOut,
  onToggle,
  counts,
  worst,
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
    <button
      onClick={onToggle}
      title="Click to strike out this day"
      className={`flex min-h-[64px] w-full flex-col items-center gap-1 border p-1 transition hover:border-gray-500 ${
        worst ? WORST_BOX_STYLES[worst] : "border-black bg-[#0B0B0B]"
      }`}
    >
      <span className="text-xs text-gray-300">{date.getDate()}</span>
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
    </button>
  );
}
