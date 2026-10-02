import type {
  CatalogClass,
  CatalogSkill,
  CatalogSpecies,
  CharacterCatalog,
  CharacterDraft,
  CharacterEditorData,
  PickDraft,
} from "@/types/CharacterEditorTypes";
import type { AdjustableValue, FeatureDTO, MainAbility, PassiveDTO, SelectionType } from "@/types/ClassesTypes";
import type { PickContext } from "@/pages/CharacterEditor/editorFields";
import { openChoices, proficientSkillIds } from "@/pages/CharacterEditor/picks";

// Shared catalogue for the character editor tests:
// Fighter (subclass at 3: Champion), Wizard (subclass at 2: Evoker),
// Commoner (no subclass choice); Dwarf (parent) > Hill Dwarf (leaf, Medium),
// Changeling (leaf, Small or Medium). buildPickCatalog() adds a Rogue and
// the species Variant Human and Half-Elf.
// The choices (character creation B1) are listed at FEATURES below.
export function buildCatalogClass(overrides: Partial<CatalogClass> = {}): CatalogClass {
  return {
    id: 1,
    name: "Fighter",
    homebrew: false,
    hitDie: "D10",
    subclassChoiceLevel: 3,
    replacedById: null,
    features: [],
    subclasses: [{ id: 11, name: "Champion", homebrew: false, features: [] }],
    ...overrides,
  };
}

export function buildCatalogSpecies(overrides: Partial<CatalogSpecies> = {}): CatalogSpecies {
  return {
    id: 21,
    name: "Hill Dwarf",
    homebrew: false,
    parentId: 20,
    selectable: true,
    sizes: ["MEDIUM"],
    features: [],
    ...overrides,
  };
}

export function buildFeature(overrides: Partial<FeatureDTO> = {}): FeatureDTO {
  return {
    id: 900,
    kind: "GRANTED",
    name: "Feature",
    level: 1,
    description: "",
    maxUses: null,
    regainAt: null,
    actions: [],
    passives: [],
    options: [],
    pickCounts: [],
    ...overrides,
  };
}

// A CHOICE at `level`; pickCounts maps a level to its pick count.
export function buildChoice(
  id: number,
  name: string,
  level: number,
  selectionType: SelectionType,
  pickCounts: Record<number, number>,
  overrides: Partial<FeatureDTO> = {},
): FeatureDTO {
  return buildFeature({
    id,
    kind: "CHOICE",
    name,
    level,
    selectionType,
    pickCounts: Object.entries(pickCounts).map(([atLevel, picks]) => ({ level: Number(atLevel), picks })),
    ...overrides,
  });
}

// An OPTION of a choice; `nested` are the choices it opens when picked (B12).
export function buildOption(id: number, name: string, level: number, nested: FeatureDTO[] = []): FeatureDTO {
  return buildFeature({ id, kind: "OPTION", name, level, options: nested });
}

// A passive granting proficiency in one skill.
export function buildSkillGrant(id: number, skillDefinitionId: number, firstClassOnly = false): PassiveDTO {
  return {
    id,
    name: "Grant",
    description: "",
    requiresAttunement: false,
    effects: [{
      id,
      effectType: "PROFICIENCY",
      category: "SKILL",
      value: null,
      skillDefinitionId,
      level: "FULL",
      firstClassOnly,
    }],
  };
}

const ALL_ABILITIES: MainAbility[] = ["STR", "DEX", "CON", "INT", "WIS", "CHA"];

// A score-increase ABILITY choice of 2 picks from `abilities` (B2a).
export function buildScoreChoice(
  id: number,
  name: string,
  level: number,
  abilities: MainAbility[] = ALL_ABILITIES,
  allowRepeat = false,
): FeatureDTO {
  return buildChoice(id, name, level, "ABILITY", { [level]: 2 }, {
    abilityPurpose: "SCORE_INCREASE",
    abilities,
    allowRepeat,
  });
}

