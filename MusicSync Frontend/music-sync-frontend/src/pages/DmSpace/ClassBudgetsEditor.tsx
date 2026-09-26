import { useEffect, useState } from "react";
import { ClassDTO, ClassSpellBudgetRowDTO } from "@/types/ClassesTypes";

// Narrowed to just what this editor reads, rather than the full ClassDTO,
// so a subclass (which has no hitDie/mainAbilities/replacesClassId) can
// reuse this component unforked -- see SubclassDetail.
export type BudgetsHost = Pick<ClassDTO, "id" | "budgets">;

export interface ClassBudgetsEditorProps {
  cls: BudgetsHost;
  onSave: (rows: ClassSpellBudgetRowDTO[]) => Promise<void>;
  // Gates the Save action without touching the inputs -- a caller whose
  // `cls.budgets` isn't genuinely loaded yet (SubclassDetail, while its
  // async fetch of the real rows is pending or has failed) sets this so a
  // click can't PUT a blank [] and wipe rows that exist server-side but
  // haven't arrived in props. Defaults to false (every existing caller,
  // e.g. ClassDetail, already has real budgets up front).
  disabled?: boolean;
}

type BudgetCells = Record<number, { cantrips: string; spells: string }>;

const LEVELS = Array.from({ length: 20 }, (_, i) => i + 1);

function cellsFrom(cls: BudgetsHost): BudgetCells {
  const cells: BudgetCells = {};
  for (const level of LEVELS) cells[level] = { cantrips: "", spells: "" };
  for (const row of cls.budgets) {
    cells[row.classLevel] = {
      cantrips: row.cantripsKnown?.toString() ?? "",
      spells: row.spellsKnown?.toString() ?? "",
    };
  }
  return cells;
}

// A blank cell is always fine (it means "grants none of this kind" and
// isn't sent at all) -- anything typed must be a whole number of 0 or more.
// The `type="number"` input still lets a user type "1.5" or "-1" (the
// browser only blocks non-numeric characters), so this has to be checked
// explicitly rather than trusted from the input's own constraints.
function isValidCount(raw: string): boolean {
  if (raw.trim() === "") return true;
  const n = Number(raw);
  return Number.isInteger(n) && n >= 0;
}

// A blank cell means "grants none of this kind" (null on the wire, never a
// real 0), and a level with both cells blank is not sent at all.
function rowsFrom(cells: BudgetCells): ClassSpellBudgetRowDTO[] {
  return LEVELS.filter(
    (level) => cells[level].cantrips.trim() !== "" || cells[level].spells.trim() !== "",
  ).map((level) => ({
    classLevel: level,
    cantripsKnown: cells[level].cantrips.trim() === "" ? null : Number(cells[level].cantrips),
    spellsKnown: cells[level].spells.trim() === "" ? null : Number(cells[level].spells),
  }));
}

const INPUT_CLASS =
  "w-20 border border-[#2A2A2A] bg-[#111111] px-2 py-0.5 text-sm text-[#EDEDED] focus:outline-none";

export default function ClassBudgetsEditor({
  cls,
  onSave,
  disabled = false,
}: ClassBudgetsEditorProps) {
  const [cells, setCells] = useState<BudgetCells>(() => cellsFrom(cls));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setCells(cellsFrom(cls));
    setError(null);
  }, [cls.id]);

  function setCell(level: number, key: "cantrips" | "spells", value: string) {
    setCells((prev) => ({ ...prev, [level]: { ...prev[level], [key]: value } }));
  }

  async function handleSave() {
    // Belt-and-suspenders alongside the button's own `disabled` attribute:
    // never PUT while the caller says its budgets prop isn't the real data.
    if (disabled) return;
    setError(null);
    const hasInvalidCount = LEVELS.some(
      (level) => !isValidCount(cells[level].cantrips) || !isValidCount(cells[level].spells),
    );
    if (hasInvalidCount) {
      setError("Budgets must be whole numbers of 0 or more.");
      return;
    }
    setSaving(true);
    try {
      await onSave(rowsFrom(cells));
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="mb-4">
      <h3 className="mb-2 text-xs tracking-wide text-gray-500">Spell budgets</h3>
      <table className="text-sm">
        <thead>
          <tr className="text-left text-xs tracking-wide text-gray-500">
            <th className="pr-4 font-normal">Level</th>
            <th className="pr-4 font-normal">Cantrips known</th>
            <th className="font-normal">Spells known</th>
          </tr>
        </thead>
        <tbody>
          {LEVELS.map((level) => (
            <tr key={level}>
              <td className="pr-4 text-gray-400">{level}</td>
              <td className="pr-4">
                <input
                  type="number"
                  min={0}
                  step={1}
                  aria-label={`Level ${level} cantrips`}
                  value={cells[level].cantrips}
                  onChange={(e) => setCell(level, "cantrips", e.target.value)}
                  className={INPUT_CLASS}
                />
              </td>
              <td>
                <input
                  type="number"
                  min={0}
                  step={1}
                  aria-label={`Level ${level} spells`}
                  value={cells[level].spells}
                  onChange={(e) => setCell(level, "spells", e.target.value)}
                  className={INPUT_CLASS}
                />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      <button
        onClick={handleSave}
        disabled={saving || disabled}
        className="mt-3 border border-[#2A2A2A] bg-[#151515] px-3 py-1 text-xs tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
      >
        {saving ? "Saving..." : "Save Budgets"}
      </button>
      {error && <p className="mt-2 text-xs text-red-500">{error}</p>}
    </div>
  );
}
