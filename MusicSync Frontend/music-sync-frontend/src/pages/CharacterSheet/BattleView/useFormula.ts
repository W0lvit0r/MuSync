// Pure math for a Feature's uses formula and scaling damage -- no React.
//
// Mirrors the backend's uses-formula / SpellUpcastRow-style scaling
// semantics (E2 sheet-parity): a Feature's uses can come from a flat
// number, an ability modifier (optionally with a flat bonus, floored at
// 1), or a per-level multiplier -- and any of those can be overridden by
// explicit useRows that carry forward from the highest row whose level is
// at or below the level basis. Damage scaling works the same way, but each
// column (amount / die / flatDamage) carries forward independently.

import { Ability, ClassDTO } from "@/types/CharacterSheetTypes";
import { Die, RegainAt, UsesSource, UseRowDTO, DamageScalingRowDTO } from "@/types/ClassesTypes";
import { CharacterActionDTO } from "@/types/InventoryTypes";

export interface UsesFormulaFields {
  usesSource: UsesSource | null | undefined;
  usesFlat: number | null | undefined;
  usesAbility: Ability | null | undefined;
  usesPerLevelMultiplier: number | null | undefined;
  useRows: UseRowDTO[] | null | undefined;
}

// --- resolveMaxUses -----------------------------------------------------

// null = this feature has unlimited uses at this level (a useRow with
// maxUses null); undefined = the feature has no uses at all.
export function resolveMaxUses(
  fields: UsesFormulaFields,
  levelBasis: number,
  abilityModifier: (a: Ability) => number,
): number | null | undefined {
  const rows = fields.useRows;
  if (rows && rows.length > 0) {
    const eligible = rows
      .filter((row) => row.level <= levelBasis)
      .sort((a, b) => a.level - b.level);
    if (eligible.length > 0) {
      return eligible[eligible.length - 1].maxUses;
    }
    // No row's level is <= the basis yet -- fall back to the formula.
  }
  return resolveFormula(fields, levelBasis, abilityModifier);
}

function resolveFormula(
  fields: UsesFormulaFields,
  levelBasis: number,
  abilityModifier: (a: Ability) => number,
): number | undefined {
  switch (fields.usesSource) {
    case "FLAT":
      return fields.usesFlat ?? undefined;
    case "ABILITY_MODIFIER": {
      if (!fields.usesAbility) return undefined;
      const mod = abilityModifier(fields.usesAbility);
      return Math.max(1, mod + (fields.usesFlat ?? 0));
    }
    case "PER_LEVEL":
      return (fields.usesPerLevelMultiplier ?? 0) * levelBasis;
    default:
      return undefined;
  }
}

// --- resolveScaledDamage --------------------------------------------------

export function resolveScaledDamage(
  base: { amount: number; die: Die | null; flatDamage: number | null },
  scalingRows: DamageScalingRowDTO[],
  levelBasis: number,
): { amount: number; die: Die | null; flatDamage: number | null } {
  const eligible = scalingRows
    .filter((row) => row.classLevel <= levelBasis)
    .sort((a, b) => a.classLevel - b.classLevel);

  let amount = base.amount;
  let die = base.die;
  let flatDamage = base.flatDamage;
  for (const row of eligible) {
    if (row.amount !== null) amount = row.amount;
    if (row.die !== null) die = row.die;
    if (row.flatDamage !== null) flatDamage = row.flatDamage;
  }
  return { amount, die, flatDamage };
}

// --- levelBasisFor ---------------------------------------------------------

// class/subclass rows (classEntryId set) -> that class entry's level,
// joined against CharacterDTO.classes; species/feat/item rows (no
// classEntryId) -> total character level.
export function levelBasisFor(
  row: Pick<CharacterActionDTO, "classEntryId" | "sourceType">,
  classes: ClassDTO[],
  totalLevel: number,
): number {
  if (row.classEntryId !== null) {
    const entry = classes.find((cls) => cls.id === row.classEntryId);
    if (entry) return entry.level;
    // A dangling classEntryId falls back to total level -- degraded but
    // stable for stale rows (e.g. the class entry was since removed).
  }
  return totalLevel;
}

// --- formatUsesFormula -------------------------------------------------------

const REGAIN_AT_LABELS: Record<RegainAt, string> = {
  LONG_REST: "long rest",
  SHORT_REST: "short rest",
  DAWN: "dawn",
  NEVER: "never",
};

// One-line human summary of a Feature's uses formula -- not the resolved
// number, the formula itself (e.g. "CHA mod (+1) / long rest"). Wording is
// this module's own choice, pinned by useFormula.test.ts.
export function formatUsesFormula(
  fields: UsesFormulaFields & { regainAt?: RegainAt | null },
): string {
  const parts: string[] = [];

  const base = formatBaseFormula(fields);
  if (base) parts.push(base);

  const rowsSummary = formatRowsSummary(fields.useRows);
  if (rowsSummary) parts.push(rowsSummary);

  let summary = parts.length > 0 ? parts.join(", ") : "no uses";
  if (fields.regainAt) {
    summary += ` / ${REGAIN_AT_LABELS[fields.regainAt]}`;
  }
  return summary;
}

function formatBaseFormula(fields: UsesFormulaFields): string | null {
  switch (fields.usesSource) {
    case "FLAT": {
      const n = fields.usesFlat ?? 0;
      return `${n} use${n === 1 ? "" : "s"}`;
    }
    case "ABILITY_MODIFIER": {
      // No ability set -> resolveMaxUses' formula path yields undefined
      // ("no uses"); mirror that here instead of rendering "? mod".
      if (!fields.usesAbility) return null;
      const bonus = fields.usesFlat;
      if (!bonus) return `${fields.usesAbility} mod`;
      const sign = bonus < 0 ? "-" : "+";
      return `${fields.usesAbility} mod (${sign}${Math.abs(bonus)})`;
    }
    case "PER_LEVEL": {
      const mult = fields.usesPerLevelMultiplier ?? 0;
      return `${mult} × level`;
    }
    default:
      return null;
  }
}

function formatRowsSummary(rows: UseRowDTO[] | null | undefined): string | null {
  if (!rows || rows.length === 0) return null;
  const sorted = [...rows].sort((a, b) => a.level - b.level);
  return sorted
    .map((row) => (row.maxUses === null ? `unlimited at ${row.level}` : `${row.maxUses} at ${row.level}`))
    .join(", ");
}
