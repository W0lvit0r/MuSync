import { stripIrrelevantEffectFields } from "@/services/classesService";
import { proficiencyLabel as labelFor } from "@/pages/CharacterSheet/specialProficienciesUtils";
import {
  Conditions,
  ProficiencyLabelsDTO,
  ModificationType,
  SenseType,
  SpeedType,
} from "@/types/CharacterSheetTypes";
import {
  AdjustableValue,
  ConditionEffectMode,
  EffectDTO,
  EffectRequestDTO,
  EffectType,
  MainAbility,
  ModificationEffectDTO,
  ModificationTargetType,
  ProficiencyEffectDTO,
  ProficiencyGrantLevel,
  RegainAt,
  SkillDefinitionDTO,
  SpellAccessType,
  SpellSummaryDTO,
  SPELL_ACCESS_TYPE_LABELS,
  validateUseCost,
  ValueSource,
} from "@/types/ClassesTypes";
import type { ProficiencyCategory } from "@/types/FeatsTypes";

// Flat state behind EffectFormModal: every field of every effect shape is
// kept at once so switching effectType / targetType / valueSource back and
// forth doesn't lose what the DM already picked. formStateToRequest narrows
// it to the one shape the contract accepts.
export interface EffectFormState {
  effectType: EffectType;
  targetType: ModificationTargetType;
  adjustableValue: AdjustableValue;
  skillDefinitionId: number | null;
  savingThrowAbility: MainAbility;
  speedType: SpeedType;
  senseType: SenseType;
  type: ModificationType;
  valueSource: ValueSource;
  flatValue: number;
  sourceAbility: MainAbility;
  label: string;
  condition: Conditions;
  mode: ConditionEffectMode;
  spellId: number | null;
  accessType: SpellAccessType;
  maxUses: number;
  regainAt: RegainAt;
  useCost: number;
  // PROFICIENCY. A SKILL grant reuses skillDefinitionId above.
  category: ProficiencyCategory;
  proficiencyValue: string | null;
  proficiencyLevel: ProficiencyGrantLevel;
  firstClassOnly: boolean;
}

export function defaultEffectFormState(): EffectFormState {
  return {
    effectType: "MODIFICATION",
    targetType: "ADJUSTABLE_VALUE",
    adjustableValue: "ARMOR_CLASS",
    skillDefinitionId: null,
    savingThrowAbility: "STR",
    speedType: "WALKING",
    senseType: "DARKVISION",
    type: "BONUS",
    valueSource: "FLAT",
    flatValue: 0,
    sourceAbility: "STR",
    label: "",
    condition: "BLINDED",
    mode: "APPLY",
    spellId: null,
    accessType: "PERMANENT",
    maxUses: 1,
    regainAt: "LONG_REST",
    useCost: 1,
    category: "ARMOR",
    proficiencyValue: null,
    proficiencyLevel: "FULL",
    firstClassOnly: false,
  };
}

export function effectToFormState(effect: EffectDTO): EffectFormState {
  const state = defaultEffectFormState();
  switch (effect.effectType) {
    case "MODIFICATION":
      return {
        ...state,
        effectType: "MODIFICATION",
        targetType: effect.targetType,
        adjustableValue: effect.adjustableValue ?? state.adjustableValue,
        skillDefinitionId: effect.skillDefinitionId,
        savingThrowAbility: effect.savingThrowAbility ?? state.savingThrowAbility,
        speedType: effect.speedType ?? state.speedType,
        senseType: effect.senseType ?? state.senseType,
        type: effect.type,
        valueSource: effect.valueSource,
        flatValue: effect.flatValue ?? state.flatValue,
        sourceAbility: effect.sourceAbility ?? state.sourceAbility,
        label: effect.label,
      };
    case "CONDITION":
      return { ...state, effectType: "CONDITION", condition: effect.condition, mode: effect.mode };
    case "SPELL":
      return {
        ...state,
        effectType: "SPELL",
        spellId: effect.spellId,
        accessType: effect.accessType,
        maxUses: effect.maxUses ?? state.maxUses,
        regainAt: effect.regainAt ?? state.regainAt,
        useCost: effect.useCost ?? state.useCost,
      };
    case "PROFICIENCY":
      return {
        ...state,
        effectType: "PROFICIENCY",
        category: effect.category,
        proficiencyValue: effect.value,
        skillDefinitionId: effect.skillDefinitionId,
        proficiencyLevel: effect.level ?? state.proficiencyLevel,
        firstClassOnly: effect.firstClassOnly,
      };
  }
}

export function validateEffectForm(state: EffectFormState): string | null {
  if (state.effectType === "MODIFICATION") {
    if (state.targetType === "SKILL" && state.skillDefinitionId === null) {
      return "Pick a skill.";
    }
    if (!state.label.trim()) return "Label is required.";
  }
  if (state.effectType === "PROFICIENCY") {
    if (state.category === "SKILL") {
      if (state.skillDefinitionId === null) return "Pick a skill.";
    } else if (state.proficiencyValue === null) {
      return "Pick a proficiency.";
    }
  }
  if (state.effectType === "SPELL" && state.spellId === null) {
    return "Pick a spell.";
  }
  if (state.effectType === "SPELL" && state.accessType === "LIMITED") {
    const useCostError = validateUseCost(state.useCost);
    if (useCostError) return useCostError;
  }
  return null;
}

