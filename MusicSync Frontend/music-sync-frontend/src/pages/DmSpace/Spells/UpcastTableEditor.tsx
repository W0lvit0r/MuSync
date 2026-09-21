import { useId, useState } from "react";
import { DICE, Die } from "@/types/ClassesTypes";
import {
  EMPTY_UPCAST_ROW,
  SPELL_DURATION_UNITS,
  SPELL_DURATION_UNIT_LABELS,
  SpellDurationUnit,
  SpellUpcastRow,
} from "@/types/SpellsTypes";
import {
  fillDown,
  FillDownOptions,
  isValidFillDownRange,
  nextUpcastLevel,
  sortRowsByLevel,
  UpcastLevelBounds,
  upcastLevelBounds,
  parseUpcastNumber,
} from "./upcastUtils";

export interface UpcastTableEditorProps {
  rows: SpellUpcastRow[];
  onChange: (rows: SpellUpcastRow[]) => void;
  spellLevel: number;
}

const labelClass = "text-xs tracking-wide text-gray-500";
const controlClass =
  "w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none";
const UNCHANGED = "";

// Every component below lives at module level, NOT inside UpcastTableEditor.
// A component defined in a render body is a new component type on every
// render, so React unmounts and remounts the whole subtree -- which would
// tear down every row (and drop focus) on each keystroke. See
// ConditionsModal.tsx:28 for the same rule applied to another editor.

function NumberCell({
  label,
  value,
  onChange,
}: {
  label: string;
  value: number | null;
  onChange: (value: number | null) => void;
}) {
  const id = useId();
  return (
    <div className="flex flex-col gap-1">
      <label htmlFor={id} className={labelClass}>
        {label}
      </label>
      <input
        id={id}
        type="number"
        value={value ?? ""}
        onChange={(e) => onChange(parseUpcastNumber(e.target.value))}
        className={controlClass}
      />
    </div>
  );
}

function DieTypeCell({
  label,
  value,
  onChange,
}: {
  label: string;
  value: Die | null;
  onChange: (value: Die | null) => void;
}) {
  const id = useId();
  return (
    <div className="flex flex-col gap-1">
      <label htmlFor={id} className={labelClass}>
        {label}
      </label>
      <select
        id={id}
        value={value ?? UNCHANGED}
        onChange={(e) => onChange(e.target.value === UNCHANGED ? null : (e.target.value as Die))}
        className={controlClass}
      >
        <option value={UNCHANGED}>Unchanged</option>
        {DICE.map((die) => (
          <option key={die} value={die}>
            {die}
          </option>
        ))}
      </select>
    </div>
  );
}

function DurationUnitCell({
  label,
  value,
  onChange,
}: {
  label: string;
  value: SpellDurationUnit | null;
  onChange: (value: SpellDurationUnit | null) => void;
}) {
  const id = useId();
  return (
    <div className="flex flex-col gap-1">
      <label htmlFor={id} className={labelClass}>
        {label}
      </label>
      <select
        id={id}
        value={value ?? UNCHANGED}
        onChange={(e) =>
          onChange(e.target.value === UNCHANGED ? null : (e.target.value as SpellDurationUnit))
        }
        className={controlClass}
      >
        <option value={UNCHANGED}>Unchanged</option>
        {SPELL_DURATION_UNITS.map((unit) => (
          <option key={unit} value={unit}>
            {SPELL_DURATION_UNIT_LABELS[unit]}
          </option>
        ))}
      </select>
    </div>
  );
}

function ConcentrationCell({
  label,
  value,
  onChange,
}: {
  label: string;
  value: boolean | null;
  onChange: (value: boolean | null) => void;
}) {
  const id = useId();
  const stringValue = value === null ? UNCHANGED : value ? "true" : "false";
  return (
    <div className="flex flex-col gap-1">
      <label htmlFor={id} className={labelClass}>
        {label}
      </label>
      <select
        id={id}
        value={stringValue}
        onChange={(e) => {
          const raw = e.target.value;
          onChange(raw === UNCHANGED ? null : raw === "true");
        }}
        className={controlClass}
      >
        <option value={UNCHANGED}>Unchanged</option>
        <option value="true">Yes</option>
        <option value="false">No</option>
      </select>
    </div>
  );
}

