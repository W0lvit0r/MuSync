import {
  Ability,
  Conditions,
  ModificationType,
  SenseType,
  SpeedType,
} from "@/types/CharacterSheetTypes";
import type { ProficiencyCategory } from "@/types/FeatsTypes";

export type ActionType = "ACTION"| "BONUS_ACTION" | "REACTION" | "FREE_ACTION";
export type RegainAt = "LONG_REST" | "SHORT_REST" | "DAWN" | "NEVER";
// E2 sheet-parity Task 8: the rest route only accepts the two rest kinds
// plus DAWN -- never NEVER, which a row's regainAt can be but no rest ever
// clears.
export type RestType = "SHORT_REST" | "LONG_REST" | "DAWN";
export type TimeUnit = "SECONDS" | "MINUTES" | "HOURS" | "DAYS" | "ROUNDS";
export type Die = "NONE" | "D4" | "D6" | "D8" | "D10" | "D12" | "D20";
export type MainAbility = "STR" | "DEX" | "CON" | "INT" | "WIS" | "CHA";
// A class's HIT die -- unlike Die (a damage die), this never has "NONE".
// Separate from CharacterSheetTypes' own Die (D4-D20, no NONE either) --
// that one describes a character-sheet class entry's hitDie; this one is
// the wire enum for ClassDTO.hitDie. Kept as two types rather than merged,
// same precedent as Die/DamageDie in CharacterSheetTypes.
export type HitDie = "D4" | "D6" | "D8" | "D10" | "D12" | "D20";
export type DamageType =
  | "ACID" | "BLUDGEONING" | "COLD" | "FIRE" | "FORCE" | "LIGHTNING"
  | "NECROTIC" | "PIERCING" | "POISON" | "PSYCHIC" | "RADIANT"
  | "SLASHING" | "THUNDER";

export const ACTION_TYPES: ActionType[] = ["ACTION", "BONUS_ACTION", "REACTION", "FREE_ACTION"];
export const REGAIN_AT_OPTIONS: RegainAt[] = ["LONG_REST", "SHORT_REST", "DAWN", "NEVER"];
export const TIME_UNITS: TimeUnit[] = ["SECONDS", "MINUTES", "HOURS", "DAYS", "ROUNDS"];
export const DICE: Die[] = ["NONE", "D4", "D6", "D8", "D10", "D12", "D20"];
export const MAIN_ABILITIES: MainAbility[] = ["STR", "DEX", "CON", "INT", "WIS", "CHA"];
export const HIT_DICE: HitDie[] = ["D4", "D6", "D8", "D10", "D12", "D20"];
export const DAMAGE_TYPES: DamageType[] = [
  "ACID", "BLUDGEONING", "COLD", "FIRE", "FORCE", "LIGHTNING",
  "NECROTIC", "PIERCING", "POISON", "PSYCHIC", "RADIANT",
  "SLASHING", "THUNDER",
];

export type UsesSource = "FLAT" | "ABILITY_MODIFIER" | "PER_LEVEL";
export const USES_SOURCES: readonly UsesSource[] = ["FLAT", "ABILITY_MODIFIER", "PER_LEVEL"];
export const USES_SOURCE_LABELS: Record<UsesSource, string> = {
  FLAT: "Fixed number",
  ABILITY_MODIFIER: "Ability modifier",
  PER_LEVEL: "Per level",
};

export interface UseRowDTO {
  level: number;
  maxUses: number | null;
}

export interface DamageScalingRowDTO {
  classLevel: number;
  amount: number | null;
  die: Die | null;
  flatDamage: number | null;
}

export interface DamageDTO {
  id: number;
  die: Die;
  amount: number;
  baseDamage: number | null;
  damageType: DamageType;
  valueSource?: ValueSource;
  abilityRef?: Ability | null;
  castQuantity?: number;
  scalingRows?: DamageScalingRowDTO[];
}

export interface ActionDTO {
  id: number;
  // Short label, separate from description. Backend column is NOT NULL;
  // every response carries it.
  name: string;
  actionType: ActionType;
  isAttack: boolean;
  description: string;
  parentActionId: number | null;
  mainAbility: MainAbility | null;
  range: number | null;
  durationAmount: number | null;
  durationUnit: TimeUnit | null;
  damages: DamageDTO[];
  // Item actions only; always false for class Feature actions.
  requiresAttunement: boolean;
  // Stored only, not applied to any roll yet. null unless isAttack.
  attackModifier: number | null;
  // true only for the attack a WEAPON item generates; read-only.
  weaponAttack: boolean;
  useCost?: number;
}

