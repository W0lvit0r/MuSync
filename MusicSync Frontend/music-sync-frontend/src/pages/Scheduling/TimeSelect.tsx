import {
  HOUR_OPTIONS,
  MINUTE_OPTIONS,
  OPEN_END_TIME,
  formatTime,
  parseTime,
} from "@/utils/schedulingTime";

const OPEN_END_OPTION = "OPEN_END";

interface TimeSelectProps {
  value: string | null; // "HH:mm:ss" or null
  onChange: (value: string | null) => void;
  disabled?: boolean;
  className?: string;
  // Adds an "OP" / "EN" pair to the hour/minute dropdowns — reads as
  // "OP:EN" across the existing colon separator. For a day override's
  // end time: shorthand for "runs until whenever" (23:59). Picking
  // either side (hour="OP" or minute="EN") sets the other to match.
  showOpenEnd?: boolean;
}

// Hour + minute dropdowns instead of a native <input type="time"> —
// minutes are restricted to :00/:15/:30/:45, nobody needs a 22:11
// cut-off. Clearing either side back to "--" clears the whole value.
export default function TimeSelect({
  value,
  onChange,
  disabled,
  className,
  showOpenEnd,
}: TimeSelectProps) {
  const openEnd = Boolean(showOpenEnd) && value === OPEN_END_TIME;
  const { hour, minute } = parseTime(value);

  function handleHourChange(newHour: string) {
    if (newHour === OPEN_END_OPTION) {
      onChange(OPEN_END_TIME);
      return;
    }
    onChange(formatTime(newHour, openEnd ? "00" : minute || "00"));
  }

  function handleMinuteChange(newMinute: string) {
    if (newMinute === OPEN_END_OPTION) {
      onChange(OPEN_END_TIME);
      return;
    }
    onChange(formatTime(openEnd ? "00" : hour || "00", newMinute));
  }

  // appearance-none + a fixed narrow width: a default <select> reserves
  // ~40-50px for its native dropdown arrow regardless of content, which
  // is enough on its own to blow past a compact calendar cell and
  // overflow into the next one.
  const selectClass =
    "w-7 shrink-0 appearance-none border border-[#2A2A2A] bg-[#0B0B0B] px-0 py-0 text-center text-[10px] text-[#EDEDED] disabled:opacity-40";

  return (
    <div className={`flex shrink-0 items-center gap-px ${className ?? ""}`}>
      <select
        disabled={disabled}
        value={openEnd ? OPEN_END_OPTION : hour}
        onChange={(e) => handleHourChange(e.target.value)}
        className={selectClass}
      >
        <option value="">--</option>
        {showOpenEnd && <option value={OPEN_END_OPTION}>OP</option>}
        {HOUR_OPTIONS.map((h) => (
          <option key={h} value={h}>
            {h}
          </option>
        ))}
      </select>
      <span className="text-gray-500">:</span>
      <select
        disabled={disabled}
        value={openEnd ? OPEN_END_OPTION : minute}
        onChange={(e) => handleMinuteChange(e.target.value)}
        className={selectClass}
      >
        <option value="">--</option>
        {showOpenEnd && <option value={OPEN_END_OPTION}>EN</option>}
        {MINUTE_OPTIONS.map((m) => (
          <option key={m} value={m}>
            {m}
          </option>
        ))}
      </select>
    </div>
  );
}
