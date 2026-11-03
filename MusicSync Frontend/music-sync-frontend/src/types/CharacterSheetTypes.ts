// src/types/CharacterSheetTypes.ts
// Type-only, so the circular import with SpellsTypes.ts/ClassesTypes.ts
// (both of which reach back into this file) is harmless -- same precedent
// as SpellsTypes.ts's own import of ClassesTypes' Die.
//
// `Die` below (this file's own) is a class's HIT die -- d6/d8/d10/d12, never
// "NONE". `DamageDie` (aliased from ClassesTypes' `Die`) mirrors the
// backend's separate `DamageDie` enum -- a damage die, which CAN be "NONE"
// (flat damage only). They mean different things and are not the same type,
// despite the shared backend-ish name; keep the alias rather than merging
// them.
import type { Die as DamageDie, RegainAt, SpellAccessType } from "./ClassesTypes";
import type { SpellDTO, SpellDurationUnit } from "./SpellsTypes";
import type { CreatureType } from "@/types/SpeciesTypes";
import type { CharacterFeatDTO } from "@/types/FeatsTypes";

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

// MUSYNC-257. Why a condition is applied, and where an immunity comes from.
// Both mirror backend enums; both are null exactly when their flag is false.
export type ConditionSource = "MANUAL" | "FEATURE";
export type ConditionImmunitySource = "DEFENSE" | "FEATURE";

// One row per condition in the Conditions window (character-sheet-api.md
// §4a). The backend sends every condition, applied or not, EXCEPT
// EXHAUSTION -- so this array is the authoritative list of what the window
// shows, and the frontend never needs its own copy of the vocabulary.
export interface CharacterConditionDTO {
  condition: Conditions;
  applied: boolean;
  source: ConditionSource | null;
  sourceFeatureId: number | null;
  sourceFeatureName: string | null;
  sourceClassName: string | null;
  immune: boolean;
  immuneSource: ConditionImmunitySource | null;
}

// Global reference data (character-sheet-api.md §4c). Unlike the projection
// above, this one DOES include EXHAUSTION -- it describes the vocabulary.
export interface ConditionDefinitionDTO {
  condition: Conditions;
  label: string;
  description: string;
}

export type Defendables = DamageTypes | Conditions;
export type DefenseTypes = "RESISTANCE" | "IMMUNITY" | "VULNERABILITY";

// MUSYNC-118/119/120: armorProficiencies/weaponProficiencies/
// toolProficiencies/languages moved from comma-joined free text to arrays of
// these enum constants (see the ⚠️ Breaking change callout in the backend
// contract, docs/contracts/character-sheet-api.md).
export type ArmorProficiency = "HEAVY_ARMOR" | "MEDIUM_ARMOR" | "LIGHT_ARMOR" | "SHIELDS";
export type WeaponProficiency =
  | "MARTIAL_WEAPONS"
  | "SIMPLE_WEAPONS"
  | "CLUB"
  | "DAGGER"
  | "GREATCLUB"
  | "HANDAXE"
  | "JAVELIN"
  | "LIGHT_HAMMER"
  | "MACE"
  | "QUARTERSTAFF"
  | "SICKLE"
  | "SPEAR"
  | "CROSSBOW_LIGHT"
  | "DART"
  | "SHORTBOW"
  | "SLING"
  | "BATTLEAXE"
  | "FLAIL"
  | "GLAIVE"
  | "GREATAXE"
  | "GREATSWORD"
  | "HALBERD"
  | "LANCE"
  | "LONGSWORD"
  | "MAUL"
  | "MORNINGSTAR"
  | "PIKE"
  | "RAPIER"
  | "SCIMITAR"
  | "SHORTSWORD"
  | "TRIDENT"
  | "WAR_PICK"
  | "WARHAMMER"
  | "WHIP"
  | "BLOWGUN"
  | "CROSSBOW_HAND"
  | "CROSSBOW_HEAVY"
  | "LONGBOW"
  | "NET";