// A passive with one flat BONUS per score, e.g. { CONSTITUTION: 2 }.
export function buildScoreBonuses(id: number, bonuses: Partial<Record<AdjustableValue, number>>): PassiveDTO {
  return {
    id,
    name: "Ability Score Increase",
    description: "",
    requiresAttunement: false,
    effects: Object.entries(bonuses).map(([adjustableValue, flatValue], i) => ({
      id: id * 10 + i,
      effectType: "MODIFICATION",
      targetType: "ADJUSTABLE_VALUE",
      adjustableValue: adjustableValue as AdjustableValue,
      skillDefinitionId: null,
      savingThrowAbility: null,
      speedType: null,
      senseType: null,
      type: "BONUS",
      valueSource: "FLAT",
      flatValue,
      sourceAbility: null,
      label: "",
    })),
  };
}

// The catalogue's standard skills.
export const SKILLS = { athletics: 1, arcana: 2, history: 3, insight: 4, perception: 5, stealth: 6 } as const;

// The ids of the catalogue's choice features and options.
export const FEATURES = {
  // Fighter
  fightingStyle: 101, // OPTIONS, level 1, 1 pick
  archery: 102,
  defense: 103,
  maneuvers: 104, // OPTIONS, level 3, 2 picks
  parry: 105,
  riposte: 106,
  fighterSkills: 107, // SKILL, first class only, 2 picks of Athletics/History/Insight
  abilityScoreImprovement: 108, // OPTIONS, level 4, 1 pick
  asiScores: 109, // nests asiScoresChoice
  asiScoresChoice: 110, // ABILITY, score increase, all six, repeat allowed, 2 picks
  asiFeat: 111, // nests asiFeatChoice
  asiFeatChoice: 112, // FEAT: a later part
  // Fighter (buildPickCatalog only)
  laterChoice: 117, // level 4; deferred (P4): both options nest a choice of a later part
  laterFeat: 118,
  laterFeatChoice: 119,
  laterSpells: 120,
  laterSpellsChoice: 121,
  // Champion
  additionalTraining: 113, // OPTIONS, level 3, 1 pick
  scholar: 114, // nests scholarSkill
  scholarSkill: 115, // SKILL, any, 1 pick
  artisan: 116,
  // Rogue (buildPickCatalog only)
  rogueSkills: 140, // SKILL, first class only, 4 picks of Stealth/Perception/Athletics/Insight
  expertise: 141, // SKILL, EXPERTISE, requires proficiency, 2 picks (4 from level 6)
  multiclassSkill: 142, // SKILL, any, multiclass only, 1 pick
  // Hill Dwarf
  toolChoice: 130, // TOOL, 1 pick of SMITHS_TOOLS/MASONS_TOOLS
  keenSenses: 131, // GRANTED: proficiency in Perception
  dwarfScores: 132, // GRANTED (buildPickCatalog only): CON +2, WIS +1
  // Variant Human, Half-Elf (buildPickCatalog only)
  variantScores: 180, // ABILITY, score increase, all six, no repeat, 2 picks
  halfElfScores: 181, // ABILITY, score increase, all but CHA, no repeat, 2 picks
} as const;

// The species buildPickCatalog() adds.
export const VARIANT_HUMAN = 23;
export const HALF_ELF = 24;

function buildSkills(): CatalogSkill[] {
  return [
    { id: SKILLS.athletics, name: "Athletics" },
    { id: SKILLS.arcana, name: "Arcana" },
    { id: SKILLS.history, name: "History" },
    { id: SKILLS.insight, name: "Insight" },
    { id: SKILLS.perception, name: "Perception" },
    { id: SKILLS.stealth, name: "Stealth" },
  ];
}