// Subclasses epic (backend A1-A6). GRANTED is a plain feature; CHOICE owns
// OPTION children plus a pick-count step table; SUBCLASS_SELECTION marks the
// level a subclass is chosen (at most one per class).
export type FeatureKind = "GRANTED" | "CHOICE" | "SUBCLASS_SELECTION" | "OPTION";

export const FEATURE_KIND_LABELS: Record<FeatureKind, string> = {
  GRANTED: "Granted",
  CHOICE: "Choice",
  SUBCLASS_SELECTION: "Subclass Selection",
  OPTION: "Option",
};

// From `level` on, the player picks `picks` options of a CHOICE feature.
export interface PickCountRow {
  level: number;
  picks: number;
}

// Mirrors the backend's A6 pick-count rules and messages.
export function validatePickCounts(rows: PickCountRow[], featureLevel: number): string | null {
  if (rows.length === 0) return "Add at least one row.";
  if (rows[0].level !== featureLevel) return `The first row must be at level ${featureLevel}.`;
  for (let i = 0; i < rows.length; i++) {
    const row = rows[i];
    if (i > 0 && row.level <= rows[i - 1].level) return "Levels must go up from row to row.";
    if (row.level < 1 || row.level > 20) return "Levels must be between 1 and 20.";
    if (row.picks < 1) return "Picks must be at least 1.";
    if (i > 0 && row.picks < rows[i - 1].picks) return "Picks can't go down at a higher level.";
  }
  return null;
}

// Mirrors the backend's uses-formula validation messages verbatim
// (FeatureTreeOperations.validateUses / validateUseRows), E2 sheet-parity.
export interface UsesFormulaInput {
  usesSource: UsesSource;
  usesFlat: number | null;
  usesAbility: Ability | null;
  usesPerLevelMultiplier: number | null;
  useRows: UseRowDTO[];
}

export function validateUsesFormula(input: UsesFormulaInput): string | null {
  switch (input.usesSource) {
    case "FLAT":
      if (input.usesFlat == null || input.usesFlat < 1) return "usesFlat must be a positive integer";
      break;
    case "ABILITY_MODIFIER":
      if (!input.usesAbility) return "usesAbility is required when usesSource is ABILITY_MODIFIER";
      if (input.usesFlat != null && input.usesFlat < 0) {
        return "usesFlat must be zero or positive when usesSource is ABILITY_MODIFIER";
      }
      break;
    case "PER_LEVEL":
      if (input.usesPerLevelMultiplier == null || input.usesPerLevelMultiplier < 1) {
        return "usesPerLevelMultiplier must be a positive integer";
      }
      break;
  }
  return validateUseRows(input.useRows);
}

export function validateUseRows(rows: UseRowDTO[]): string | null {
  let previous: number | null = null;
  for (const row of rows) {
    if (row.level < 1 || row.level > 20) return "use row levels must be between 1 and 20";
    if (row.maxUses !== null && row.maxUses < 1) {
      return "a use row's maxUses must be at least 1, or null for unlimited";
    }
    if (previous !== null && row.level <= previous) return "use row levels must be strictly increasing";
    previous = row.level;
  }
  return null;
}

// Mirrors the backend's action useCost validation message verbatim
// (E2 sheet-parity, ActionFormModal).
export function validateUseCost(useCost: number): string | null {
  if (!Number.isInteger(useCost) || useCost < 1) return "useCost must be a positive integer";
  return null;
}

// Mirrors the backend's damage scaling row validation messages verbatim
// (E2 sheet-parity, DamageScalingRowsEditor / ActionFormModal).
export function validateDamageScalingRows(rows: DamageScalingRowDTO[]): string | null {
  let previous: number | null = null;
  for (const row of rows) {
    if (row.classLevel < 2 || row.classLevel > 20) {
      return "scaling row levels must be between 2 and 20";
    }
    if (previous !== null && row.classLevel <= previous) {
      return "scaling row levels must be strictly increasing";
    }
    if (row.amount === null && row.die === null && row.flatDamage === null) {
      return "a scaling row must change amount, die or flatDamage";
    }
    previous = row.classLevel;
  }
  return null;
}