function UpcastRow({
  row,
  onChange,
  onRemove,
}: {
  row: SpellUpcastRow;
  onChange: (row: SpellUpcastRow) => void;
  onRemove: () => void;
}) {
  function update<K extends keyof SpellUpcastRow>(key: K, value: SpellUpcastRow[K]) {
    onChange({ ...row, [key]: value });
  }

  return (
    <div className="grid grid-cols-2 gap-3 border-b border-[#1E1E1E] py-3 sm:grid-cols-3 md:grid-cols-5">
      <div className="flex flex-col gap-1">
        <span className={labelClass}>Level</span>
        <span data-testid="upcast-row-level" className="text-sm text-[#EDEDED]">
          {row.level}
        </span>
      </div>
      <NumberCell
        label={`Die amount for level ${row.level}`}
        value={row.dieAmount}
        onChange={(value) => update("dieAmount", value)}
      />
      <DieTypeCell
        label={`Die type for level ${row.level}`}
        value={row.dieType}
        onChange={(value) => update("dieType", value)}
      />
      <NumberCell
        label={`Flat damage for level ${row.level}`}
        value={row.flatDamage}
        onChange={(value) => update("flatDamage", value)}
      />
      <NumberCell
        label={`Quantity of casts for level ${row.level}`}
        value={row.quantityOfCasts}
        onChange={(value) => update("quantityOfCasts", value)}
      />
      <NumberCell
        label={`Target count for level ${row.level}`}
        value={row.targetCount}
        onChange={(value) => update("targetCount", value)}
      />
      <NumberCell
        label={`Duration for level ${row.level}`}
        value={row.duration}
        onChange={(value) => update("duration", value)}
      />
      <DurationUnitCell
        label={`Duration unit for level ${row.level}`}
        value={row.durationUnit}
        onChange={(value) => update("durationUnit", value)}
      />
      <NumberCell
        label={`Area size for level ${row.level}`}
        value={row.areaSize}
        onChange={(value) => update("areaSize", value)}
      />
      <ConcentrationCell
        label={`Concentration for level ${row.level}`}
        value={row.concentration}
        onChange={(value) => update("concentration", value)}
      />
      <div className="flex items-end">
        <button
          type="button"
          onClick={onRemove}
          className="text-xs text-gray-500 transition hover:text-red-400"
        >
          {`Remove level ${row.level}`}
        </button>
      </div>
    </div>
  );
}

// Blank means "leave this generator column out of fillDown's options" --
// distinct from a parsed 0, which would generate that value at every level.
function optionalNumber(value: string): number | undefined {
  const parsed = parseUpcastNumber(value);
  return parsed === null ? undefined : parsed;
}

