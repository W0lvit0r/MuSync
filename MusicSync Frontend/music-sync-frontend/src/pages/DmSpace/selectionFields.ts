import {
  ABILITY_PURPOSE_LABELS,
  AbilityPurpose,
  ClassScope,
  FeatureDTO,
  FeatureRequestDTO,
  MainAbility,
  ProficiencyGrantLevel,
  RegainAt,
  SelectionType,
  SpellChoiceAccess,
} from "@/types/ClassesTypes";
import { PROFICIENCY_CATEGORY_LABELS, ProficiencyCategory } from "@/types/FeatsTypes";
import type { SelectionClassOption } from "@/types/FeatsTypes";

// The editable Selection fields of a feat's CHOICE (D7), all types at once so
// switching the type in the create modal keeps what was typed.
export interface SelectionFieldsValue {
  selectionType: SelectionType;
  abilities: MainAbility[];
  abilityPurpose: AbilityPurpose;
  allowRepeat: boolean;
  spellLevel: number;
  spellClassId: number | null;
  proficiencyCategory: ProficiencyCategory | null;
  // Character creation B2, a PROFICIENCY Selection: empty lists = anything of
  // the category. allowedSkillIds is used for SKILL, allowedValues otherwise.
  allowedValues: string[];
  allowedSkillIds: number[];
  proficiencyLevel: ProficiencyGrantLevel;
  classScope: ClassScope;
  requiresProficiency: boolean;
  // Character creation B2b: a PROFICIENCY choice may take its pick from two
  // categories (then it has no allowed list); an ABILITY score increase may
  // also grant the saving throw of the ability.
  secondProficiencyCategory: ProficiencyCategory | null;
  grantsSavingThrow: boolean;
  // Character creation B3a, a SPELLS Selection: the filters, and how the
  // picks are available. The server stores ALWAYS as null; here it is
  // "ALWAYS". spellUses and spellRegainAt matter only with LIMITED.
  ritualOnly: boolean;
  attackRollOnly: boolean;
  spellAccess: SpellChoiceAccess;
  spellUses: number;
  spellRegainAt: RegainAt;
}

export function defaultSelectionFields(): SelectionFieldsValue {
  return {
    selectionType: "OPTIONS",
    abilities: [],
    abilityPurpose: "SCORE_INCREASE",
    allowRepeat: false,
    spellLevel: 0,
    spellClassId: null,
    proficiencyCategory: null,
    allowedValues: [],
    allowedSkillIds: [],
    proficiencyLevel: "FULL",
    classScope: "ANY",
    requiresProficiency: false,
    secondProficiencyCategory: null,
    grantsSavingThrow: false,
    ritualOnly: false,
    attackRollOnly: false,
    spellAccess: "ALWAYS",
    spellUses: 1,
    spellRegainAt: "LONG_REST",
  };
}

export function selectionFieldsOf(feature: FeatureDTO): SelectionFieldsValue {
  const defaults = defaultSelectionFields();
  return {
    selectionType: feature.selectionType ?? defaults.selectionType,
    abilities: feature.abilities ?? defaults.abilities,
    abilityPurpose: feature.abilityPurpose ?? defaults.abilityPurpose,
    allowRepeat: feature.allowRepeat ?? defaults.allowRepeat,
    spellLevel: feature.spellLevel ?? defaults.spellLevel,
    spellClassId: feature.spellClassId ?? defaults.spellClassId,
    proficiencyCategory: feature.proficiencyCategory ?? defaults.proficiencyCategory,
    allowedValues: feature.allowedValues ?? defaults.allowedValues,
    allowedSkillIds: feature.allowedSkillIds ?? defaults.allowedSkillIds,
    proficiencyLevel: feature.proficiencyLevel ?? defaults.proficiencyLevel,
    classScope: feature.classScope ?? defaults.classScope,
    requiresProficiency: feature.requiresProficiency ?? defaults.requiresProficiency,
    secondProficiencyCategory: feature.secondProficiencyCategory ?? defaults.secondProficiencyCategory,
    grantsSavingThrow: feature.grantsSavingThrow ?? defaults.grantsSavingThrow,
    ritualOnly: feature.ritualOnly ?? defaults.ritualOnly,
    attackRollOnly: feature.attackRollOnly ?? defaults.attackRollOnly,
    spellAccess: feature.spellAccess ?? defaults.spellAccess,
    spellUses: feature.spellUses ?? defaults.spellUses,
    spellRegainAt: feature.spellRegainAt ?? defaults.spellRegainAt,
  };
}

