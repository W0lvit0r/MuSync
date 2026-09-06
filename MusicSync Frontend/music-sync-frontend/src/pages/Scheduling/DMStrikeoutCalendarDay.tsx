interface DMStrikeoutCalendarDayProps {
  date: Date;
  struckOut: boolean;
  onToggle: () => void;
}

// A single DM-View calendar day: click to toggle a strike-out on/off,
// with a clear visual indicator for struck-out days (MUSYNC-69).
export default function DMStrikeoutCalendarDay({
  date,
  struckOut,
  onToggle,
}: DMStrikeoutCalendarDayProps) {
  return (
    <button
      onClick={onToggle}
      title={struckOut ? "Struck out — click to un-strike" : "Click to strike out"}
      className={`flex h-10 w-full flex-col items-center justify-center border transition ${
        struckOut
          ? "border-red-800 bg-red-950/60 text-red-400"
          : "border-black bg-[#0B0B0B] text-gray-400 hover:bg-[#151515]"
      }`}
    >
      <span className={`text-xs ${struckOut ? "line-through" : ""}`}>
        {date.getDate()}
      </span>
    </button>
  );
}