export type ToolProficiency =
  | "ALCHEMISTS_SUPPLIES"
  | "BREWERS_SUPPLIES"
  | "CALLIGRAPHERS_SUPPLIES"
  | "CARPENTERS_TOOLS"
  | "CARTOGRAPHERS_TOOLS"
  | "COBBLERS_TOOLS"
  | "COOKS_UTENSILS"
  | "GLASSBLOWERS_TOOLS"
  | "JEWELERS_TOOLS"
  | "LEATHERWORKERS_TOOLS"
  | "MASONS_TOOLS"
  | "PAINTERS_SUPPLIES"
  | "POTTERS_TOOLS"
  | "SMITHS_TOOLS"
  | "TINKERS_TOOLS"
  | "WEAVERS_TOOLS"
  | "WOODCARVERS_TOOLS"
  | "DICE_SET"
  | "PLAYING_CARD_SET"
  | "BAGPIPES"
  | "DRUM"
  | "DULCIMER"
  | "FLUTE"
  | "LUTE"
  | "LYRE"
  | "HORN"
  | "PAN_FLUTE"
  | "SHAWM"
  | "VIOL"
  | "NAVIGATORS_TOOLS"
  | "THIEVES_TOOLS"
  | "HERBALISM_KIT"
  | "DISGUISE_KIT"
  | "FORGERY_KIT"
  | "POISONERS_KIT"
  | "VEHICLES_LAND"
  | "VEHICLES_WATER"
  | "DRAGONCHESS_SET"
  | "THREE_DRAGON_ANTE_SET";
export type Language =
  | "COMMON"
  | "DWARVISH"
  | "ELVISH"
  | "GIANT"
  | "GNOMISH"
  | "GOBLIN"
  | "HALFLING"
  | "ORC"
  | "ABYSSAL"
  | "CELESTIAL"
  | "DEEP_SPEECH"
  | "DRACONIC"
  | "INFERNAL"
  | "PRIMORDIAL"
  | "SYLVAN"
  | "UNDERCOMMON"
  | "DRUIDIC"
  | "THIEVES_CANT";

// MUSYNC-250: the enum constant -> PHB display name maps served by
// GET /proficiencies/labels. Global reference data, identical for every
// character. Deliberately typed as an open Record rather than
// Record<WeaponProficiency, string>: the backend enums grow ahead of these
// unions (ToolProficiency gained HERBALISM_KIT after the first release),
// and a constant this client has never heard of must still be renderable
// -- see proficiencyLabel's fallback in specialProficienciesUtils.
export interface ProficiencyLabelsDTO {
  armorProficiencies: Record<string, string>;
  weaponProficiencies: Record<string, string>;
  toolProficiencies: Record<string, string>;
  languages: Record<string, string>;
}

export interface SpellClassDTO {
  id: number;
  name: string;
  spellcastingAbility: Ability;
  spellSaveDC: number;
  spellAttackBonus: number;
}

// class-model-merge: classId is this class entry's link to a Class from
// ClassesTypes -- global (SRD) or this campaign's own homebrew, both the
// same entity since the merge. Replaces classDefinitionId (which only ever
// pointed at a campaign class).
export interface ClassDTO {
  id: number;
  classId: number | null;
  className: string | null;
  hitDie: Die | null;
  level: number;
  firstClass: boolean;
  spellcasting: SpellClassDTO[];
}

// Every field MUSYNC-134's Modifications epic covers is returned through this
// wrapper instead of a bare number: `value` is the calculated result with all
// Modifications already applied, and `modifications` lists what was applied.
// `modifications` is always a list, never null -- and is empty on every
// response today, since no Modification producer (Passives, manual edits)
// exists yet. The shape is final; the data behind it isn't there yet.
export type ModificationType = "BONUS" | "SET_BASE" | "OVERRIDE";
export type ModificationOrigin = "PASSIVE" | "MANUAL";

export interface ModificationDTO {
  type: ModificationType;
  origin: ModificationOrigin;
  value: number;
  label: string;
}

export interface ModifiedValueDTO {
  value: number;
  modifications: ModificationDTO[];
}

export type SpeedType = "WALKING" | "SWIMMING" | "CLIMBING" | "FLYING" | "BURROWING";
export type SenseType = "DARKVISION" | "BLINDSIGHT" | "TREMORSENSE" | "TRUESIGHT";

