import {
  DAY_OF_WEEK_LABELS,
  DAYS_OF_WEEK,
  DayOfWeek,
  WeekdayRuleDTO,
} from "@/types/SchedulingTypes";
import { fromTimeInputValue, toTimeInputValue } from "@/utils/schedulingTime";

type WeekdayRulePatch = Partial<
  Pick<WeekdayRuleDTO, "startTime" | "endTime" | "allDay">
>;

interface WeekdayRulesPanelProps {
  rules: WeekdayRuleDTO[];
  onChange: (day: DayOfWeek, patch: WeekdayRulePatch) => void;
}

// Right-side panel: one row per weekday with a start-time input, an
// end-time input, and an All-Day checkbox that disables both times for
// that weekday (MUSYNC-63). A weekday with no saved rule yet renders
// blank, per the contract.
export default function WeekdayRulesPanel({
  rules,
  onChange,
}: WeekdayRulesPanelProps) {
  return (
    <div className="flex w-full max-w-sm flex-col gap-2 border border-[#1E1E1E] bg-[#111111] p-4">
      <p className="mb-1 text-sm tracking-wide text-gray-400">Weekday rules</p>
      {DAYS_OF_WEEK.map((day) => {
        const rule = rules.find((r) => r.dayOfWeek === day);
        const allDay = rule?.allDay ?? false;

        return (
          <div
            key={day}
            className="flex flex-col gap-1.5 border-b border-[#1E1E1E] py-2 last:border-b-0"
          >
            <span className="text-xs tracking-wide text-gray-500">
              {DAY_OF_WEEK_LABELS[day]}
            </span>
            <div className="flex flex-wrap items-center gap-3 text-xs text-gray-400">
              <label className="flex items-center gap-1.5">
                Start possible from:
                <input
                  type="time"
                  disabled={allDay}
                  value={toTimeInputValue(rule?.startTime ?? null)}
                  onChange={(e) =>
                    onChange(day, {
                      startTime: fromTimeInputValue(e.target.value),
                    })
                  }
                  className="border border-[#2A2A2A] bg-[#0B0B0B] px-1.5 py-0.5 text-[#EDEDED] disabled:opacity-40"
                />
              </label>
              <label className="flex items-center gap-1.5">
                Session-End until:
                <input
                  type="time"
                  disabled={allDay}
                  value={toTimeInputValue(rule?.endTime ?? null)}
                  onChange={(e) =>
                    onChange(day, {
                      endTime: fromTimeInputValue(e.target.value),
                    })
                  }
                  className="border border-[#2A2A2A] bg-[#0B0B0B] px-1.5 py-0.5 text-[#EDEDED] disabled:opacity-40"
                />
              </label>
              <label className="flex items-center gap-1.5">
                All-Day:
                <input
                  type="checkbox"
                  checked={allDay}
                  onChange={(e) =>
                    onChange(day, { allDay: e.target.checked })
                  }
                />
              </label>
            </div>
          </div>
        );
      })}
    </div>
  );
}
