import {
  CASTING_TIME_LABELS,
  CastingTime,
  SPELL_LEVELS,
  SPELL_SCHOOL_LABELS,
  SpellSchool,
  formatSpellLevel,
} from "@/types/SpellsTypes";
import { SpellFilters as SpellFiltersValue } from "./spellsUtils";

export interface SpellFiltersProps {
  value: SpellFiltersValue;
  onChange: (value: SpellFiltersValue) => void;
}

const selectClass =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-gray-300 transition hover:bg-[#1A1A1A] focus:outline-none";
const labelClass = "flex flex-col gap-1 text-xs uppercase tracking-wide text-gray-500";

// Four controls over one SpellFilters value: name text input, level select
// (Cantrip plus 1-9), casting-time select, school select. Presentational
// only -- SpellsModal (Task 6) owns the actual filter state.
//
// R6 (Critical trap): <select> values are always strings, and Number("") is
// 0 -- which is Cantrip. Every select below maps its empty option to `null`
// explicitly rather than running the raw value through Number()/a cast, so
// clearing a filter can never be silently misread as "show only cantrips".
export default function SpellFilters({ value, onChange }: SpellFiltersProps) {
  return (
    <div className="flex flex-wrap items-end gap-3" data-testid="spell-filters">
      <label className={labelClass}>
        Name
        <input
          type="text"
          value={value.name}
          onChange={(e) => onChange({ ...value, name: e.target.value })}
          placeholder="Search by name"
          className={selectClass}
        />
      </label>

      <label className={labelClass}>
        Level
        <select
          value={value.level === null ? "" : String(value.level)}
          onChange={(e) => {
            const raw = e.target.value;
            onChange({ ...value, level: raw === "" ? null : Number(raw) });
          }}
          className={selectClass}
        >
          <option value="">All</option>
          {SPELL_LEVELS.map((level) => (
            <option key={level} value={level}>
              {formatSpellLevel(level)}
            </option>
          ))}
        </select>
      </label>

      <label className={labelClass}>
        Casting Time
        <select
          value={value.castingTime ?? ""}
          onChange={(e) => {
            const raw = e.target.value;
            onChange({ ...value, castingTime: raw === "" ? null : (raw as CastingTime) });
          }}
          className={selectClass}
        >
          <option value="">All</option>
          {Object.entries(CASTING_TIME_LABELS).map(([time, label]) => (
            <option key={time} value={time}>
              {label}
            </option>
          ))}
        </select>
      </label>

      <label className={labelClass}>
        School
        <select
          value={value.school ?? ""}
          onChange={(e) => {
            const raw = e.target.value;
            onChange({ ...value, school: raw === "" ? null : (raw as SpellSchool) });
          }}
          className={selectClass}
        >
          <option value="">All</option>
          {Object.entries(SPELL_SCHOOL_LABELS).map(([school, label]) => (
            <option key={school} value={school}>
              {label}
            </option>
          ))}
        </select>
      </label>
    </div>
  );
}
