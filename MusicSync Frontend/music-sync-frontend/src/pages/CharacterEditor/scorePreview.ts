import type {
  CharacterCatalog,
  CharacterDraft,
  FeatScoreIncrease,
  ImportAdjustmentRow,
} from "@/types/CharacterEditorTypes";
import type { Ability } from "@/types/CharacterSheetTypes";
import type { AdjustableValue } from "@/types/ClassesTypes";
import { abilityPickIncreases, activeFeatures, choiceSources } from "./picks";
import { featScoreIncreases } from "./feats";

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
// increases (flat BONUS effects of the active features, ability picks, the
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
  const sources = choiceSources(draft, catalog);
  const picks = draft.picks ?? [];
  const flat = sources.flatMap((source) =>
    activeFeatures(source, picks).flatMap((feature) =>
      (feature.passives ?? []).flatMap((passive) =>
        passive.effects.flatMap((effect) =>
          effect.effectType === "MODIFICATION"
          && effect.targetType === "ADJUSTABLE_VALUE"
          && effect.type === "BONUS"
          && effect.valueSource === "FLAT"
          && effect.adjustableValue !== null
            ? [{ slot: effect.adjustableValue, label: source.label, amount: effect.flatValue ?? 0 }]
            : [],
        ),
      ),
    ),
  );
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