// Feats D7: a CHOICE's Selection type, fixed at creation. OPTIONS is the
// backend default when the field is absent (D22). Class, subclass and species
// trees carry every type; the character editor lets a player pick them all
// (OPTIONS and PROFICIENCY since character creation B1, score-increase
// ABILITY since B2a, FEAT since B2b, SPELLS and a spellcasting ABILITY with
// several allowed abilities since B3a).
export type SelectionType = "OPTIONS" | "ABILITY" | "SPELLS" | "PROFICIENCY" | "FEAT";
export type AbilityPurpose = "SPELLCASTING" | "SCORE_INCREASE";
// Character creation B3a: how the spells picked for a SPELLS choice are
// available.
export type SpellChoiceAccess = "ALWAYS" | "AT_WILL" | "LIMITED";

export const SELECTION_TYPES: SelectionType[] = ["OPTIONS", "ABILITY", "SPELLS", "PROFICIENCY", "FEAT"];
export const SELECTION_TYPE_LABELS: Record<SelectionType, string> = {
  OPTIONS: "Options",
  ABILITY: "Ability",
  SPELLS: "Spells",
  PROFICIENCY: "Proficiency",
  FEAT: "Feat",
};
// Character creation B2: which class entry a class CHOICE applies to (raw:
// null = ANY). Ignored on a species.
export type ClassScope = "ANY" | "FIRST_CLASS" | "MULTICLASS";

export const ABILITY_PURPOSES: AbilityPurpose[] = ["SPELLCASTING", "SCORE_INCREASE"];
export const ABILITY_PURPOSE_LABELS: Record<AbilityPurpose, string> = {
  SPELLCASTING: "Spellcasting ability",
  SCORE_INCREASE: "Score increase",
};

export interface FeatureDTO {
  id: number;
  kind: FeatureKind;
  // Short label, separate from description. Backend column is NOT NULL;
  // every response carries it.
  name: string;
  level: number;
  description: string;
  maxUses: number | null;
  regainAt: RegainAt | null;
  actions: ActionDTO[];
  passives: PassiveDTO[];
  // A CHOICE's OPTION children. On a feat's OPTION: its nested Selections
  // (feats D6). Empty otherwise.
  options: FeatureDTO[];
  // Only a CHOICE carries pick counts; empty otherwise.
  pickCounts: PickCountRow[];
  // Feats D7, CHOICE only (null or absent otherwise). Optional because the
  // class, subclass and species fixtures predate them.
  selectionType?: SelectionType | null;
  abilities?: MainAbility[];
  abilityPurpose?: AbilityPurpose | null;
  allowRepeat?: boolean;
  spellLevel?: number | null;
  spellClassId?: number | null;
  usesSource?: UsesSource | null;
  usesFlat?: number | null;
  usesAbility?: Ability | null;
  usesPerLevelMultiplier?: number | null;
  useRows?: UseRowDTO[];
  proficiencyCategory?: ProficiencyCategory | null;
  // Character creation B2: a Proficiency Selection's allowed list (constant
  // names, or skill ids on a Skill Selection; both empty = anything of the
  // category), grant level (raw: null = FULL), class scope (raw: null = ANY)
  // and Expertise precondition.
  allowedValues?: string[];
  allowedSkillIds?: number[];
  proficiencyLevel?: ProficiencyGrantLevel | null;
  classScope?: ClassScope | null;
  requiresProficiency?: boolean;
  // Character creation B2b: a Proficiency Selection's second category (a
  // pick may be of either; null = one category) and an Ability Selection's
  // "also grants the saving throw" flag.
  secondProficiencyCategory?: ProficiencyCategory | null;
  grantsSavingThrow?: boolean;
  // Character creation B3a: a Spells Selection's filters (rituals only,
  // attack-roll spells only) and how its picks are available (raw: null =
  // ALWAYS; spellUses and spellRegainAt only with LIMITED).
  ritualOnly?: boolean;
  attackRollOnly?: boolean;
  spellAccess?: SpellChoiceAccess | null;
  spellUses?: number | null;
  spellRegainAt?: RegainAt | null;
}

