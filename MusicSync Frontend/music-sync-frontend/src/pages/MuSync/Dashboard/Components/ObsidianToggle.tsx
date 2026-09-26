interface ObsidianToggleProps {
  checked: boolean;
  onChange: (value: boolean) => void;
  label: string;
  description?: string;
  disabled?: boolean;
}

export function ObsidianToggle({
  checked,
  onChange,
  label,
  description,
  disabled = false,
}: ObsidianToggleProps) {
  return (
    <div
      className={`flex items-start justify-between gap-6 border border-black bg-[#151515] p-4 shadow-[inset_0_1px_0_rgba(255,255,255,0.05),inset_0_-2px_0_rgba(0,0,0,0.7)] ${disabled ? "cursor-not-allowed opacity-50" : ""}`}
    >
      {/* Text */}
      <div>
        <div className="text-sm tracking-wide text-[#EDEDED]">{label}</div>
        {description && (
          <div className="mt-1 max-w-md text-xs text-gray-500">
            {description}
          </div>
        )}
      </div>

      {/* Toggle */}
      <button
        disabled={disabled}
        onClick={() => onChange(!checked)}
        className={`relative h-6 w-11 flex-shrink-0 border border-black transition-colors duration-150 ${checked ? "bg-[#1E1E1E]" : "bg-[#0B0B0B]"} shadow-[inset_0_1px_0_rgba(255,255,255,0.08),inset_0_-2px_0_rgba(0,0,0,0.8)]`}
      >
        <span
          className={`absolute left-[2px] top-[2px] h-4 w-4 border border-black bg-[#EDEDED] shadow-[0_1px_2px_rgba(0,0,0,0.8)] transition-transform duration-150 ${checked ? "translate-x-5" : ""} `}
        />
      </button>
    </div>
  );
}