// speeds[]/senses[] carry `type` alongside the ModifiedValue fields rather than
// nesting the wrapper. Both lists are sparse -- a type appears only if the
// character actually has it, never as a zero-value entry -- so `[]` is a
// normal response, not an empty state to treat as an error. An entry that is
// present always has a real `value`; there's no null case per entry.
export interface SpeedEntryDTO {
  type: SpeedType;
  value: number;
  modifications: ModificationDTO[];
}

export interface SenseEntryDTO {
  type: SenseType;
  value: number;
  modifications: ModificationDTO[];
}

export interface CharacterSkillDTO {
  id: number;
  skillDefinitionId: number;
  skillName: string;
  // mainAbility and governingAbility are two different fields, not a rename --
  // both stay on the response. mainAbility comes from the shared
  // SkillDefinition row: the rulebook default for that skill, identical for
  // every character who has it (Stealth is always DEX).
  mainAbility: Ability;
  // governingAbility is per-character: seeded from mainAbility at import, but
  // independently changeable afterward, since a feat or class feature can let
  // one character use a different ability for a skill than the book default.
  // This is the one `modifier` is actually calculated from.
  governingAbility: Ability;
  // Calculated on demand (governingAbility's modifier + a proficiency-scaled
  // bonus + Modifications), never persisted. Null iff this character's score
  // for governingAbility was never imported -- distinct from a real 0.
  modifier: ModifiedValueDTO | null;
  proficiency: ProficencyLevel;
  disadvantage: boolean;
  views: SkillPanel[];
}

export interface DefenseEntryDTO {
  defenseType: DefenseTypes;
  defendable: Defendables;
}

// Part C2: mirrors BackgroundFeatureDTO.
export interface BackgroundFeatureDTO {
  name: string;
  description: string;
}

export interface CharacterDTO {
  id: number;
  campaignId: number;
  ownerId: number;

  name: string;
  species: string;
  // Species D9/D11: the linked species (species above is the raw PDF text).
  speciesId?: number | null;
  linkedSpeciesName?: string | null;
  creatureType?: CreatureType | null;
  speciesSpellcastingAbility?: Ability | null;
  // Feats D18: read-only. Optional so fixtures and older payloads compile.
  feats?: CharacterFeatDTO[];
  background: string;
  // Part C2: the linked background's granted parts and picked options; empty
  // without a link. Optional so fixtures and older payloads compile.
  backgroundFeatures?: BackgroundFeatureDTO[];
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

  strength: ModifiedValueDTO | null;
  dexterity: ModifiedValueDTO | null;
  constitution: ModifiedValueDTO | null;
  intelligence: ModifiedValueDTO | null;
  wisdom: ModifiedValueDTO | null;
  charisma: ModifiedValueDTO | null;

  savingThrowStrength: ModifiedValueDTO | null;
  savingThrowDexterity: ModifiedValueDTO | null;
  savingThrowConstitution: ModifiedValueDTO | null;
  savingThrowIntelligence: ModifiedValueDTO | null;
  savingThrowWisdom: ModifiedValueDTO | null;
  savingThrowCharisma: ModifiedValueDTO | null;
  savingThrowStrengthProficient: boolean;
  savingThrowDexterityProficient: boolean;
  savingThrowConstitutionProficient: boolean;
  savingThrowIntelligenceProficient: boolean;
  savingThrowWisdomProficient: boolean;
  savingThrowCharismaProficient: boolean;
  proficiencyBonus: ModifiedValueDTO;

  skills: CharacterSkillDTO[];
  classes: ClassDTO[];

  maxHp: ModifiedValueDTO | null;
  currentHp: number;
  tempHp: number;
  initiative: ModifiedValueDTO | null;
  armorClass: ModifiedValueDTO | null;
  defenses: DefenseEntryDTO[];

  // Replaced the old walking/climbing/swimming/flying/burrowing and
  // darkvision/truesight/tremorsense columns. Both are sparse -- a type is
  // present only if the character has it, so `[]` is normal, not an error.
  // Senses gained BLINDSIGHT, which the old flat-column model never had.
  speeds: SpeedEntryDTO[];
  senses: SenseEntryDTO[];

  passivePerception: ModifiedValueDTO | null;
  passiveInsight: ModifiedValueDTO | null;
  passiveInvestigation: ModifiedValueDTO | null;

