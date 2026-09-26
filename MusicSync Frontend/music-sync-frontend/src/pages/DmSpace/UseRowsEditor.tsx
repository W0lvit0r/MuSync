import { UseRowDTO } from "@/types/ClassesTypes";

export interface UseRowsEditorProps {
  value: UseRowDTO[];
  readOnly?: boolean;
  onChange?: (rows: UseRowDTO[]) => void;
}

const INPUT_CLASS =
  "w-16 border border-[#2A2A2A] bg-[#111111] px-2 py-0.5 text-sm text-[#EDEDED] focus:outline-none disabled:opacity-40";

// Level overrides: from each row's level on, the feature's resolved max uses
// is overridden by that row (null = unlimited) until the next row takes over
// -- see useFormula.ts's resolveMaxUses. Modeled directly on
// PickCountsEditor's structure and styling.
export default function UseRowsEditor({ value, readOnly, onChange }: UseRowsEditorProps) {
  if (readOnly || !onChange) {
    return (
      <ul className="text-xs text-gray-400">
        {value.map((row) => (
          <li key={row.level}>
            {row.maxUses === null ? `Level ${row.level}: unlimited` : `Level ${row.level}: ${row.maxUses}`}
          </li>
        ))}
      </ul>
    );
  }

  function update(index: number, patch: Partial<UseRowDTO>) {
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
              min={1}
              max={20}
              aria-label={`Use row ${index + 1} level`}
              value={row.level}
              onChange={(e) => update(index, { level: Number(e.target.value) })}
              className={`ml-1 ${INPUT_CLASS}`}
            />
          </label>
          <label>
            max uses
            <input
              type="number"
              min={1}
              aria-label={`Use row ${index + 1} max uses`}
              value={row.maxUses ?? ""}
              disabled={row.maxUses === null}
              onChange={(e) => update(index, { maxUses: Number(e.target.value) })}
              className={`ml-1 ${INPUT_CLASS}`}
            />
          </label>
          <label className="flex items-center gap-1">
            <input
              type="checkbox"
              aria-label={`Use row ${index + 1} unlimited`}
              checked={row.maxUses === null}
              onChange={(e) => update(index, { maxUses: e.target.checked ? null : 1 })}
            />
            ∞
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
          onChange([...value, { level: (last?.level ?? 0) + 1, maxUses: last?.maxUses ?? 1 }]);
        }}
        className="self-start text-xs text-gray-400 hover:text-[#EDEDED]"
      >
        + Add row
      </button>
    </div>
  );
}