export type SelectionRequestFields = Pick<
  FeatureRequestDTO,
  | "selectionType"
  | "abilities"
  | "abilityPurpose"
  | "allowRepeat"
  | "spellLevel"
  | "spellClassId"
  | "proficiencyCategory"
  | "allowedValues"
  | "allowedSkillIds"
  | "proficiencyLevel"
  | "classScope"
  | "requiresProficiency"
  | "secondProficiencyCategory"
  | "grantsSavingThrow"
  | "ritualOnly"
  | "attackRollOnly"
  | "spellAccess"
  | "spellUses"
  | "spellRegainAt"
>;

// Only the chosen type's fields; the others are omitted, not sent as null.
// featMode: B2b -- the backend 400s secondProficiencyCategory and
// grantsSavingThrow outside feats, so they are sent in feat mode only.
// B3a: spellClassId is accepted on every root, so a SPELLS Selection always
// sends it. The spell filters go out only when set, the access only when it
// isn't ALWAYS (the server's default), and uses/rest only with LIMITED.
// classFeature: the class scope is offered (and sent) on class features only.
export function selectionRequestFields(
  value: SelectionFieldsValue,
  featMode: boolean,
  classFeature = false,
): SelectionRequestFields {
  switch (value.selectionType) {
    case "OPTIONS":
      return { selectionType: "OPTIONS" };
    case "ABILITY":
      return {
        selectionType: "ABILITY",
        abilities: value.abilities,
        abilityPurpose: value.abilityPurpose,
        allowRepeat: value.allowRepeat,
        ...(featMode && value.grantsSavingThrow && value.abilityPurpose === "SCORE_INCREASE"
          ? { grantsSavingThrow: true }
          : {}),
      };
    case "SPELLS":
      return {
        selectionType: "SPELLS",
        spellLevel: value.spellLevel,
        spellClassId: value.spellClassId,
        ...(value.ritualOnly ? { ritualOnly: true } : {}),
        ...(value.attackRollOnly && value.spellLevel === 0 ? { attackRollOnly: true } : {}),
        ...(value.spellAccess === "ALWAYS" ? {} : { spellAccess: value.spellAccess }),
        ...(value.spellAccess === "LIMITED"
          ? { spellUses: value.spellUses, spellRegainAt: value.spellRegainAt }
          : {}),
      };
    case "PROFICIENCY": {
      // A two-category choice has no allowed list, level, precondition or scope.
      if (featMode && value.secondProficiencyCategory !== null) {
        return {
          selectionType: "PROFICIENCY",
          proficiencyCategory: value.proficiencyCategory,
          secondProficiencyCategory: value.secondProficiencyCategory,
        };
      }
      const skill = value.proficiencyCategory === "SKILL";
      const expertise = skill && value.proficiencyLevel === "EXPERTISE";
      const list = skill ? value.allowedSkillIds : value.allowedValues;
      return {
        selectionType: "PROFICIENCY",
        proficiencyCategory: value.proficiencyCategory,
        ...(list.length === 0 ? {} : skill ? { allowedSkillIds: value.allowedSkillIds } : { allowedValues: value.allowedValues }),
        ...(expertise ? { proficiencyLevel: "EXPERTISE" as const } : {}),
        ...(expertise && value.requiresProficiency ? { requiresProficiency: true } : {}),
        ...(classFeature && value.classScope !== "ANY" ? { classScope: value.classScope } : {}),
      };
    }
    case "FEAT":
      return { selectionType: "FEAT" };
  }
}