function fighterFeatures(): FeatureDTO[] {
  return [
    buildChoice(FEATURES.fightingStyle, "Fighting Style", 1, "OPTIONS", { 1: 1 }, {
      options: [buildOption(FEATURES.archery, "Archery", 1), buildOption(FEATURES.defense, "Defense", 1)],
    }),
    buildChoice(FEATURES.maneuvers, "Maneuvers", 3, "OPTIONS", { 3: 2 }, {
      options: [buildOption(FEATURES.parry, "Parry", 3), buildOption(FEATURES.riposte, "Riposte", 3)],
    }),
    buildChoice(FEATURES.fighterSkills, "Skills", 1, "PROFICIENCY", { 1: 2 }, {
      proficiencyCategory: "SKILL",
      classScope: "FIRST_CLASS",
      allowedSkillIds: [SKILLS.athletics, SKILLS.history, SKILLS.insight],
    }),
    buildChoice(FEATURES.abilityScoreImprovement, "Ability Score Improvement", 4, "OPTIONS", { 4: 1 }, {
      options: [
        buildOption(FEATURES.asiScores, "Ability Score Increase", 4, [
          buildScoreChoice(FEATURES.asiScoresChoice, "Abilities", 4, ALL_ABILITIES, true),
        ]),
        buildOption(FEATURES.asiFeat, "Feat", 4, [
          buildChoice(FEATURES.asiFeatChoice, "Feat", 4, "FEAT", { 4: 1 }),
        ]),
      ],
    }),
  ];
}

// P4: every option nests a choice of a later part, so the choice waits.
function laterChoice(): FeatureDTO {
  return buildChoice(FEATURES.laterChoice, "Later", 4, "OPTIONS", { 4: 1 }, {
    options: [
      buildOption(FEATURES.laterFeat, "Feat", 4, [
        buildChoice(FEATURES.laterFeatChoice, "Feat", 4, "FEAT", { 4: 1 }),
      ]),
      buildOption(FEATURES.laterSpells, "Spells", 4, [
        buildChoice(FEATURES.laterSpellsChoice, "Spells", 4, "SPELLS", { 4: 1 }),
      ]),
    ],
  });
}

function championFeatures(): FeatureDTO[] {
  return [
    buildChoice(FEATURES.additionalTraining, "Additional Training", 3, "OPTIONS", { 3: 1 }, {
      options: [
        buildOption(FEATURES.scholar, "Scholar", 3, [
          buildChoice(FEATURES.scholarSkill, "Scholar's Skill", 3, "PROFICIENCY", { 3: 1 }, {
            proficiencyCategory: "SKILL",
          }),
        ]),
        buildOption(FEATURES.artisan, "Artisan", 3),
      ],
    }),
  ];
}

function rogueFeatures(): FeatureDTO[] {
  return [
    buildChoice(FEATURES.rogueSkills, "Skills", 1, "PROFICIENCY", { 1: 4 }, {
      proficiencyCategory: "SKILL",
      classScope: "FIRST_CLASS",
      allowedSkillIds: [SKILLS.stealth, SKILLS.perception, SKILLS.athletics, SKILLS.insight],
    }),
    buildChoice(FEATURES.expertise, "Expertise", 1, "PROFICIENCY", { 1: 2, 6: 4 }, {
      proficiencyCategory: "SKILL",
      proficiencyLevel: "EXPERTISE",
      requiresProficiency: true,
    }),
    buildChoice(FEATURES.multiclassSkill, "multiclass-skill", 1, "PROFICIENCY", { 1: 1 }, {
      proficiencyCategory: "SKILL",
      classScope: "MULTICLASS",
    }),
  ];
}

function hillDwarfFeatures(): FeatureDTO[] {
  return [
    buildChoice(FEATURES.toolChoice, "Tool Proficiency", 1, "PROFICIENCY", { 1: 1 }, {
      proficiencyCategory: "TOOL",
      allowedValues: ["SMITHS_TOOLS", "MASONS_TOOLS"],
    }),
    buildFeature({
      id: FEATURES.keenSenses,
      name: "Keen Senses",
      passives: [buildSkillGrant(1, SKILLS.perception)],
    }),
  ];
}

