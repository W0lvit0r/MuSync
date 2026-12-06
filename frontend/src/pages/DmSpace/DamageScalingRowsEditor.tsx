import { DamageScalingRowDTO, DICE, Die } from "@/types/ClassesTypes";

export interface DamageScalingRowsEditorProps {
  value: DamageScalingRowDTO[];
  readOnly?: boolean;
  onChange?: (rows: DamageScalingRowDTO[]) => void;
}

const INPUT_CLASS =
  "w-16 border border-[#2A2A2A] bg-[#111111] px-2 py-0.5 text-sm text-[#EDEDED] focus:outline-none disabled:opacity-40";
const SELECT_CLASS =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-0.5 text-sm text-[#EDEDED]";

function describeRow(row: DamageScalingRowDTO): string {
  const parts: string[] = [];
  if (row.amount !== null) parts.push(`amount ${row.amount}`);
  if (row.die !== null) parts.push(`die ${row.die}`);
  if (row.flatDamage !== null) parts.push(`flat ${row.flatDamage}`);
  return `Level ${row.classLevel}: ${parts.length ? parts.join(", ") : "no change"}`;
}

// Damage scaling by class level: from each row's level on, the listed
// (non-null) columns override the action's base damage -- unset columns
// ("unchanged") carry the previous value forward. Modeled directly on
// UseRowsEditor's structure and styling; see useFormula.ts's
// resolveScaledDamage for the read-side resolution.
export default function DamageScalingRowsEditor({
  value,
  readOnly,
  onChange,
}: DamageScalingRowsEditorProps) {
  if (readOnly || !onChange) {
    return (
      <ul className="text-xs text-gray-400">
        {value.map((row, index) => (
          <li key={index}>{describeRow(row)}</li>
        ))}
      </ul>
    );
  }

  function update(index: number, patch: Partial<DamageScalingRowDTO>) {
    onChange!(value.map((row, i) => (i === index ? { ...row, ...patch } : row)));
  }

  return (
    <div className="flex flex-col gap-1">
      {value.map((row, index) => (
        <div key={index} className="flex items-center gap-2 text-xs text-gray-500">
          <label>
            From level
            <input
              type="number"
              min={2}
              max={20}
              aria-label={`Scaling row ${index + 1} level`}
              value={row.classLevel}
              onChange={(e) => update(index, { classLevel: Number(e.target.value) })}
              className={`ml-1 ${INPUT_CLASS}`}
            />
          </label>
          <label>
            amount
            <input
              type="number"
              aria-label={`Scaling row ${index + 1} amount`}
              placeholder="unchanged"
              value={row.amount ?? ""}
              onChange={(e) =>
                update(index, { amount: e.target.value === "" ? null : Number(e.target.value) })
              }
              className={`ml-1 ${INPUT_CLASS}`}
            />
          </label>
          <label>
            die
            <select
              aria-label={`Scaling row ${index + 1} die`}
              value={row.die ?? ""}
              onChange={(e) =>
                update(index, { die: e.target.value === "" ? null : (e.target.value as Die) })
              }
              className={`ml-1 ${SELECT_CLASS}`}
            >
              <option value="">unchanged</option>
              {DICE.map((die) => (
                <option key={die} value={die}>
                  {die}
                </option>
              ))}
            </select>
          </label>
          <label>
            flat damage
            <input
              type="number"
              aria-label={`Scaling row ${index + 1} flat damage`}
              placeholder="unchanged"
              value={row.flatDamage ?? ""}
              onChange={(e) =>
                update(index, {
                  flatDamage: e.target.value === "" ? null : Number(e.target.value),
                })
              }
              className={`ml-1 ${INPUT_CLASS}`}
            />
          </label>
          <button
            type="button"
            onClick={() => onChange(value.filter((_, i) => i !== index))}
            className="text-gray-500 hover:text-red-400"
          >
            Remove row
          </button>
        </div>
      ))}
      <button
        type="button"
        onClick={() => {
          const last = value[value.length - 1];
          onChange([
            ...value,
            { classLevel: (last?.classLevel ?? 1) + 1, amount: null, die: null, flatDamage: null },
          ]);
        }}
        className="self-start text-xs text-gray-400 hover:text-[#EDEDED]"
      >
        + Add row
      </button>
    </div>
  );
}
