import { DayColor } from "@/types/SchedulingTypes";

const COLOR_ORDER: DayColor[] = ["GREEN", "YELLOW", "RED"];

const COLOR_STYLES: Record<DayColor, string> = {
  GREEN: "border-green-700 bg-green-900/60 text-green-300",
  YELLOW: "border-yellow-700 bg-yellow-900/60 text-yellow-300",
  RED: "border-red-700 bg-red-900/60 text-red-300",
};

interface PlayerCalendarDayProps {
  date: Date;
  color: DayColor | null;
  onSelectColor: (color: DayColor) => void;
}

// A single Player-View calendar day: the date number plus 3 small
// GREEN/YELLOW/RED swatches to set that day's availability.
export default function PlayerCalendarDay({
  date,
  color,
  onSelectColor,
}: PlayerCalendarDayProps) {
  return (
    <div className="flex h-16 flex-col items-center justify-center gap-1 border border-black bg-[#0B0B0B] p-1">
      <span className="text-xs text-gray-400">{date.getDate()}</span>
      <div className="flex gap-0.5">
        {COLOR_ORDER.map((c) => (
          <button
            key={c}
            title={c}
            onClick={() => onSelectColor(c)}
            className={`h-3.5 w-3.5 border transition ${
              color === c
                ? COLOR_STYLES[c]
                : "border-[#2A2A2A] bg-[#151515] hover:bg-[#1E1E1E]"
            }`}
          />
        ))}
      </div>
    </div>
  );
}
