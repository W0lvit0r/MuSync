import {
  HOUR_OPTIONS,
  MINUTE_OPTIONS,
  formatTime,
  parseTime,
} from "@/utils/schedulingTime";

interface TimeSelectProps {
  value: string | null; // "HH:mm:ss" or null
  onChange: (value: string | null) => void;
  disabled?: boolean;
  className?: string;
}

// Hour + minute dropdowns instead of a native <input type="time"> —
// minutes are restricted to :00/:15/:30/:45, nobody needs a 22:11
// cut-off. Clearing either side back to "--" clears the whole value.
export default function TimeSelect({
  value,
  onChange,
  disabled,
  className,
}: TimeSelectProps) {
  const { hour, minute } = parseTime(value);

  return (
    <div className={`flex items-center gap-0.5 ${className ?? ""}`}>
      <select
        disabled={disabled}
        value={hour}
        onChange={(e) => onChange(formatTime(e.target.value, minute || "00"))}
        className="min-w-0 border border-[#2A2A2A] bg-[#0B0B0B] text-[#EDEDED] disabled:opacity-40"
      >
        <option value="">--</option>
        {HOUR_OPTIONS.map((h) => (
          <option key={h} value={h}>
            {h}
          </option>
        ))}
      </select>
      <span className="text-gray-500">:</span>
      <select
        disabled={disabled}
        value={minute}
        onChange={(e) => onChange(formatTime(hour || "00", e.target.value))}
        className="min-w-0 border border-[#2A2A2A] bg-[#0B0B0B] text-[#EDEDED] disabled:opacity-40"
      >
        <option value="">--</option>
        {MINUTE_OPTIONS.map((m) => (
          <option key={m} value={m}>
            {m}
          </option>
        ))}
      </select>
    </div>
  );
}
