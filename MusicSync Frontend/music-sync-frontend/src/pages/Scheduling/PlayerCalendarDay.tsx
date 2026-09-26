import { useState } from "react";
import { DayColorCounts } from "@/hooks/useSchedulingDayColorCounts";
import { DayColor, DayOverrideDTO } from "@/types/SchedulingTypes";
import TimeSelect from "./TimeSelect";

const COLOR_ORDER: DayColor[] = ["GREEN", "YELLOW", "RED"];

// The 3 tally buttons are always filled with their color — the count
// inside is everyone's (including your own) pick for this date.
const BUTTON_FILL: Record<DayColor, string> = {
  GREEN: "bg-green-700 hover:bg-green-600",
  YELLOW: "bg-yellow-600 hover:bg-yellow-500",
  RED: "bg-red-800 hover:bg-red-700",
};

// The whole day box tints towards whichever color you've picked.
const SELECTED_BOX_STYLES: Record<DayColor, string> = {
  GREEN: "border-green-700 bg-green-950/50",
  YELLOW: "border-yellow-700 bg-yellow-950/50",
  RED: "border-red-800 bg-red-950/50",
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
  // How many players (including you) picked each color for this date.
  counts: DayColorCounts | undefined;
}

// A single Player-View calendar day: the date number on top, 3 always-
// colored GREEN/YELLOW/RED tally buttons showing how many players picked
// each (the whole box tints to your own pick), and — once opened via the
// small "Overwrite" button — the override start/end selects for this one
// date (MUSYNC-64). Leaving both override fields empty means "use the
// weekday rule"; setting only one is filled in from the weekday rule (or
// a wide-open default) at save time, so a lone start/end still works.
export default function PlayerCalendarDay({
  date,
  color,
  onSelectColor,
  override,
  onOverrideChange,
  struckOut,
  counts,
}: PlayerCalendarDayProps) {
  const hasOverride = override?.startTime != null || override?.endTime != null;
  const [manuallyOpened, setManuallyOpened] = useState(false);
  const showOverrideInputs = hasOverride || manuallyOpened;

  if (struckOut) {
    return (
      <div
        title="Struck out by the DM"
        className="flex min-h-[64px] flex-col items-center justify-center gap-1 border border-black bg-[#0B0B0B] p-1 opacity-40"
      >
        <span className="text-xs text-gray-600 line-through">
          {date.getDate()}
        </span>
      </div>
    );
  }

  return (
    <div
      className={`flex flex-col items-center gap-1 border p-1 transition ${
        color ? SELECTED_BOX_STYLES[color] : "border-black bg-[#0B0B0B]"
      }`}
    >
      <span className="text-xs text-gray-300">{date.getDate()}</span>

      <div className="flex w-full gap-0.5">
        {COLOR_ORDER.map((c) => (
          <button
            key={c}
            title={c}
            onClick={() => onSelectColor(c)}
            className={`flex-1 py-0.5 text-[10px] font-semibold text-white transition ${
              BUTTON_FILL[c]
            } ${color === c ? "ring-2 ring-inset ring-white" : "opacity-70 hover:opacity-100"}`}
          >
            {counts?.[c] ?? 0}
          </button>
        ))}
      </div>

      {showOverrideInputs ? (
        <div className="flex w-full items-center justify-center gap-0.5">
          <TimeSelect
            className="text-[9px]"
            value={override?.startTime ?? null}
            onChange={(startTime) => onOverrideChange({ startTime })}
          />
          <TimeSelect
            className="text-[9px]"
            value={override?.endTime ?? null}
            onChange={(endTime) => onOverrideChange({ endTime })}
            showOpenEnd
          />
        </div>
      ) : (
        <button
          onClick={() => setManuallyOpened(true)}
          title="Override this date's start/end time"
          className="w-full border border-[#2A2A2A] bg-[#151515] py-0.5 text-[9px] text-gray-500 transition hover:bg-[#1E1E1E] hover:text-gray-300"
        >
          Overwrite
        </button>
      )}
    </div>
  );
}
