import { CharacterDTO, ModifiedValueDTO } from "@/types/CharacterSheetTypes";

// Every Modifications-epic field arrives wrapped as { value, modifications }.
// `modifications` is empty on every real response today -- no Modification
// producer exists yet -- so the default here matches what the API actually
// sends; pass a list explicitly to exercise the populated case.
export function modified(
  value: number,
  modifications: ModifiedValueDTO["modifications"] = [],
): ModifiedValueDTO {
  return { value, modifications };
}

// Gordon Tumbleweed, the exact example from the backend contract
// (docs/contracts/character-sheet-api.md) -- a real multiclass character
// with a mix of positive, zero, and negative ability/saving-throw modifiers.
// Shared across CharacterSheet test files so a field added to CharacterDTO
// only needs updating in one place.
export function buildCharacterDTO(overrides: Partial<CharacterDTO> = {}): CharacterDTO {
  return {
    id: 1,
    campaignId: 7,
    ownerId: 5,
    name: "Gordon Tumbleweed",
    species: "Lightfoot Halfling",
    background: "Sailor",
    gender: "Female",
    age: "34",
    size: "SMALL",
    height: "2'10\"",
    weight: "35 lb.",
    alignment: "LAWFUL_NEUTRAL",
    faith: "Yondalla",
    skin: "Tan",
    eyes: "Hazel",
    hair: "Black",
    strength: modified(15),
    dexterity: modified(18),
    constitution: modified(14),
    intelligence: modified(10),
    wisdom: modified(12),
    charisma: modified(8),
    // Calculated totals: ability modifier + proficiency bonus (where proficient)
    // + Modifications. DEX is the proficient one -- +4 from an 18, +3 bonus.
    savingThrowStrength: modified(2),
    savingThrowDexterity: modified(7),
    savingThrowConstitution: modified(2),
    savingThrowIntelligence: modified(0),
    savingThrowWisdom: modified(1),
    savingThrowCharisma: modified(-1),
    savingThrowStrengthProficient: false,
    savingThrowDexterityProficient: true,
    savingThrowConstitutionProficient: false,
    savingThrowIntelligenceProficient: false,
    savingThrowWisdomProficient: false,
    savingThrowCharismaProficient: false,
    proficiencyBonus: modified(3),
    skills: [],
    classes: [
      { id: 4, classId: 4, className: "Cleric", hitDie: "D8", level: 5, firstClass: true, spellcasting: [] },
    ],
    maxHp: modified(83),
    currentHp: 83,
    tempHp: 0,
    initiative: modified(-2),
    armorClass: modified(19),
    defenses: [],
    // Sparse -- only the types this character actually has.
    speeds: [
      { type: "WALKING", value: 45, modifications: [] },
      { type: "SWIMMING", value: 70, modifications: [] },
    ],
    senses: [{ type: "DARKVISION", value: 60, modifications: [] }],
    passivePerception: modified(13),
    passiveInsight: modified(11),
    passiveInvestigation: modified(10),
    heroicInspiration: false,
    deathSaveSuccesses: 0,
    deathSaveFailures: 0,
    conditions: [],
    strain: 0,
    tenacity: 10,
    armorProficiencies: ["LIGHT_ARMOR", "MEDIUM_ARMOR"],
    weaponProficiencies: ["SIMPLE_WEAPONS", "MARTIAL_WEAPONS"],
    toolProficiencies: ["THIEVES_TOOLS"],
    languages: ["COMMON", "ELVISH"],
    copper: 0,
    silver: 0,
    gold: 120,
    electrum: 0,
    platinum: 0,
    carriedWeight: 45,
    carryingCapacity: 150,
    pushDragLift: 300,
    items: "",
    attunedItems: "",
    manualReview: false,
    manualReviewReason: null,
    ...overrides,
  };
}