// A homebrew class has no SRD definition to derive spell slots from, so the
// DM sets its caster progression directly. null means no DM has ever set it
// -- distinct from NONE, which means a DM decided the class does not cast.
// The backend preserves that distinction; see UpdateClassRequestDTO.
export type CasterProgression = "NONE" | "FULL" | "HALF" | "HALF_UP" | "THIRD" | "PACT";

export const CASTER_PROGRESSIONS: CasterProgression[] = [
  "NONE", "FULL", "HALF", "HALF_UP", "THIRD", "PACT",
];

export const CASTER_PROGRESSION_LABELS: Record<CasterProgression, string> = {
  NONE: "Non-caster",
  FULL: "Full caster (Bard, Cleric, Druid, Sorcerer, Wizard)",
  HALF: "Half caster (Paladin, Ranger)",
  HALF_UP: "Half caster, rounded up (Artificer)",
  THIRD: "Third caster (Eldritch Knight, Arcane Trickster)",
  PACT: "Pact Magic (Warlock)",
};

// One row of a class's per-level spell budget (classes-api.md endpoint 5).
// cantripsKnown/spellsKnown are independently optional -- a class level
// that grants none of one kind omits it -- and null is never a real 0.
export interface ClassSpellBudgetRowDTO {
  classLevel: number;
  cantripsKnown: number | null;
  spellsKnown: number | null;
}

// class-model-merge (D1/D2): global (SRD) and homebrew classes are now the
// same entity and the same wire shape. campaignId is null for a global
// class (read-only, shared across every campaign) and set for a
// campaign's own homebrew class -- see isGlobalClass below.
export interface ClassDTO {
  id: number;
  campaignId: number | null;
  name: string;
  casterProgression: CasterProgression | null;
  hitDie: HitDie | null;
  mainAbilities: MainAbility[];
  // Saving-throw proficiencies (never null, at most two) and the ability
  // spellcasting keys off (null until a DM sets it).
  savingThrowProficiencies: MainAbility[];
  spellcastingAbility: MainAbility | null;
  // D8: the global class this homebrew class stands in for, or null for a
  // fully custom class. Always null on a global class.
  replacesClassId: number | null;
  budgets: ClassSpellBudgetRowDTO[];
  features: FeatureDTO[];
}

export interface CreateClassRequestDTO {
  name: string;
}

// PUT /{campaignId}/classes/{classId}. name is required (the backend
// rejects null/blank with 400). casterProgression/hitDie/mainAbilities are
// partial updates: omitting a field (or sending null, except
// mainAbilities' explicit [] -- see the backend contract) leaves the
// stored value unchanged rather than clearing it -- the rename flow relies
// on that by sending only { name }. Was RenameClassRequestDTO before the
// backend widened the PUT contract to also carry rules fields.
export interface UpdateClassRequestDTO {
  name: string;
  casterProgression?: CasterProgression | null;
  hitDie?: HitDie;
  mainAbilities?: MainAbility[];
  // null/absent = unchanged; [] clears; at most two, no repeats.
  savingThrowProficiencies?: MainAbility[];
  // null/absent = unchanged; a class's ability can't be cleared via PUT.
  spellcastingAbility?: MainAbility;
}

// DM Space's class-entry assignment panel (classes-api.md's Class-entry
// assignment endpoints). One row per character class entry across the
// campaign; classId/className are null when nothing is linked yet.
// subclassName is raw text from the character's PDF import, independent of
// any link; subclassId/linkedSubclassName describe the DM's actual link and
// are cleared server-side whenever the entry's class changes.
export interface ClassEntryDTO {
  entryId: number;
  characterId: number;
  characterName: string | null;
  entryName: string | null;
  level: number | null;
  classId: number | null;
  className: string | null;
  subclassId: number | null;
  subclassName: string | null;
  linkedSubclassName: string | null;
}

export function isGlobalClass(cls: Pick<ClassDTO, "campaignId">): boolean {
  return cls.campaignId === null;
}

