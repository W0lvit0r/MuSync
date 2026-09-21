import { Die } from "@/types/ClassesTypes";
import { EMPTY_UPCAST_ROW, SpellUpcastRow } from "@/types/SpellsTypes";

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
      dieType: options.startDieAmount === undefined ? null : (options.dieType ?? null),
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