// Assumes validateEffectForm passed (skillDefinitionId / spellId /
// proficiencyValue non-null where the chosen shape needs them).
export function formStateToRequest(state: EffectFormState): EffectRequestDTO {
  switch (state.effectType) {
    case "MODIFICATION":
      return stripIrrelevantEffectFields({
        effectType: "MODIFICATION",
        targetType: state.targetType,
        adjustableValue: state.adjustableValue,
        skillDefinitionId: state.skillDefinitionId ?? undefined,
        savingThrowAbility: state.savingThrowAbility,
        speedType: state.speedType,
        senseType: state.senseType,
        type: state.type,
        valueSource: state.valueSource,
        flatValue: state.flatValue,
        sourceAbility: state.sourceAbility,
        label: state.label.trim(),
      });
    case "CONDITION":
      return { effectType: "CONDITION", condition: state.condition, mode: state.mode };
    case "SPELL":
      return stripIrrelevantEffectFields({
        effectType: "SPELL",
        spellId: state.spellId as number,
        accessType: state.accessType,
        maxUses: state.maxUses,
        regainAt: state.regainAt,
        useCost: state.useCost,
      });
    case "PROFICIENCY":
      // firstClassOnly is always sent: the backend reads an absent one as
      // "unchanged" on edit, and false is legal on every feature root.
      return stripIrrelevantEffectFields({
        effectType: "PROFICIENCY",
        category: state.category,
        value: state.proficiencyValue ?? undefined,
        skillDefinitionId: state.skillDefinitionId ?? undefined,
        level: state.proficiencyLevel,
        firstClassOnly: state.firstClassOnly,
      });
  }
}

export interface EffectLookups {
  skillName: (skillDefinitionId: number) => string | undefined;
  spellName: (spellId: number) => string | undefined;
  // Readable name of a non-SKILL grant's enum constant.
  proficiencyLabel: (category: ProficiencyCategory, value: string) => string;
}

// The labels map per non-SKILL category; SKILL names come from skillName.
export function proficiencyLabelsFor(
  labels: ProficiencyLabelsDTO | null | undefined,
  category: ProficiencyCategory,
): Record<string, string> | undefined {
  switch (category) {
    case "ARMOR":
      return labels?.armorProficiencies;
    case "WEAPON":
      return labels?.weaponProficiencies;
    case "TOOL":
      return labels?.toolProficiencies;
    case "LANGUAGE":
      return labels?.languages;
    case "SKILL":
      return undefined;
  }
}

// labels may be absent (not loaded yet, failed, or a caller without
// proficiency grants); constants then render prettified.
export function buildEffectLookups(
  skills: SkillDefinitionDTO[],
  spells: SpellSummaryDTO[],
  labels: ProficiencyLabelsDTO | null = null,
): EffectLookups {
  const skillNames = new Map(skills.map((s) => [s.id, s.name]));
  const spellNames = new Map(spells.map((s) => [s.id, s.name]));
  return {
    skillName: (id) => skillNames.get(id),
    spellName: (id) => spellNames.get(id),
    proficiencyLabel: (category, value) => labelFor(value, proficiencyLabelsFor(labels, category)),
  };
}

function modificationTarget(effect: ModificationEffectDTO, lookups: EffectLookups): string {
  switch (effect.targetType) {
    case "ADJUSTABLE_VALUE":
      return `${effect.adjustableValue}`;
    case "SKILL": {
      const id = effect.skillDefinitionId as number;
      return lookups.skillName(id) ?? `Skill #${id}`;
    }
    case "SAVING_THROW":
      return `${effect.savingThrowAbility} saving throw`;
    case "SPEED":
      return `${effect.speedType} speed`;
    case "SENSE":
      return `${effect.senseType}`;
  }
}

function modificationValue(effect: ModificationEffectDTO): string {
  const isBonus = effect.type === "BONUS";
  switch (effect.valueSource) {
    case "FLAT": {
      const value = effect.flatValue ?? 0;
      if (!isBonus) return `= ${value}`;
      return value < 0 ? `- ${Math.abs(value)}` : `+ ${value}`;
    }
    case "ABILITY_MODIFIER":
      return `${isBonus ? "+" : "="} ${effect.sourceAbility} modifier`;
    case "PROFICIENCY_BONUS":
      return `${isBonus ? "+" : "="} proficiency bonus`;
    case "LEVEL":
      return `${isBonus ? "+" : "="} level`;
  }
}

function summarizeProficiency(effect: ProficiencyEffectDTO, lookups: EffectLookups): string {
  const suffix = effect.firstClassOnly ? " (first class only)" : "";
  if (effect.category === "SKILL") {
    const id = effect.skillDefinitionId as number;
    const kind = effect.level === "EXPERTISE" ? "Expertise" : "Proficiency";
    return `${kind}: ${lookups.skillName(id) ?? `Skill #${id}`}${suffix}`;
  }
  return `Proficiency: ${lookups.proficiencyLabel(effect.category, effect.value ?? "")}${suffix}`;
}

const CONDITION_MODE_LABELS: Record<ConditionEffectMode, string> = {
  APPLY: "Applies",
  IMMUNE: "Immune to",
  ADVANTAGE_AGAINST: "Advantage against",
};

export function summarizeEffect(effect: EffectDTO, lookups: EffectLookups): string {
  switch (effect.effectType) {
    case "MODIFICATION":
      return `${effect.type} ${modificationTarget(effect, lookups)} ${modificationValue(effect)} · ${effect.label}`;
    case "CONDITION":
      return `${CONDITION_MODE_LABELS[effect.mode]} ${effect.condition}`;
    case "SPELL": {
      const name = lookups.spellName(effect.spellId) ?? `Spell #${effect.spellId}`;
      const access =
        effect.accessType === "LIMITED"
          ? `${effect.maxUses}× / ${effect.regainAt}`
          : SPELL_ACCESS_TYPE_LABELS[effect.accessType].toLowerCase();
      return `${name} — ${access}`;
    }
    case "PROFICIENCY":
      return summarizeProficiency(effect, lookups);
  }
}
