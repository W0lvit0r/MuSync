import { DayColor, DayOverrideDTO } from "@/types/SchedulingTypes";
import { fromTimeInputValue, toTimeInputValue } from "@/utils/schedulingTime";

const COLOR_ORDER: DayColor[] = ["GREEN", "YELLOW", "RED"];

const COLOR_STYLES: Record<DayColor, string> = {
  GREEN: "border-green-700 bg-green-900/60 text-green-300",
  YELLOW: "border-yellow-700 bg-yellow-900/60 text-yellow-300",
  RED: "border-red-700 bg-red-900/60 text-red-300",
};

type DayOverridePatch = Partial<Pick<DayOverrideDTO, "startTime" | "endTime">>;

interface PlayerCalendarDayProps {
  date: Date;
  color: DayColor | null;
  onSelectColor: (color: DayColor) => void;
  override: DayOverrideDTO | undefined;
  onOverrideChange: (patch: DayOverridePatch) => void;
  // Struck out by the DM — greyed out, no color/override selection
  // possible (MUSYNC-62).
  struckOut: boolean;
}

// A single Player-View calendar day: the date number, 3 small
// GREEN/YELLOW/RED swatches to set that day's availability, and two
// time inputs to override the weekday rule's start/end for this one date
// (MUSYNC-64). Leaving both override fields empty means "use the
// weekday rule".
export default function PlayerCalendarDay({
  date,
  color,
  onSelectColor,
  override,
  onOverrideChange,
  struckOut,
}: PlayerCalendarDayProps) {
  if (struckOut) {
    return (
      <div
        title="Struck out by the DM"
        className="flex flex-col items-center justify-center gap-1 border border-black bg-[#0B0B0B] p-1 opacity-40"
      >
        <span className="text-xs text-gray-600 line-through">
          {date.getDate()}
        </span>
      </div>
    );
  }

  return (
    <div className="flex flex-col items-center justify-center gap-1 border border-black bg-[#0B0B0B] p-1">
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
      <div className="flex flex-col gap-0.5">
        <input
          type="time"
          title="Override start time for this date"
          value={toTimeInputValue(override?.startTime ?? null)}
          onChange={(e) =>
            onOverrideChange({ startTime: fromTimeInputValue(e.target.value) })
          }
          className="w-full border border-[#2A2A2A] bg-[#151515] px-0.5 py-0 text-[9px] text-gray-300"
        />
        <input
          type="time"
          title="Override end time for this date"
          value={toTimeInputValue(override?.endTime ?? null)}
          onChange={(e) =>
            onOverrideChange({ endTime: fromTimeInputValue(e.target.value) })
          }
          className="w-full border border-[#2A2A2A] bg-[#151515] px-0.5 py-0 text-[9px] text-gray-300"
        />
      </div>
    </div>
  );
}