// A subclass belongs to one class and owns its own feature tree.
// campaignId is null for a global (SRD) subclass. inherited is true when
// the subclass is listed inside the group of a homebrew class that replaces
// its own class; the same subclass then appears twice, once per group.
export interface SubclassDTO {
  id: number;
  classId: number;
  className: string;
  campaignId: number | null;
  name: string;
  inherited: boolean;
  features: FeatureDTO[];
  casterProgression?: CasterProgression | null;
  // The subclass's own spellcasting ability; null = inherit from the class.
  spellcastingAbility?: MainAbility | null;
  // The class whose spell list a casting subclass uses (V41); null/absent =
  // the parent class's own list.
  spellListClassId?: number | null;
  // Task 9 (Subclasses D5): this subclass's own spell-budget rows. Always
  // empty on the listGroups/rename/tree-mutation responses (the backend
  // only attaches real rows to the single-subclass GET and the budgets PUT
  // response) -- see subclassesService.getSubclass/setSubclassBudgets.
  // Optional (like casterProgression) so existing fixtures predating it
  // still type-check.
  budgets?: ClassSpellBudgetRowDTO[];
}

// GET /{campaignId}/subclasses: one group per class that has a
// SUBCLASS_SELECTION feature.
export interface SubclassGroupDTO {
  classId: number;
  className: string;
  classCampaignId: number | null;
  selectionFeatureName: string;
  selectionLevel: number;
  subclasses: SubclassDTO[];
}

export interface CreateSubclassRequestDTO {
  classId: number;
  name: string;
  casterProgression?: CasterProgression | null;
}

// Global and inherited subclasses get no edit, add or delete controls.
export function isReadOnlySubclass(s: Pick<SubclassDTO, "campaignId" | "inherited">): boolean {
  return s.campaignId === null || s.inherited;
}

export interface FeatureRequestDTO {
  // Required on every create and edit (backend A5).
  kind: FeatureKind;
  // Optional here to match the other fields' style, but the backend
  // requires it on create and rejects blank -- do not make the form
  // treat it as optional.
  name?: string;
  level: number;
  description: string;
  maxUses?: number | null;
  regainAt?: RegainAt | null;
  // CHOICE only; never sent for any other kind.
  pickCounts?: PickCountRow[];
  // Feats D7, a feat's CHOICE only. Never sent by the class, subclass or
  // species UIs (D22: a missing selectionType means OPTIONS). Only the
  // chosen type's own fields are sent.
  selectionType?: SelectionType;
  abilities?: MainAbility[];
  abilityPurpose?: AbilityPurpose;
  allowRepeat?: boolean;
  spellLevel?: number;
  spellClassId?: number | null;
  usesSource?: UsesSource | null;
  usesFlat?: number | null;
  usesAbility?: Ability | null;
  usesPerLevelMultiplier?: number | null;
  useRows?: UseRowDTO[];
  proficiencyCategory?: ProficiencyCategory | null;
  // Character creation B2, a Proficiency Selection only. Like the other
  // Selection fields, a create/update body replaces all of them (absent =
  // cleared).
  allowedValues?: string[];
  allowedSkillIds?: number[];
  proficiencyLevel?: ProficiencyGrantLevel | null;
  classScope?: ClassScope | null;
  requiresProficiency?: boolean;
  // Character creation B2b (P4: a second category has no allowed list,
  // grant level or class scope).
  secondProficiencyCategory?: ProficiencyCategory | null;
  grantsSavingThrow?: boolean;
  // Character creation B3a, a Spells Selection only; replaced like the
  // fields above (absent = cleared).
  ritualOnly?: boolean;
  attackRollOnly?: boolean;
  spellAccess?: SpellChoiceAccess | null;
  spellUses?: number | null;
  spellRegainAt?: RegainAt | null;
  // Edit only: explicitly removes the feature's uses. Needed because the
  // backend rejects an edit of a formula-based feature that sends no uses
  // fields (I3); must never be sent together with any uses field.
  clearUses?: boolean;
}

// POST .../features/{choiceId}/options.
export interface OptionRequestDTO {
  name: string;
  description: string;
  maxUses?: number | null;
  regainAt?: RegainAt | null;
  usesSource?: UsesSource | null;
  usesFlat?: number | null;
  usesAbility?: Ability | null;
  usesPerLevelMultiplier?: number | null;
  useRows?: UseRowDTO[];
}

export interface DamageRequestDTO {
  die: Die;
  amount: number;
  baseDamage?: number | null;
  damageType: DamageType;
  valueSource?: ValueSource | null;
  abilityRef?: Ability | null;
  castQuantity?: number | null;
  scalingRows?: DamageScalingRowDTO[];
}