export function buildCatalog(): CharacterCatalog {
  return {
    classes: [
      buildCatalogClass({
        features: fighterFeatures(),
        subclasses: [{ id: 11, name: "Champion", homebrew: false, features: championFeatures() }],
      }),
      buildCatalogClass({
        id: 2,
        name: "Wizard",
        hitDie: "D6",
        subclassChoiceLevel: 2,
        subclasses: [{ id: 12, name: "Evoker", homebrew: false, features: [] }],
      }),
      buildCatalogClass({ id: 3, name: "Commoner", subclassChoiceLevel: null, subclasses: [] }),
    ],
    species: [
      buildCatalogSpecies({ id: 20, name: "Dwarf", parentId: null, selectable: false }),
      buildCatalogSpecies({ features: hillDwarfFeatures() }),
      buildCatalogSpecies({ id: 22, name: "Changeling", parentId: null, sizes: ["SMALL", "MEDIUM"] }),
    ],
    skills: buildSkills(),
  };
}

// buildCatalog() plus a Rogue (id 5, no subclasses) for the multiclass and
// Expertise rules, and for the ability picks (B2a): a deferred choice on the
// Fighter, the Hill Dwarf's fixed score bonuses, and the leaf species Variant
// Human and Half-Elf with a score-increase choice each.
export function buildPickCatalog(): CharacterCatalog {
  const catalog = buildCatalog();
  catalog.classes[0].features.push(laterChoice());
  catalog.classes.push(
    buildCatalogClass({ id: 5, name: "Rogue", hitDie: "D8", features: rogueFeatures(), subclasses: [] }),
  );
  catalog.species[1].features.push(buildFeature({
    id: FEATURES.dwarfScores,
    name: "Ability Score Increase",
    passives: [buildScoreBonuses(2, { CONSTITUTION: 2, WISDOM: 1 })],
  }));
  catalog.species.push(
    buildCatalogSpecies({
      id: VARIANT_HUMAN,
      name: "Variant Human",
      parentId: null,
      features: [buildScoreChoice(FEATURES.variantScores, "Ability Score Increase", 1)],
    }),
    buildCatalogSpecies({
      id: HALF_ELF,
      name: "Half-Elf",
      parentId: null,
      features: [
        buildScoreChoice(FEATURES.halfElfScores, "Ability Score Increase", 1, ["STR", "DEX", "CON", "INT", "WIS"]),
      ],
    }),
  );
  return catalog;
}

// One pick entry; the lists a test doesn't name stay empty.
export function buildPick(featureId: number, lists: Partial<Omit<PickDraft, "featureId">> = {}): PickDraft {
  return { featureId, optionIds: [], values: [], skillIds: [], abilities: [], ...lists };
}

// A draft that passes every rule against buildCatalog().
export function buildValidDraft(overrides: Partial<CharacterDraft> = {}): CharacterDraft {
  return {
    name: "Ivy",
    age: "",
    faith: "",
    hair: "",
    skin: "",
    eyes: "",
    height: "",
    weight: "",
    gender: "",
    alignment: null,
    abilities: { STR: 10, DEX: 12, CON: 14, INT: 8, WIS: 13, CHA: 15 },
    classes: [{ classId: 1, level: 3, subclassId: 11 }],
    speciesId: 21,
    size: null,
    picks: [],
    ...overrides,
  };
}

export function buildEditorData(overrides: Partial<CharacterEditorData> = {}): CharacterEditorData {
  return {
    ...buildValidDraft(),
    id: 9,
    campaignId: 7,
    ownerId: 5,
    adjustments: [],
    unlinkedClassNames: [],
    proficientSkillIds: [],
    imported: false,
    featScoreIncreases: [],
    ...overrides,
  };
}

// The pick context of the Class and Species tabs for a draft, as the editor
// builds it. `onChange` is the spy of the test.
export function buildPickContext(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  overrides: Partial<PickContext> = {},
  baseline: number[] = [],
): PickContext {
  return {
    open: openChoices(draft, catalog),
    picks: draft.picks,
    skills: catalog.skills ?? [],
    labels: null,
    proficient: (featureId) => proficientSkillIds(draft, catalog, baseline, featureId),
    errors: [],
    onChange: () => {},
    ...overrides,
  };
}