// D7/D8, checked before the call. The server stays authoritative.
// Controller ruling 1: the backend also rejects an allowRepeat ABILITY
// Selection whose picks exceed 2x the number of allowed abilities.
export function validateSelection(value: SelectionFieldsValue, picks: number): string | null {
  if (!Number.isInteger(picks)) return "Picks must be a whole number.";
  if (value.selectionType === "ABILITY") {
    const n = value.abilities.length;
    const noun = `abilit${n === 1 ? "y" : "ies"}`;
    if (n === 0) return "Pick at least one ability.";
    if (!value.allowRepeat && picks > n) {
      return `Picks can't exceed the ${n} allowed ${noun} unless the same ability may be picked twice.`;
    }
    if (value.allowRepeat && picks > 2 * n) {
      return `Picks can't exceed twice the ${n} allowed ${noun} (${2 * n}) even with repeats allowed.`;
    }
  }
  if (value.selectionType === "SPELLS") {
    const level = value.spellLevel;
    if (!Number.isInteger(level) || level < 0 || level > 9) return "The spell level must be between 0 and 9.";
    if (value.spellAccess === "LIMITED" && (!Number.isInteger(value.spellUses) || value.spellUses < 1)) {
      return "a limited Spells Selection needs spellUses of at least 1 and a spellRegainAt";
    }
  }
  if (value.selectionType === "PROFICIENCY" && value.proficiencyCategory === null) {
    return "a Proficiency Selection needs a proficiencyCategory";
  }
  if (value.selectionType === "PROFICIENCY") {
    const allowed = value.proficiencyCategory === "SKILL" ? value.allowedSkillIds.length : value.allowedValues.length;
    if (allowed > 0 && picks > allowed) return "picks can't exceed the number of allowed values";
  }
  return null;
}

// One line under a Selection's card, e.g. "Pick 2 cantrips from Wizard".
export function selectionSummary(feature: FeatureDTO, classes: SelectionClassOption[]): string {
  const picks = feature.pickCounts[0]?.picks ?? 1;
  const plural = picks === 1 ? "" : "s";
  const v = selectionFieldsOf(feature);
  switch (v.selectionType) {
    case "OPTIONS":
      return `Pick ${picks} option${plural}`;
    case "ABILITY": {
      const repeat = v.allowRepeat ? " · the same ability may be picked twice" : "";
      const save = v.grantsSavingThrow ? " · grants the saving throw" : "";
      return `Pick ${picks} of ${v.abilities.join(", ")} · ${ABILITY_PURPOSE_LABELS[v.abilityPurpose]}${repeat}${save}`;
    }
    case "SPELLS": {
      const what = v.spellLevel === 0 ? `cantrip${plural}` : `level-${v.spellLevel} spell${plural}`;
      const from =
        v.spellClassId === null
          ? "any class"
          : classes.find((c) => c.id === v.spellClassId)?.name ?? `class #${v.spellClassId}`;
      const rituals = v.ritualOnly ? " · rituals only" : "";
      const attack = v.attackRollOnly ? " · attack-roll cantrips" : "";
      const access =
        v.spellAccess === "AT_WILL"
          ? " · at will"
          : v.spellAccess === "LIMITED"
            ? ` · ${v.spellUses}/${v.spellRegainAt === "SHORT_REST" ? "short" : "long"} rest`
            : "";
      return `Pick ${picks} ${what} from ${from}${rituals}${attack}${access}`;
    }
    case "PROFICIENCY": {
      const noun = `proficienc${picks === 1 ? "y" : "ies"}`;
      const second = v.secondProficiencyCategory === null ? "" : ` or ${PROFICIENCY_CATEGORY_LABELS[v.secondProficiencyCategory]}`;
      const category =
        v.proficiencyCategory === null ? "" : ` · ${PROFICIENCY_CATEGORY_LABELS[v.proficiencyCategory]}${second}`;
      const skill = v.proficiencyCategory === "SKILL";
      const expertise = skill && v.proficiencyLevel === "EXPERTISE" ? " · Expertise" : "";
      const scope = v.classScope === "FIRST_CLASS" ? " · first class" : v.classScope === "MULTICLASS" ? " · multiclass" : "";
      const allowed = skill ? v.allowedSkillIds.length : v.allowedValues.length;
      const count = allowed > 0 ? ` · ${allowed} allowed` : "";
      return `Pick ${picks} ${noun}${category}${expertise}${scope}${count}`;
    }
    case "FEAT":
      return `Pick ${picks} feat${plural}`;
  }
}