function FillDownControl({
  bounds,
  onApply,
}: {
  bounds: UpcastLevelBounds;
  onApply: (rows: SpellUpcastRow[]) => void;
}) {
  const [open, setOpen] = useState(false);
  const [fromLevelText, setFromLevelText] = useState(String(bounds.min));
  const [toLevelText, setToLevelText] = useState(String(bounds.max));
  const [intervalText, setIntervalText] = useState("1");
  const [dieType, setDieType] = useState<Die | "">("");
  const [startDieAmount, setStartDieAmount] = useState("");
  const [dieAmountStep, setDieAmountStep] = useState("");
  const [startTargetCount, setStartTargetCount] = useState("");
  const [targetCountStep, setTargetCountStep] = useState("");
  const [rangeError, setRangeError] = useState<string | null>(null);

  const fromId = useId();
  const toId = useId();
  const intervalId = useId();
  const dieTypeId = useId();
  const startDieAmountId = useId();
  const dieAmountStepId = useId();
  const startTargetCountId = useId();
  const targetCountStepId = useId();

  if (!open) {
    return (
      <button
        type="button"
        onClick={() => setOpen(true)}
        className="self-start text-xs text-gray-400 transition hover:text-[#EDEDED]"
      >
        Fill down…
      </button>
    );
  }

  // Validated -- and any confirmation asked -- before fillDown ever runs.
  // A DM must never see "replace every row?" for input that was always
  // going to fail or produce nothing: a zero interval, an inverted range,
  // or a range reaching outside this spell's legal levels (see
  // isValidFillDownRange / upcastLevelBounds). This is the fix for F2/F3:
  // previously only unparseable text was rejected, so an interval of "0"
  // or a from > to range sailed through to fillDown, which returns [] for
  // both -- and an applied [] deletes the spell's stored upcast table.
  function handleApply() {
    const parsedFrom = parseUpcastNumber(fromLevelText);
    const parsedTo = parseUpcastNumber(toLevelText);
    const parsedInterval = parseUpcastNumber(intervalText);
    if (parsedFrom === null || parsedTo === null || parsedInterval === null) {
      setRangeError("From, to and interval must all be whole numbers.");
      return;
    }
    if (!isValidFillDownRange(parsedFrom, parsedTo, parsedInterval, bounds)) {
      setRangeError(
        `Enter a level ${bounds.min}–${bounds.max} range with "from" no greater than "to", and an interval of at least 1.`,
      );
      return;
    }
    setRangeError(null);

    const confirmed = window.confirm(
      "Replace every upcast row with the generated fill-down? This discards any hand-edited rows.",
    );
    if (!confirmed) return;

    const options: FillDownOptions = {
      fromLevel: parsedFrom,
      toLevel: parsedTo,
      interval: parsedInterval,
      dieType: dieType === "" ? undefined : dieType,
      startDieAmount: optionalNumber(startDieAmount),
      dieAmountStep: optionalNumber(dieAmountStep),
      startTargetCount: optionalNumber(startTargetCount),
      targetCountStep: optionalNumber(targetCountStep),
    };
    const generated = fillDown(options);
    // Backstop, independent of the validation above: fill-down must never
    // replace the table with nothing, even if that validation is later
    // loosened or a new way to reach an empty result shows up. A DM who
    // wants to delete every row uses "Remove level", not fill-down.
    //
    // Deliberately unreachable today: isValidFillDownRange already blocks
    // every input that would make fillDown return []. Do not delete this
    // as dead code -- it's insurance against that validation being loosened
    // or bypassed, not redundant with it. UpcastTableEditor.backstop.test.tsx
    // pins it directly by stubbing isValidFillDownRange to always pass and
    // proving onApply still isn't called for an empty result.
    if (generated.length === 0) return;
    onApply(generated);
    setOpen(false);
  }

  return (
    <div className="flex flex-col gap-2 border border-[#1E1E1E] p-3">
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <div className="flex flex-col gap-1">
          <label htmlFor={fromId} className={labelClass}>
            Fill from level
          </label>
          <input
            id={fromId}
            type="number"
            value={fromLevelText}
            onChange={(e) => setFromLevelText(e.target.value)}
            className={controlClass}
          />
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor={toId} className={labelClass}>
            Fill to level
          </label>
          <input
            id={toId}
            type="number"
            value={toLevelText}
            onChange={(e) => setToLevelText(e.target.value)}
            className={controlClass}
          />
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor={intervalId} className={labelClass}>
            Fill interval
          </label>
          <input
            id={intervalId}
            type="number"
            value={intervalText}
            onChange={(e) => setIntervalText(e.target.value)}
            className={controlClass}
          />
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor={dieTypeId} className={labelClass}>
            Fill die type
          </label>
          <select
            id={dieTypeId}
            value={dieType}
            onChange={(e) => setDieType(e.target.value as Die | "")}
            className={controlClass}
          >
            <option value="">Leave unset</option>
            {DICE.map((die) => (
              <option key={die} value={die}>
                {die}
              </option>
            ))}
          </select>
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor={startDieAmountId} className={labelClass}>
            Fill start die amount
          </label>
          <input
            id={startDieAmountId}
            type="number"
            value={startDieAmount}
            onChange={(e) => setStartDieAmount(e.target.value)}
            className={controlClass}
          />
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor={dieAmountStepId} className={labelClass}>
            Fill die amount step
          </label>
          <input
            id={dieAmountStepId}
            type="number"
            value={dieAmountStep}
            onChange={(e) => setDieAmountStep(e.target.value)}
            className={controlClass}
          />
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor={startTargetCountId} className={labelClass}>
            Fill start target count
          </label>
          <input
            id={startTargetCountId}
            type="number"
            value={startTargetCount}
            onChange={(e) => setStartTargetCount(e.target.value)}
            className={controlClass}
          />
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor={targetCountStepId} className={labelClass}>
            Fill target count step
          </label>
          <input
            id={targetCountStepId}
            type="number"
            value={targetCountStep}
            onChange={(e) => setTargetCountStep(e.target.value)}
            className={controlClass}
          />
        </div>
      </div>
      {rangeError && <p className="text-xs text-red-500">{rangeError}</p>}
      <div className="flex justify-end gap-3">
        <button
          type="button"
          onClick={() => setOpen(false)}
          className="text-xs text-gray-500 transition hover:text-[#EDEDED]"
        >
          Cancel
        </button>
        <button
          type="button"
          onClick={handleApply}
          className="text-xs text-gray-400 transition hover:text-[#EDEDED]"
        >
          Apply fill down
        </button>
      </div>
    </div>
  );
}