export interface ActionRequestDTO {
  // Optional here to match the other fields' style, but the backend
  // requires it on create and rejects blank -- do not make the form
  // treat it as optional.
  name?: string;
  actionType: ActionType;
  isAttack: boolean;
  description: string;
  parentActionId?: number | null;
  mainAbility?: MainAbility;
  range?: number;
  durationAmount?: number;
  durationUnit?: TimeUnit;
  damages?: DamageRequestDTO[];
  attackModifier?: number;
  requiresAttunement?: boolean;
  useCost?: number | null;
}

// --- Passives & Effects (MUSYNC-166) ---------------------------------------
// Conditions / SpeedType / SenseType / ModificationType are the same value
// sets the character sheet already uses, so they're reused rather than
// redeclared.

export type EffectType = "MODIFICATION" | "CONDITION" | "SPELL" | "PROFICIENCY";
export type ModificationTargetType =
  | "ADJUSTABLE_VALUE" | "SKILL" | "SAVING_THROW" | "SPEED" | "SENSE";
export type AdjustableValue =
  | "STRENGTH" | "DEXTERITY" | "CONSTITUTION" | "INTELLIGENCE"
  | "WISDOM" | "CHARISMA" | "ARMOR_CLASS" | "INITIATIVE";
export type ValueSource = "FLAT" | "ABILITY_MODIFIER" | "PROFICIENCY_BONUS" | "LEVEL";
export type ConditionEffectMode = "APPLY" | "IMMUNE" | "ADVANTAGE_AGAINST";
export type SpellAccessType = "PERMANENT" | "LIMITED" | "ALWAYS_PREPARED" | "EXPANDED_LIST";

export const EFFECT_TYPES: EffectType[] = ["MODIFICATION", "CONDITION", "SPELL", "PROFICIENCY"];
// Item passives can't grant proficiencies (derived-sheet-values A10).
export const ITEM_EFFECT_TYPES: EffectType[] = ["MODIFICATION", "CONDITION", "SPELL"];
// A SKILL grant's level; the backend's ProficencyLevel also has NONE/HALF
// but rejects them on a grant.
export type ProficiencyGrantLevel = "FULL" | "EXPERTISE";
export const PROFICIENCY_GRANT_LEVELS: ProficiencyGrantLevel[] = ["FULL", "EXPERTISE"];
export const PROFICIENCY_GRANT_LEVEL_LABELS: Record<ProficiencyGrantLevel, string> = {
  FULL: "Proficient",
  EXPERTISE: "Expertise",
};
export const MODIFICATION_TARGET_TYPES: ModificationTargetType[] = [
  "ADJUSTABLE_VALUE", "SKILL", "SAVING_THROW", "SPEED", "SENSE",
];
export const ADJUSTABLE_VALUES: AdjustableValue[] = [
  "STRENGTH", "DEXTERITY", "CONSTITUTION", "INTELLIGENCE",
  "WISDOM", "CHARISMA", "ARMOR_CLASS", "INITIATIVE",
];
export const MODIFICATION_TYPES: ModificationType[] = ["BONUS", "SET_BASE", "OVERRIDE"];
export const VALUE_SOURCES: ValueSource[] = ["FLAT", "ABILITY_MODIFIER", "PROFICIENCY_BONUS", "LEVEL"];
export const VALUE_SOURCE_LABELS: Record<ValueSource, string> = {
  FLAT: "Flat",
  ABILITY_MODIFIER: "Ability modifier",
  PROFICIENCY_BONUS: "Proficiency bonus",
  LEVEL: "Level",
};
export const CONDITION_EFFECT_MODES: ConditionEffectMode[] = [
  "APPLY", "IMMUNE", "ADVANTAGE_AGAINST",
];
export const CONDITIONS: Conditions[] = [
  "BLINDED", "CHARMED", "DEAFENED", "EXHAUSTION", "FRIGHTENED", "GRAPPLED",
  "INCAPACITATED", "INVISIBLE", "PARALYZED", "PETRIFIED", "POISONED",
  "PRONE", "RESTRAINED", "STUNNED", "UNCONSCIOUS",
];
export const SPEED_TYPES: SpeedType[] = ["WALKING", "SWIMMING", "CLIMBING", "FLYING", "BURROWING"];
export const SENSE_TYPES: SenseType[] = ["DARKVISION", "BLINDSIGHT", "TREMORSENSE", "TRUESIGHT"];
export const SPELL_ACCESS_TYPES: SpellAccessType[] = ["PERMANENT", "LIMITED", "ALWAYS_PREPARED", "EXPANDED_LIST"];
export const SPELL_ACCESS_TYPE_LABELS: Record<SpellAccessType, string> = {
  PERMANENT: "Permanent",
  LIMITED: "Limited",
  ALWAYS_PREPARED: "Always prepared",
  EXPANDED_LIST: "Expanded list",
};

