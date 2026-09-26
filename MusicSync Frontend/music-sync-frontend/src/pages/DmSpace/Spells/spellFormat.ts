import {
  AOE_SHAPE_LABELS,
  CASTING_TIME_LABELS,
  RANGE_TYPE_LABELS,
  SPELL_DURATION_UNIT_LABELS,
  SpellRequestDTO,
} from "@/types/SpellsTypes";

function withUnit(amount: number, singular: string): string {
  return `${amount} ${amount === 1 ? singular : `${singular}s`}`;
}

export function formatCastingTime(spell: SpellRequestDTO): string {
  return withUnit(spell.castingTimeAmount, CASTING_TIME_LABELS[spell.castingTime]);
}

export function formatRange(spell: SpellRequestDTO): string {
  if (spell.rangeType === "RANGED") {
    return `${spell.rangeFeet ?? 0} ft`;
  }
  return RANGE_TYPE_LABELS[spell.rangeType];
}

export function formatAreaOfEffect(spell: SpellRequestDTO): string | null {
  if (spell.areaOfEffectShape === "NONE") return null;
  const label = AOE_SHAPE_LABELS[spell.areaOfEffectShape];
  if (spell.areaOfEffectSize === null) return label;
  if (spell.areaOfEffectShape === "LINE" && spell.areaOfEffectSize2 !== null) {
    return `${spell.areaOfEffectSize} × ${spell.areaOfEffectSize2}-ft ${label}`;
  }
  return `${spell.areaOfEffectSize}-ft ${label}`;
}

export function formatComponents(spell: SpellRequestDTO): string {
  const parts: string[] = [];
  if (spell.verbalComponent) parts.push("V");
  if (spell.somaticComponent) parts.push("S");
  if (spell.materialComponent) {
    parts.push(spell.materialDescription ? `M (${spell.materialDescription})` : "M");
  }
  return parts.length > 0 ? parts.join(", ") : "None";
}

export function formatDuration(spell: SpellRequestDTO): string {
  if (spell.durationUnit === "INSTANTANEOUS" || spell.durationUnit === "UNTIL_DISPELLED") {
    const label = SPELL_DURATION_UNIT_LABELS[spell.durationUnit];
    return spell.concentration ? `${label} (concentration)` : label;
  }
  const amount = withUnit(spell.duration, SPELL_DURATION_UNIT_LABELS[spell.durationUnit]);
  return spell.concentration ? `Concentration, up to ${amount}` : amount;
}