// Presentational: the editor holds no state of its own beyond the
// FillDownControl's transient input text. Every change -- adding, editing,
// removing or filling down a row -- is reported through onChange. The
// parent (SpellFormModal) owns the actual rows.
export default function UpcastTableEditor({ rows, onChange, spellLevel }: UpcastTableEditorProps) {
  const levelLabel = spellLevel > 0 ? "Slot level" : "Character level";
  const bounds = upcastLevelBounds(spellLevel);
  // A 9th-level spell has no legal upcast levels at all (bounds.min >
  // bounds.max, see upcastLevelBounds) -- it can't be upcast, so neither
  // adding nor filling down is available for it, with an explanation
  // instead of a dead disabled button.
  const canUpcast = bounds.min <= bounds.max;
  const proposedLevel = nextUpcastLevel(rows, spellLevel);
  const canAddLevel = canUpcast && proposedLevel <= bounds.max;

  function handleAdd() {
    if (!canAddLevel) return;
    const nextRow: SpellUpcastRow = { ...EMPTY_UPCAST_ROW, level: proposedLevel };
    onChange(sortRowsByLevel([...rows, nextRow]));
  }

  function handleRowChange(updated: SpellUpcastRow) {
    onChange(rows.map((row) => (row.level === updated.level ? updated : row)));
  }

  function handleRemove(level: number) {
    onChange(rows.filter((row) => row.level !== level));
  }

  return (
    <div className="flex flex-col gap-3">
      <div className="flex items-center justify-between">
        <p className={`${labelClass} uppercase`}>{levelLabel} progression</p>
        {canUpcast && (
          <button
            type="button"
            onClick={handleAdd}
            disabled={!canAddLevel}
            className="text-xs text-gray-400 transition hover:text-[#EDEDED] disabled:cursor-not-allowed disabled:opacity-40"
          >
            Add level
          </button>
        )}
      </div>

      {!canUpcast && (
        <p className="text-xs text-gray-600">
          This spell is already at the highest spell level and can&apos;t be upcast.
        </p>
      )}

      {canUpcast && rows.length === 0 && (
        <p className="text-xs text-gray-600">No upcast rows yet.</p>
      )}

      <div className="flex flex-col">
        {sortRowsByLevel(rows).map((row) => (
          <UpcastRow
            key={row.level}
            row={row}
            onChange={handleRowChange}
            onRemove={() => handleRemove(row.level)}
          />
        ))}
      </div>

      {canUpcast && <FillDownControl bounds={bounds} onApply={onChange} />}
    </div>
  );
}
