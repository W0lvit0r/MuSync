import { CalendarMonthData } from "@/utils/schedulingCalendar";

interface MonthSwitcherProps {
  months: CalendarMonthData[];
  activeIndex: number;
  onChange: (index: number) => void;
}

// Header bar for a single-month-at-a-time calendar: a label plus
// left/right arrows. Arrows disable at the ends of the fixed 2-month
// horizon (current + next) the BE actually has data for — there's
// nothing to show beyond it.
export default function MonthSwitcher({
  months,
  activeIndex,
  onChange,
}: MonthSwitcherProps) {
  const canGoPrev = activeIndex > 0;
  const canGoNext = activeIndex < months.length - 1;

  return (
    <div className="mb-3 flex items-center justify-center gap-4">
      <button
        onClick={() => canGoPrev && onChange(activeIndex - 1)}
        disabled={!canGoPrev}
        aria-label="Previous month"
        className="border border-[#2A2A2A] bg-[#151515] px-2 py-0.5 text-gray-300 transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-30"
      >
        ‹
      </button>
      <p className="w-40 text-center text-sm tracking-wide text-gray-300">
        {months[activeIndex]?.label}
      </p>
      <button
        onClick={() => canGoNext && onChange(activeIndex + 1)}
        disabled={!canGoNext}
        aria-label="Next month"
        className="border border-[#2A2A2A] bg-[#151515] px-2 py-0.5 text-gray-300 transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-30"
      >
        ›
      </button>
    </div>
  );
}
