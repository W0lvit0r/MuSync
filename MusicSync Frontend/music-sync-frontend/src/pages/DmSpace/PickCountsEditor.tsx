import { PickCountRow } from "@/types/ClassesTypes";

export interface PickCountsEditorProps {
  rows: PickCountRow[];
  featureLevel: number;
  readOnly?: boolean;
  onChange?: (rows: PickCountRow[]) => void;
}

const INPUT_CLASS =
  "w-16 border border-[#2A2A2A] bg-[#111111] px-2 py-0.5 text-sm text-[#EDEDED] focus:outline-none disabled:opacity-40";

// D4 step table: from each row's level on, the player picks `picks`
// options. The first row is pinned to the feature's own level.
export default function PickCountsEditor({ rows, featureLevel, readOnly, onChange }: PickCountsEditorProps) {
  if (readOnly || !onChange) {
    return (
      <ul className="text-xs text-gray-400">
        {rows.map((row) => (
          <li key={row.level}>{`Level ${row.level}: pick ${row.picks}`}</li>
        ))}
      </ul>
    );
  }

  function update(index: number, patch: Partial<PickCountRow>) {
    onChange!(rows.map((row, i) => (i === index ? { ...row, ...patch } : row)));
  }

  return (
    <div className="flex flex-col gap-1">
      {rows.map((row, index) => (
        <div key={index} className="flex items-center gap-2 text-xs text-gray-500">
          <label>
            From level
            <input
              type="number"
              aria-label={`Pick-count row ${index + 1} level`}
              value={index === 0 ? featureLevel : row.level}
              disabled={index === 0}
              onChange={(e) => update(index, { level: Number(e.target.value) })}
              className={`ml-1 ${INPUT_CLASS}`}
            />
          </label>
          <label>
            pick
            <input
              type="number"
              min={1}
              aria-label={`Pick-count row ${index + 1} picks`}
              value={row.picks}
              onChange={(e) => update(index, { picks: Number(e.target.value) })}
              className={`ml-1 ${INPUT_CLASS}`}
            />
          </label>
          {index > 0 && (
            <button
              type="button"
              onClick={() => onChange(rows.filter((_, i) => i !== index))}
              className="text-gray-500 hover:text-red-400"
            >
              Remove row
            </button>
          )}
        </div>
      ))}
      <button
        type="button"
        onClick={() => {
          const last = rows[rows.length - 1];
          onChange([...rows, { level: (last?.level ?? featureLevel) + 1, picks: last?.picks ?? 1 }]);
        }}
        className="self-start text-xs text-gray-400 hover:text-[#EDEDED]"
      >
        + Add row
      </button>
    </div>
  );
}
