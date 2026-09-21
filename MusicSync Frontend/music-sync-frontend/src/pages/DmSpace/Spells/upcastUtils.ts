import type { Die } from "@/types/ClassesTypes";
import { EMPTY_UPCAST_ROW, SpellDTO, SpellUpcastRow } from "@/types/SpellsTypes";
import type { SpellFormMode } from "./spellForm";

export interface FillDownOptions {
  fromLevel: number;
  toLevel: number;
  interval: number;
  dieType?: Die;
  startDieAmount?: number;
  dieAmountStep?: number;
  startTargetCount?: number;
  targetCountStep?: number;
}

// Generates ordinary rows -- nothing about the progression is stored. A DM
// can edit or delete any generated row afterwards exactly like a
// hand-written one. This exists purely so a linear progression is not six
// rows of typing; the data model stays a flat table.
//
// Rows carry forward (a row at level 5 applies from 5 until a later row
// supersedes it) and a null column means "unchanged" -- never zero. Every
// column the caller did not ask this function to generate must come out
// null, not 0 and not a value copied from a neighbouring row.
export function fillDown(options: FillDownOptions): SpellUpcastRow[] {
  const { fromLevel, toLevel, interval } = options;
  if (toLevel < fromLevel || interval < 1) {
    return [];
  }

  const rows: SpellUpcastRow[] = [];
  let step = 0;
  for (let level = fromLevel; level <= toLevel; level += interval) {
    rows.push({
      ...EMPTY_UPCAST_ROW,
      level,
      dieType: options.dieType ?? null,
      dieAmount:
        options.startDieAmount === undefined
          ? null
          : options.startDieAmount + step * (options.dieAmountStep ?? 0),
      targetCount:
        options.startTargetCount === undefined
          ? null
          : options.startTargetCount + step * (options.targetCountStep ?? 0),
    });
    step += 1;
  }
  return rows;
}

export function sortRowsByLevel(rows: SpellUpcastRow[]): SpellUpcastRow[] {
  return [...rows].sort((a, b) => a.level - b.level);
}

// The UI-boundary parse for every nullable numeric cell in the upcast
// editor: a blank input and a non-numeric one must both come out null, not
// 0 or NaN. A null column means "unchanged, inherit"; a stray 0 would zero
// out the spell's damage at that level.
export function parseUpcastNumber(value: string): number | null {
  const trimmed = value.trim();
  if (trimmed === "") return null;
  const parsed = Number(trimmed);
  return Number.isNaN(parsed) ? null : parsed;
}

// "Add level" never lets the DM type a level by hand, so the editor cannot
// produce a duplicate -- the backend rejects duplicate levels with a 400.
// The next level is always the lowest unused one above the highest existing
// row, or the spell's own next level (spellLevel + 1, or 2 for a cantrip)
// when the table is still empty.
export function nextUpcastLevel(rows: SpellUpcastRow[], spellLevel: number): number {
  if (rows.length === 0) {
    return spellLevel > 0 ? spellLevel + 1 : 2;
  }
  return Math.max(...rows.map((row) => row.level)) + 1;
}

// Computes the upcast rows a SpellFormModal should hold for a given mode,
// separately from SpellFormState -- putting them there would pull them into
// buildSpellRequest and risk sending `upcastRows: []` from a form that never
// loaded the spell's real rows. See SpellRequestDTO.upcastRows.
//
// - create: [] -- a new spell has no stored rows, so sending [] is correct.
// - edit: the spell's real rows, unchanged.
// - copy: the spell's real rows with every id nulled, so the backend treats
//   them as new rows belonging to the copy.
// - null whenever `initial.upcastRows` is present but not an array: the
//   caller passed a spell object that didn't include its rows, so the modal
//   must not hold or send any -- never fall back to [], which would delete
//   the spell's stored table on submit.
export function initialUpcastRows(
  mode: SpellFormMode,
  initial?: SpellDTO,
): SpellUpcastRow[] | null {
  if (mode === "create") return [];
  if (!initial || !Array.isArray(initial.upcastRows)) return null;
  if (mode === "copy") return initial.upcastRows.map((row) => ({ ...row, id: null }));
  return initial.upcastRows;
}