export interface ModificationEffectDTO {
  id: number;
  effectType: "MODIFICATION";
  targetType: ModificationTargetType;
  adjustableValue: AdjustableValue | null;
  skillDefinitionId: number | null;
  savingThrowAbility: MainAbility | null;
  speedType: SpeedType | null;
  senseType: SenseType | null;
  type: ModificationType;
  valueSource: ValueSource;
  flatValue: number | null;
  sourceAbility: MainAbility | null;
  label: string;
}

export interface ConditionEffectDTO {
  id: number;
  effectType: "CONDITION";
  condition: Conditions;
  mode: ConditionEffectMode;
}

export interface SpellEffectDTO {
  id: number;
  effectType: "SPELL";
  spellId: number;
  accessType: SpellAccessType;
  maxUses: number | null;
  regainAt: RegainAt | null;
  useCost?: number;
}

// Derived-sheet-values D10: grants a proficiency. value is an enum constant
// name for ARMOR/WEAPON/TOOL/LANGUAGE; SKILL uses skillDefinitionId + level.
// firstClassOnly is only legal on class features (A11).
export interface ProficiencyEffectDTO {
  id: number;
  effectType: "PROFICIENCY";
  category: ProficiencyCategory;
  value: string | null;
  skillDefinitionId: number | null;
  level: ProficiencyGrantLevel | null;
  firstClassOnly: boolean;
}

export type EffectDTO =
  | ModificationEffectDTO
  | ConditionEffectDTO
  | SpellEffectDTO
  | ProficiencyEffectDTO;

export interface PassiveDTO {
  id: number;
  name: string;
  description: string;
  effects: EffectDTO[];
  requiresAttunement: boolean;
}

export interface PassiveRequestDTO {
  name: string;
  description: string;
  requiresAttunement?: boolean;
}

export interface ModificationEffectRequestDTO {
  effectType: "MODIFICATION";
  targetType: ModificationTargetType;
  adjustableValue?: AdjustableValue;
  skillDefinitionId?: number;
  savingThrowAbility?: MainAbility;
  speedType?: SpeedType;
  senseType?: SenseType;
  type: ModificationType;
  valueSource: ValueSource;
  flatValue?: number;
  sourceAbility?: MainAbility;
  label: string;
}

export interface ConditionEffectRequestDTO {
  effectType: "CONDITION";
  condition: Conditions;
  mode: ConditionEffectMode;
}

export interface SpellEffectRequestDTO {
  effectType: "SPELL";
  spellId: number;
  accessType: SpellAccessType;
  maxUses?: number;
  regainAt?: RegainAt;
  useCost?: number | null;
}

// firstClassOnly: absent = false on add, unchanged on edit. level: absent =
// FULL on add, unchanged on edit.
export interface ProficiencyEffectRequestDTO {
  effectType: "PROFICIENCY";
  category: ProficiencyCategory;
  value?: string;
  skillDefinitionId?: number;
  level?: ProficiencyGrantLevel;
  firstClassOnly?: boolean;
}

export type EffectRequestDTO =
  | ModificationEffectRequestDTO
  | ConditionEffectRequestDTO
  | SpellEffectRequestDTO
  | ProficiencyEffectRequestDTO;

// GET /api/skill-definitions (character-sheet-api.md §3) -- global reference data.
export interface SkillDefinitionDTO {
  id: number;
  name: string;
  mainAbility: MainAbility;
}

// The subset of spells-api.md's Spell shape the Effect editor needs.
export interface SpellSummaryDTO {
  id: number;
  campaignId: number | null;
  name: string;
  level: number;
}
