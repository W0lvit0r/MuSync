import type {
  CharacterCatalog,
  CharacterDraft,
  FeatScoreIncrease,
  ImportAdjustmentRow,
} from "@/types/CharacterEditorTypes";
import type { Ability } from "@/types/CharacterSheetTypes";
import type { AdjustableValue, FeatureDTO } from "@/types/ClassesTypes";
import { abilityPickIncreases, activeFeatures, choiceSources } from "./picks";
import { activeFeatFeatures, featScoreIncreases } from "./feats";

export interface ScorePart {
  label: string;
  amount: number;
}

export interface ScorePreview {
  base: number | null;
  parts: ScorePart[];
  total: number | null;
  capped: boolean;
}

const SCORE_CAP = 20;

const SLOTS: Record<Ability, AdjustableValue> = {
  STR: "STRENGTH",
  DEX: "DEXTERITY",
  CON: "CONSTITUTION",
  INT: "INTELLIGENCE",
  WIS: "WISDOM",
  CHA: "CHARISMA",
};

// B2a D2-D4/P10 (mirror of SheetCalculator.score): per ability the base, the
// increases (flat BONUS effects of the active features and of the active
// feats' parts, labelled by the feat (B2b), ability picks, the
// "+1" picks of the draft's active feats (B2b), then `featIncreases`: rows the
// draft does not hold -- the editor passes [], as an unlinked PDF feat has
// no increases), the import adjustments of the score, which count inside the
// capped sum (they offset increases the stored score already holds, so a new
// pick has room up to 20), then the cut of the cap at 20. Manual
// modifications, SET_BASE and OVERRIDE effects are not previewed.
export function scorePreviews(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  featIncreases: FeatScoreIncrease[],
  adjustments: ImportAdjustmentRow[],
): Record<Ability, ScorePreview> {
  const picks = draft.picks ?? [];
  // B2b: the active feats' parts count like a source's active features.
  const flat = [
    ...choiceSources(draft, catalog).map((source) => ({
      label: source.label, features: activeFeatures(source, picks),
    })),
    ...activeFeatFeatures(draft, catalog),
  ].flatMap(({ label, features }) => features.flatMap((feature) => flatBonuses(feature, label)));
  const picked = abilityPickIncreases(draft, catalog);
  const fromFeats = featScoreIncreases(draft, catalog);

  const result = {} as Record<Ability, ScorePreview>;
  for (const ability of Object.keys(SLOTS) as Ability[]) {
    const slot = SLOTS[ability];
    const base = draft.abilities?.[ability] ?? null;
    if (base === null) {
      result[ability] = { base, parts: [], total: null, capped: false };
      continue;
    }
    const parts: ScorePart[] = [
      ...flat.filter((f) => f.slot === slot).map(({ label, amount }) => ({ label, amount })),
      ...picked.filter((p) => p.ability === ability).map(({ label, amount }) => ({ label, amount })),
      ...fromFeats.filter((f) => f.ability === ability).map(({ label, amount }) => ({ label, amount })),
      ...featIncreases.filter((f) => f.ability === ability).map((f) => ({ label: f.featName, amount: f.amount })),
    ];
    for (const row of adjustments) {
      if (row.kind !== "VALUE" || row.target !== slot) continue;
      parts.push({ label: "Imported adjustment", amount: row.value });
    }
    const sum = parts.reduce((total, part) => total + part.amount, 0);
    let total = base + sum;
    let capped = false;
    if (sum > 0) {
      total = base >= SCORE_CAP ? base : Math.min(SCORE_CAP, base + sum);
      const cut = base + sum - total;
      if (cut > 0) {
        capped = true;
        parts.push({ label: `Maximum ${SCORE_CAP}`, amount: -cut });
      }
    }
    result[ability] = { base, parts, total, capped };
  }
  return result;
}

// What the scores of a rule read from the stored character (the feat
// context holds both).
export interface StoredScoreParts {
  adjustments: ImportAdjustmentRow[];
  // Per score, the sum of the player's own BONUS rows on its slot.
  manualScoreBonuses: Partial<Record<Ability, number>>;
}

// The scores the rules read (a feat's prerequisites, a prepared caster's
// number): the preview's total plus the player's own rows, which count
// outside the cap, as on the derived score. Null while the base is unknown.
export function derivedScores(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  stored: StoredScoreParts,
): Record<Ability, number | null> {
  const previews = scorePreviews(draft, catalog, [], stored.adjustments ?? []);
  return Object.fromEntries((Object.keys(SLOTS) as Ability[]).map((ability) => {
    const total = previews[ability].total;
    return [ability, total === null ? null : total + (stored.manualScoreBonuses?.[ability] ?? 0)];
  })) as Record<Ability, number | null>;
}

// The flat BONUS value effects of a feature's passives.
function flatBonuses(feature: FeatureDTO, label: string): { slot: AdjustableValue; label: string; amount: number }[] {
  return (feature.passives ?? []).flatMap((passive) =>
    passive.effects.flatMap((effect) =>
      effect.effectType === "MODIFICATION"
      && effect.targetType === "ADJUSTABLE_VALUE"
      && effect.type === "BONUS"
      && effect.valueSource === "FLAT"
      && effect.adjustableValue !== null
        ? [{ slot: effect.adjustableValue, label, amount: effect.flatValue ?? 0 }]
        : [],
    ),
  );
}