  heroicInspiration: boolean;
  deathSaveSuccesses: number;
  deathSaveFailures: number;
  conditions: Conditions[];
  strain: number;
  tenacity: number;

  armorProficiencies: ArmorProficiency[];
  weaponProficiencies: WeaponProficiency[];
  toolProficiencies: ToolProficiency[];
  languages: Language[];

  copper: number;
  silver: number;
  gold: number;
  electrum: number;
  platinum: number;
  carriedWeight: number;
  // null iff STR is unknown
  carryingCapacity: number | null;
  pushDragLift: number | null;
  items: string;
  attunedItems: string;

  manualReview: boolean;
  manualReviewReason: string | null;
}

// ---------------------------------------------------------------------------
// Spellbook (character-sheet Spells tab, spells-e3/e4). Mirrors the backend's
// SpellbookDTO family field by field -- see SpellbookAssembler. GET
// .../characters/{characterId}/spellbook returns one of these.
// ---------------------------------------------------------------------------

export interface SpellSlots {
  slotsByLevel: number[];          // int[]; index 0 is 1st-level slots
  pactSlots: number | null;
  pactSlotLevel: number | null;
}

export interface SpellcastingValues {
  saveDC: number | null;
  attackBonus: number | null;
  calculated: boolean;
}

export interface SpellBudget {
  maxCantrips: number | null;
  maxSpells: number | null;
  prepared: boolean;               // this class prepares (vs knows) its spells
}

export interface SpellbookClass {
  classId: number;
  className: string;
  spellcastingAbility: Ability | null;
  spellcasting: SpellcastingValues | null;
  budget: SpellBudget | null;
  preparedCantrips: number;
  preparedSpells: number;
}

// The spell's values in effect at `castLevel`. Only cantrips carry one; see
// SpellbookAssembler. A null column means "the spell has no value here",
// never zero.
export interface ResolvedUpcast {
  dieAmount: number | null;
  dieType: DamageDie | null;
  flatDamage: number | null;
  quantityOfCasts: number | null;
  targetCount: number | null;
  duration: number | null;
  durationUnit: SpellDurationUnit | null;
  areaSize: number | null;
  concentration: boolean | null;
}

// One spell as it sits in one class's book (spells-e4 Amendment A1). A
// prepared spell appears in BOTH `Spellbook.available` (`prepared: true`)
// AND `Spellbook.prepared` -- `available` never loses an entry when it's
// prepared. Identify an entry by (spell.id, classId), never spell.id alone:
// one spell held through two classes is two entries.
export interface SpellbookEntry {
  spell: SpellDTO;
  classId: number | null;          // null for a legacy class-less row (A4)
  className: string | null;
  prepared: boolean;
  castLevel: number;
  resolved: ResolvedUpcast | null;
  unlisted: boolean;               // on no reachable DM list (A3)
  changedByNonOwner: boolean;      // change trail (A5)
  changedByName: string | null;
  changedAt: string | null;        // ISO-8601 instant
}

export interface GrantedSpell {
  // Exactly one owner: a SpellEffect row, or (B3a P4) the pick of a spell
  // choice -- characterPickId for a class/subclass/species choice,
  // characterFeatPickId for a feat's. A picked row has spellEffectId null.
  spellEffectId: number | null;
  characterPickId: number | null;
  characterFeatPickId: number | null;
  spellId: number;
  spellName: string;
  spellLevel: number;
  accessType: SpellAccessType;
  // A picked spell of an at-will choice (PERMANENT, no counter).
  atWill: boolean;
  // What the source casts with; each can be null on its own (the ability
  // can be set while the numbers are null, and the numbers while the
  // ability is null for imported casters).
  ability: Ability | null;
  saveDc: number | null;
  attackBonus: number | null;
  useCost: number;
  maxUses: number | null;
  regainAt: RegainAt | null;
  used: number | null;
  featureName: string | null;
  sourceName: string;
  characterFeatId: number | null;
  featureId: number | null;
}

export interface Spellbook {
  slots: SpellSlots;
  classes: SpellbookClass[];
  prepared: SpellbookEntry[];
  available: SpellbookEntry[];
  granted?: GrantedSpell[];
  caster: boolean;                 // JSON key is "caster", NOT "isCaster"
}
