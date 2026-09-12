// src/types/CharacterSheetTypes.ts
export type Ability = "STR" | "DEX" | "CON" | "INT" | "WIS" | "CHA";
export type Die = "D4" | "D6" | "D8" | "D10" | "D12" | "D20";
export type SizeEnum =
  | "TINY"
  | "SMALL"
  | "MEDIUM"
  | "LARGE"
  | "HUGE"
  | "GARGANTUAN";
export type ProficencyLevel = "NONE" | "HALF" | "FULL" | "EXPERTISE";
// Named SkillPanel (not CharacterSheetView, the BE enum's own name) to avoid
// colliding with the CharacterSheetView page component.
export type SkillPanel = "COMBAT" | "EXPLORATION" | "SOCIAL";
export type AlignmentEnum =
  | "LAWFUL_GOOD"
  | "NEUTRAL_GOOD"
  | "CHAOTIC_GOOD"
  | "LAWFUL_NEUTRAL"
  | "TRUE_NEUTRAL"
  | "CHAOTIC_NEUTRAL"
  | "LAWFUL_EVIL"
  | "NEUTRAL_EVIL"
  | "CHAOTIC_EVIL";
export type DamageTypes =
  | "ACID"
  | "BLUDGEONING"
  | "COLD"
  | "FIRE"
  | "FORCE"
  | "LIGHTNING"
  | "NECROTIC"
  | "PIERCING"
  | "POISON"
  | "PSYCHIC"
  | "RADIANT"
  | "SLASHING"
  | "THUNDER";
export type Conditions =
  | "BLINDED"
  | "CHARMED"
  | "DEAFENED"
  | "EXHAUSTION"
  | "FRIGHTENED"
  | "GRAPPLED"
  | "INCAPACITATED"
  | "INVISIBLE"
  | "PARALYZED"
  | "PETRIFIED"
  | "POISONED"
  | "PRONE"
  | "RESTRAINED"
  | "STUNNED"
  | "UNCONSCIOUS";
export type Defendables = DamageTypes | Conditions;
export type DefenseTypes = "RESISTANCE" | "IMMUNITY" | "VULNERABILITY";

export interface SpellClassDTO {
  id: number;
  name: string;
  spellcastingAbility: Ability;
  spellSaveDC: number;
  spellAttackBonus: number;
}

export interface ClassDTO {
  id: number;
  classDefinitionId: number | null;
  className: string | null;
  hitDie: Die | null;
  level: number;
  spellcasting: SpellClassDTO[];
}

export interface CharacterSkillDTO {
  id: number;
  skillDefinitionId: number;
  skillName: string;
  mainAbility: Ability;
  modifier: number;
  proficiency: ProficencyLevel;
  disadvantage: boolean;
  views: SkillPanel[];
}

export interface DefenseEntryDTO {
  defenseType: DefenseTypes;
  defendable: Defendables;
}

export interface CharacterDTO {
  id: number;
  campaignId: number;
  ownerId: number;

  name: string;
  species: string;
  background: string;
  gender: string;
  age: string;
  size: SizeEnum | null;
  height: string;
  weight: string;
  alignment: AlignmentEnum | null;
  faith: string;
  skin: string;
  eyes: string;
  hair: string;

  strength: number;
  dexterity: number;
  constitution: number;
  intelligence: number;
  wisdom: number;
  charisma: number;

  savingThrowStrength: number;
  savingThrowDexterity: number;
  savingThrowConstitution: number;
  savingThrowIntelligence: number;
  savingThrowWisdom: number;
  savingThrowCharisma: number;
  savingThrowStrengthProficient: boolean;
  savingThrowDexterityProficient: boolean;
  savingThrowConstitutionProficient: boolean;
  savingThrowIntelligenceProficient: boolean;
  savingThrowWisdomProficient: boolean;
  savingThrowCharismaProficient: boolean;
  savingThrowModifiers: string | null;
  proficiencyBonus: number;

  skills: CharacterSkillDTO[];
  classes: ClassDTO[];

  maxHp: number;
  currentHp: number;
  tempHp: number;
  initiative: number;
  armorClass: number;
  defenses: DefenseEntryDTO[];

  walkingSpeed: number;
  climbingSpeed: number;
  swimmingSpeed: number;
  flyingSpeed: number;
  burrowingSpeed: number;

  darkvision: number;
  truesight: number;
  tremorsense: number;

  passivePerception: number;
  passiveInsight: number;
  passiveInvestigation: number;

  heroicInspiration: boolean;
  deathSaveSuccesses: number;
  deathSaveFailures: number;
  conditions: Conditions[];
  strain: number;
  tenacity: number;

  armorProficiencies: string;
  weaponProficiencies: string;
  toolProficiencies: string;
  languages: string;

  copper: number;
  silver: number;
  gold: number;
  electrum: number;
  platinum: number;
  carriedWeight: number;
  encumberedWeight: number;
  pushWeight: number;
  items: string;
  attunedItems: string;

  manualReview: boolean;
  manualReviewReason: string | null;
}
