import { WeekdayRuleDTO } from "@/types/SchedulingTypes";
import { OPEN_END_TIME } from "@/utils/schedulingTime";
import TimeSelect from "./TimeSelect";

type WeekdayRulePatch = Partial<
  Pick<WeekdayRuleDTO, "startTime" | "endTime" | "allDay">
>;

interface WeekdayRuleRowProps {
  label: string;
  rule: WeekdayRuleDTO | undefined;
  onChange: (patch: WeekdayRulePatch) => void;
}

// One row of the weekday-rules panel: a label, start/end time selects,
// an "Open End" checkbox (session runs until whenever — sends 23:59 to
// the BE, which has no concept of an open-ended end time), and an
// All-Day checkbox that disables everything else. Shared by the
// individual per-weekday rows and the merged "Weekdays (Mon–Fri)" row.
export default function WeekdayRuleRow({
  label,
  rule,
  onChange,
}: WeekdayRuleRowProps) {
  const allDay = rule?.allDay ?? false;
  const openEnd = !allDay && rule?.endTime === OPEN_END_TIME;

  return (
    <div className="flex flex-col gap-1.5 border-b border-[#1E1E1E] py-2 last:border-b-0">
      <span className="text-xs tracking-wide text-gray-500">{label}</span>
      <div className="flex flex-wrap items-center gap-3 text-xs text-gray-400">
        <label className="flex items-center gap-1.5">
          Start possible from:
          <TimeSelect
            disabled={allDay}
            value={rule?.startTime ?? null}
            onChange={(startTime) => onChange({ startTime })}
          />
        </label>
        <label className="flex items-center gap-1.5">
          Session-End until:
          <TimeSelect
            disabled={allDay || openEnd}
            value={rule?.endTime ?? null}
            onChange={(endTime) => onChange({ endTime })}
          />
        </label>
        <label className="flex items-center gap-1.5">
          Open End:
          <input
            type="checkbox"
            disabled={allDay}
            checked={openEnd}
            onChange={(e) =>
              onChange({ endTime: e.target.checked ? OPEN_END_TIME : null })
            }
          />
        </label>
        <label className="flex items-center gap-1.5">
          All-Day:
          <input
            type="checkbox"
            checked={allDay}
            onChange={(e) => onChange({ allDay: e.target.checked })}
          />
        </label>
      </div>
    </div>
  );
}
