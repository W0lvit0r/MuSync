import type {
  CatalogBackground,
  CatalogClass,
  CatalogFeat,
  CatalogSkill,
  CatalogSpecies,
  CatalogSpell,
  CatalogSpellLimit,
  CatalogSubclass,
  CharacterCatalog,
  CharacterDraft,
  CharacterEditorData,
  FeatDraft,
  PickDraft,
} from "@/types/CharacterEditorTypes";
import type { AdjustableValue, FeatureDTO, MainAbility, PassiveDTO, SelectionType } from "@/types/ClassesTypes";
import type { FeatPrerequisiteDTO } from "@/types/FeatsTypes";
import type { PickContext } from "@/pages/CharacterEditor/editorFields";
import type { FeatContext } from "@/pages/CharacterEditor/feats";
import type { SpellBlock } from "@/pages/CharacterEditor/classSpells";
import { openChoices, proficientSkillIds } from "@/pages/CharacterEditor/picks";

// Shared catalogue for the character editor tests:
// Fighter (subclass at 3: Champion), Wizard (subclass at 2: Evoker),
// Commoner (no subclass choice); Dwarf (parent) > Hill Dwarf (leaf, Medium),
// Changeling (leaf, Small or Medium). buildPickCatalog() adds a Rogue and
// the species Variant Human and Half-Elf.
// The choices (character creation B1) are listed at FEATURES below.
// A subclass that does not cast on its own.
export function buildCatalogSubclass(
  overrides: Partial<CatalogSubclass> & Pick<CatalogSubclass, "id" | "name">,
): CatalogSubclass {
  return {
    homebrew: false,
    features: [],
    spellcaster: false,
    spellLimits: [],
    preparedFormula: "NONE",
    spellcastingAbility: null,
    spellListClassId: null,
    ...overrides,
  };
}

// B3b P4: the 20 rows of a casting class or subclass, each level's numbers
// from `row`.
export function buildSpellLimits(row: (level: number) => Omit<CatalogSpellLimit, "level">): CatalogSpellLimit[] {
  return Array.from({ length: 20 }, (_, i) => ({ level: i + 1, ...row(i + 1) }));
}

export function buildCatalogClass(overrides: Partial<CatalogClass> = {}): CatalogClass {
  return {
    id: 1,
    name: "Fighter",
    homebrew: false,
    hitDie: "D10",
    subclassChoiceLevel: 3,
    replacedById: null,
    spellcaster: false,
    // No rows: the shared catalogue's classes get no spell block (B3b P3).
    spellLimits: [],
    preparedFormula: "NONE",
    spellcastingAbility: null,
    features: [],
    subclasses: [buildCatalogSubclass({ id: 11, name: "Champion" })],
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
    spellcaster: false,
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
  asiFeatChoice: 112, // FEAT, 1 pick (B2b)
  // Fighter (buildPickCatalog only)
  laterChoice: 117, // level 4; deferred (P4): both options nest a choice nobody picks
  laterBard: 118,
  laterBardCasting: 119, // ABILITY, spellcasting, one ability
  laterWizard: 120,
  laterWizardCasting: 121, // ABILITY, spellcasting, one ability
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

// P4: every option nests a choice nobody picks, so the choice waits. Since
// B3a that is only a one-ability spellcasting choice (the server fills it).
function laterChoice(): FeatureDTO {
  return buildChoice(FEATURES.laterChoice, "Later", 4, "OPTIONS", { 4: 1 }, {
    options: [
      buildOption(FEATURES.laterBard, "Bard", 4, [
        buildChoice(FEATURES.laterBardCasting, "Casting", 4, "ABILITY", { 4: 1 }, {
          abilityPurpose: "SPELLCASTING", abilities: ["CHA"],
        }),
      ]),
      buildOption(FEATURES.laterWizard, "Wizard", 4, [
        buildChoice(FEATURES.laterWizardCasting, "Casting", 4, "ABILITY", { 4: 1 }, {
          abilityPurpose: "SPELLCASTING", abilities: ["INT"],
        }),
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
        subclasses: [buildCatalogSubclass({ id: 11, name: "Champion", features: championFeatures() })],
      }),
      buildCatalogClass({
        id: 2,
        name: "Wizard",
        hitDie: "D6",
        subclassChoiceLevel: 2,
        spellcaster: true,
        subclasses: [buildCatalogSubclass({ id: 12, name: "Evoker", spellcaster: true })],
      }),
      buildCatalogClass({ id: 3, name: "Commoner", subclassChoiceLevel: null, subclasses: [] }),
    ],
    species: [
      buildCatalogSpecies({ id: 20, name: "Dwarf", parentId: null, selectable: false }),
      buildCatalogSpecies({ features: hillDwarfFeatures() }),
      buildCatalogSpecies({ id: 22, name: "Changeling", parentId: null, sizes: ["SMALL", "MEDIUM"] }),
    ],
    skills: buildSkills(),
    feats: [],
    backgrounds: [],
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
  return { featureId, optionIds: [], values: [], skillIds: [], abilities: [], spellIds: [], ...lists };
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
    feats: [],
    background: null,
    ...overrides,
  };
}

export function buildEditorData(overrides: Partial<CharacterEditorData> = {}): CharacterEditorData {
  return {
    ...buildValidDraft(),
    background: { backgroundId: null, replacements: [], equipmentItemIds: [] },
    id: 9,
    campaignId: 7,
    ownerId: 5,
    adjustments: [],
    unlinkedClassNames: [],
    proficientSkillIds: [],
    imported: false,
    featScoreIncreases: [],
    feats: [],
    storedProficiencies: { armor: [], weapons: [], tools: [] },
    importedSpellcasting: false,
    unlinkedClassLevels: 0,
    manualScoreBonuses: {},
    spellcastingAbilities: {},
    spellsChosenElsewhere: {},
    ...overrides,
  };
}

// ---- feats (character creation B2b) ----------------------------------------

// The catalogue feats of buildFeatCatalog() and the ids of their parts.
export const FEATS = {
  alert: 301, // no parts, no prerequisites
  resilient: 302, // "+1" to any score, 1 pick, grants the save
  skilled: 303, // skills or tools, 3 picks
  elementalAdept: 304, // repeatable; OPTIONS 1 of 5
  // OPTIONS: Wizard / Cleric, each nesting two cantrips and a 1st-level spell
  // of that class and a one-ability SPELLCASTING choice
  magicInitiate: 305,
  grappler: 306, // STR 13+
  warCaster: 307, // spellcasting
  mediumArmorMaster: 308, // proficiency with Medium Armor
  athlete: 309, // "+1" to STR or DEX
  moderatelyArmored: 310, // grants Medium Armor
  feyTouched: 311, // a spellcasting ability picked among INT / WIS / CHA (B3a)
  foreign: 399, // a homebrew feat of another campaign: never in the catalogue
} as const;

export const FEAT_PARTS = {
  resilientScore: 401,
  skilledPicks: 402,
  damageType: 403, // options 404-408
  acid: 404,
  cold: 405,
  fire: 406,
  spellList: 410,
  wizardList: 411, // nests wizardCantrips, wizardSpell, wizardCasting
  wizardCantrips: 412, // SPELLS: 2 Wizard cantrips
  wizardCasting: 413,
  clericList: 414, // nests clericCantrips, clericSpell, clericCasting
  clericCantrips: 415, // SPELLS: 2 Cleric cantrips
  clericCasting: 416,
  wizardSpell: 417, // SPELLS: 1 Wizard spell of 1st level
  clericSpell: 418, // SPELLS: 1 Cleric spell of 1st level
  athleteScore: 420,
  armorGrant: 421,
  feyCasting: 430, // ABILITY, spellcasting, INT / WIS / CHA, 1 pick
  variantFeat: 182, // Variant Human's FEAT choice, level 1
} as const;

function buildCatalogFeat(overrides: Partial<CatalogFeat> & Pick<CatalogFeat, "id" | "name">): CatalogFeat {
  return { homebrew: false, description: "", repeatable: false, prerequisites: [], features: [], ...overrides };
}

export function buildPrerequisite(overrides: Partial<FeatPrerequisiteDTO>): FeatPrerequisiteDTO {
  return {
    type: "TEXT",
    value: null,
    abilities: [],
    proficiencyCategory: null,
    proficiencyValue: null,
    requiredFeatId: null,
    text: null,
    ...overrides,
  };
}

// An option of Magic Initiate: a spell list nesting its cantrips, its
// 1st-level spell (both of the class `classId`) and its one-ability
// spellcasting choice.
function spellListOption(id: number, spellId: number, name: string, ability: MainAbility, classId: number): FeatureDTO {
  return buildOption(id, name, 1, [
    buildChoice(id + 1, "Cantrips", 1, "SPELLS", { 1: 2 }, { spellLevel: 0, spellClassId: classId }),
    buildChoice(spellId, "1st-level Spell", 1, "SPELLS", { 1: 1 }, {
      spellLevel: 1, spellClassId: classId, spellAccess: "LIMITED", spellUses: 1, spellRegainAt: "LONG_REST",
    }),
    buildChoice(id + 2, "Spellcasting Ability", 1, "ABILITY", { 1: 1 }, {
      abilityPurpose: "SPELLCASTING",
      abilities: [ability],
    }),
  ]);
}

function buildFeats(): CatalogFeat[] {
  const armorGrant: PassiveDTO = {
    id: 3,
    name: "Armor",
    description: "",
    requiresAttunement: false,
    effects: [{
      id: 3, effectType: "PROFICIENCY", category: "ARMOR", value: "MEDIUM_ARMOR",
      skillDefinitionId: null, level: null, firstClassOnly: false,
    }],
  };
  return [
    buildCatalogFeat({ id: FEATS.alert, name: "Alert" }),
    buildCatalogFeat({
      id: FEATS.resilient,
      name: "Resilient",
      features: [buildChoice(FEAT_PARTS.resilientScore, "Ability Score Increase", 1, "ABILITY", { 1: 1 }, {
        abilityPurpose: "SCORE_INCREASE", abilities: ALL_ABILITIES, grantsSavingThrow: true,
      })],
    }),
    buildCatalogFeat({
      id: FEATS.skilled,
      name: "Skilled",
      features: [buildChoice(FEAT_PARTS.skilledPicks, "Proficiencies", 1, "PROFICIENCY", { 1: 3 }, {
        proficiencyCategory: "SKILL", secondProficiencyCategory: "TOOL",
      })],
    }),
    buildCatalogFeat({
      id: FEATS.elementalAdept,
      name: "Elemental Adept",
      repeatable: true,
      features: [buildChoice(FEAT_PARTS.damageType, "Damage Type", 1, "OPTIONS", { 1: 1 }, {
        options: [
          buildOption(FEAT_PARTS.acid, "Acid", 1),
          buildOption(FEAT_PARTS.cold, "Cold", 1),
          buildOption(FEAT_PARTS.fire, "Fire", 1),
          buildOption(407, "Lightning", 1),
          buildOption(408, "Thunder", 1),
        ],
      })],
    }),
    buildCatalogFeat({
      id: FEATS.magicInitiate,
      name: "Magic Initiate",
      features: [buildChoice(FEAT_PARTS.spellList, "Spell List", 1, "OPTIONS", { 1: 1 }, {
        options: [
          spellListOption(FEAT_PARTS.wizardList, FEAT_PARTS.wizardSpell, "Wizard", "INT", SPELL_CLASSES.wizard),
          spellListOption(FEAT_PARTS.clericList, FEAT_PARTS.clericSpell, "Cleric", "WIS", SPELL_CLASSES.cleric),
        ],
      })],
    }),
    buildCatalogFeat({
      id: FEATS.grappler,
      name: "Grappler",
      prerequisites: [buildPrerequisite({ type: "MIN_ABILITY", value: 13, abilities: ["STR"] })],
    }),
    buildCatalogFeat({
      id: FEATS.warCaster,
      name: "War Caster",
      prerequisites: [buildPrerequisite({ type: "SPELLCASTING" })],
    }),
    buildCatalogFeat({
      id: FEATS.mediumArmorMaster,
      name: "Medium Armor Master",
      prerequisites: [buildPrerequisite({
        type: "PROFICIENCY", proficiencyCategory: "ARMOR", proficiencyValue: "MEDIUM_ARMOR",
      })],
    }),
    buildCatalogFeat({
      id: FEATS.athlete,
      name: "Athlete",
      features: [buildChoice(FEAT_PARTS.athleteScore, "Ability Score Increase", 1, "ABILITY", { 1: 1 }, {
        abilityPurpose: "SCORE_INCREASE", abilities: ["STR", "DEX"],
      })],
    }),
    buildCatalogFeat({
      id: FEATS.moderatelyArmored,
      name: "Moderately Armored",
      features: [buildFeature({ id: FEAT_PARTS.armorGrant, name: "Armor Training", passives: [armorGrant] })],
    }),
    buildCatalogFeat({
      id: FEATS.feyTouched,
      name: "Fey Touched",
      features: [buildChoice(FEAT_PARTS.feyCasting, "Spellcasting Ability", 1, "ABILITY", { 1: 1 }, {
        abilityPurpose: "SPELLCASTING", abilities: ["INT", "WIS", "CHA"],
      })],
    }),
  ];
}

// buildPickCatalog() plus the feats above and a FEAT choice (level 1, 1
// pick) on the Variant Human. The Wizard (and its Evoker) is the spellcaster.
export function buildFeatCatalog(): CharacterCatalog {
  const catalog = buildPickCatalog();
  catalog.feats = buildFeats();
  catalog.species.find((s) => s.id === VARIANT_HUMAN)!.features
    .push(buildChoice(FEAT_PARTS.variantFeat, "Feat", 1, "FEAT", { 1: 1 }));
  return catalog;
}

// One feat entry; a new one unless `id` is given.
export function buildFeatDraft(
  featId: number | null,
  choiceFeatureId: number | null,
  picks: PickDraft[] = [],
  id: number | null = null,
): FeatDraft {
  return { id, featId, choiceFeatureId, picks };
}

// The feat context of a native character being created.
export function buildFeatContext(overrides: Partial<FeatContext> = {}): FeatContext {
  return {
    imported: false,
    storedFeats: [],
    storedProficiencies: { armor: [], weapons: [], tools: [] },
    importedSpellcasting: false,
    adjustments: [],
    unlinkedClassLevels: 0,
    manualScoreBonuses: {},
    ...overrides,
  };
}

// ---- spells (character creation B3a) ---------------------------------------

// The classes a spell or a spell choice names. Only the Wizard (buildCatalog)
// and the Warlock (buildSpellCatalog) are catalogue classes.
export const SPELL_CLASSES = { wizard: 2, cleric: 7, sorcerer: 8, warlock: 9, druid: 10 } as const;

// The species buildSpellCatalog() adds.
export const HIGH_ELF = 25;

// The member spell list of buildSpells().
export const SPELLS = {
  fireBolt: 501, // cantrip, attack roll; Wizard, Sorcerer
  guidance: 502, // cantrip; Cleric, Druid
  eldritchBlast: 503, // cantrip, attack roll; Warlock
  eyebite: 504, // 6th level; Warlock
  detectMagic: 505, // 1st level, ritual; Wizard, Cleric
  magicMissile: 506, // 1st level; Wizard, Sorcerer
  frostBolt: 507, // homebrew cantrip; on the Cleric's list through a DM list
  foreign: 599, // a homebrew spell of another campaign: never in the list
} as const;

// The spell choices buildSpellCatalog() adds.
export const SPELL_CHOICES = {
  // Warlock
  pactBoon: 201, // OPTIONS, level 3, 1 pick
  blade: 202,
  tome: 203, // nests tomeCantrips
  tomeCantrips: 204, // SPELLS: 3 cantrips of any class
  mysticArcanum: 205, // SPELLS, level 11: 1 Warlock spell of 6th level
  ritualBook: 206, // SPELLS, level 1: 2 rituals of 1st level, any class
  attackCantrip: 207, // SPELLS, level 1: 1 attack-roll cantrip, any class
  // High Elf
  highElfCantrip: 210, // SPELLS: 1 Wizard cantrip
} as const;

export function buildCatalogSpell(overrides: Partial<CatalogSpell> & Pick<CatalogSpell, "id" | "name">): CatalogSpell {
  return {
    level: 0, school: "EVOCATION", ritual: false, attackRoll: false, homebrew: false, concentration: false,
    classIds: [], ...overrides,
  };
}

// The member spell list, in the server's order (level, then name).
export function buildSpells(): CatalogSpell[] {
  const { wizard, cleric, sorcerer, warlock, druid } = SPELL_CLASSES;
  return [
    buildCatalogSpell({ id: SPELLS.eldritchBlast, name: "Eldritch Blast", attackRoll: true, classIds: [warlock] }),
    buildCatalogSpell({ id: SPELLS.fireBolt, name: "Fire Bolt", attackRoll: true, classIds: [wizard, sorcerer] }),
    buildCatalogSpell({ id: SPELLS.frostBolt, name: "Frost Bolt", homebrew: true, classIds: [cleric] }),
    buildCatalogSpell({ id: SPELLS.guidance, name: "Guidance", school: "DIVINATION", classIds: [cleric, druid] }),
    buildCatalogSpell({
      id: SPELLS.detectMagic, name: "Detect Magic", level: 1, school: "DIVINATION", ritual: true,
      classIds: [wizard, cleric],
    }),
    buildCatalogSpell({ id: SPELLS.magicMissile, name: "Magic Missile", level: 1, classIds: [wizard, sorcerer] }),
    buildCatalogSpell({ id: SPELLS.eyebite, name: "Eyebite", level: 6, school: "NECROMANCY", classIds: [warlock] }),
  ];
}

function warlockFeatures(): FeatureDTO[] {
  return [
    buildChoice(SPELL_CHOICES.ritualBook, "Book of Ancient Secrets", 1, "SPELLS", { 1: 2 }, {
      spellLevel: 1, ritualOnly: true,
    }),
    buildChoice(SPELL_CHOICES.attackCantrip, "Eldritch Spear", 1, "SPELLS", { 1: 1 }, {
      spellLevel: 0, attackRollOnly: true, spellAccess: "AT_WILL",
    }),
    buildChoice(SPELL_CHOICES.pactBoon, "Pact Boon", 3, "OPTIONS", { 3: 1 }, {
      options: [
        buildOption(SPELL_CHOICES.blade, "Pact of the Blade", 3),
        buildOption(SPELL_CHOICES.tome, "Pact of the Tome", 3, [
          buildChoice(SPELL_CHOICES.tomeCantrips, "Cantrips", 3, "SPELLS", { 3: 3 }, { spellLevel: 0 }),
        ]),
      ],
    }),
    buildChoice(SPELL_CHOICES.mysticArcanum, "Mystic Arcanum (6th level)", 11, "SPELLS", { 11: 1 }, {
      spellLevel: 6, spellClassId: SPELL_CLASSES.warlock, spellAccess: "LIMITED", spellUses: 1,
      spellRegainAt: "LONG_REST",
    }),
  ];
}

// buildFeatCatalog() plus a Warlock (id 9, no subclasses) with a ritual-only
// and an attack-roll-only spell choice, the Pact Boon (the Tome nests three
// cantrips of any class) and a Mystic Arcanum at level 11, and the leaf
// species High Elf with a Wizard cantrip choice.
export function buildSpellCatalog(): CharacterCatalog {
  const catalog = buildFeatCatalog();
  catalog.classes.push(buildCatalogClass({
    id: SPELL_CLASSES.warlock, name: "Warlock", hitDie: "D8", spellcaster: true, features: warlockFeatures(),
    subclasses: [],
  }));
  catalog.species.push(buildCatalogSpecies({
    id: HIGH_ELF,
    name: "High Elf",
    parentId: null,
    features: [buildChoice(SPELL_CHOICES.highElfCantrip, "Cantrip", 1, "SPELLS", { 1: 1 }, {
      spellLevel: 0, spellClassId: SPELL_CLASSES.wizard,
    })],
  }));
  return catalog;
}

// B3b: buildCatalog() with a Wizard that chooses spells -- 3 cantrips, its
// spells by the formula (Int modifier + level), full-caster spell levels.
// The Fighter and the Commoner stay without a spell block.
export function buildCastingCatalog(): CharacterCatalog {
  const catalog = buildCatalog();
  catalog.classes[1] = {
    ...catalog.classes[1],
    preparedFormula: "LEVEL",
    spellcastingAbility: "INT",
    spellLimits: buildSpellLimits((level) => ({ cantrips: 3, spells: null, maxSpellLevel: Math.ceil(level / 2) })),
  };
  return catalog;
}

// B3b: a Wizard 3's spell block (3 cantrips, 6 prepared spells up to level 2)
// that has chosen nothing; the fields `overrides` names change.
export function buildSpellBlock(overrides: Partial<SpellBlock> = {}): SpellBlock {
  return {
    index: 0,
    classId: SPELL_CLASSES.wizard,
    className: "Wizard",
    ability: "INT",
    listClassId: SPELL_CLASSES.wizard,
    listClassName: "Wizard",
    maxCantrips: 3,
    maxSpells: 6,
    formulaText: "Int +3 + level 3",
    maxSpellLevel: 2,
    prepared: true,
    stored: [],
    chosen: [],
    ...overrides,
  };
}

// A spell pick entry.
export function buildSpellPick(featureId: number, ...spellIds: number[]): PickDraft {
  return buildPick(featureId, { spellIds });
}

// Stored rows of the imported character below.
export const PDF_FEATS = { alert: 71, unlinked: 72 } as const;

// An imported Fighter 4 (Hill Dwarf) with two PDF feats, neither attached:
// Alert (linked) and "Lucky (PDF)", which the import did not find.
export function buildImportedEditorData(overrides: Partial<CharacterEditorData> = {}): CharacterEditorData {
  return buildEditorData({
    imported: true,
    classes: [{ classId: 1, level: 4, subclassId: 11 }],
    feats: [
      {
        id: PDF_FEATS.alert, featId: FEATS.alert, featName: "Alert", choiceFeatureId: null, picks: [],
        unmetPrerequisites: [],
      },
      {
        id: PDF_FEATS.unlinked, featId: null, featName: "Lucky (PDF)", choiceFeatureId: null, picks: [],
        unmetPrerequisites: [],
      },
    ],
    ...overrides,
  });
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
    spells: buildSpells(),
    proficient: (featureId) => proficientSkillIds(draft, catalog, baseline, featureId),
    errors: [],
    onChange: () => {},
    feats: { draft, catalog, context: buildFeatContext(), onChange: () => {}, onOpenFeatsTab: () => {} },
    ...overrides,
  };
}

// ---- backgrounds (character creation C2) -----------------------------------

// A passive granting proficiency in one tool (a constant name).
export function buildToolGrant(id: number, tool: string): PassiveDTO {
  return {
    id,
    name: "Grant",
    description: "",
    requiresAttunement: false,
    effects: [{
      id, effectType: "PROFICIENCY", category: "TOOL", value: tool, skillDefinitionId: null, level: null,
      firstClassOnly: false,
    }],
  };
}

// A passive granting one proficiency of any category, with the level as given
// (null = unset).
export function buildGrant(
  id: number,
  category: "SKILL" | "TOOL" | "LANGUAGE" | "ARMOR" | "WEAPON",
  target: number | string,
  level: "FULL" | "EXPERTISE" | "HALF" | null = null,
): PassiveDTO {
  return {
    id,
    name: "Grant",
    description: "",
    requiresAttunement: false,
    effects: [{
      id,
      effectType: "PROFICIENCY",
      category,
      value: typeof target === "string" ? target : null,
      skillDefinitionId: typeof target === "number" ? target : null,
      level: level as never,
      firstClassOnly: false,
    }],
  };
}

export const BACKGROUNDS = { guide: 601, wanderer: 602, sage: 603 } as const;

// The ids of the Guide's parts.
export const BACKGROUND_PARTS = {
  grantPerception: 610,
  grantSmiths: 611,
  grantStealth: 612,
  skillChoice: 620, // PROFICIENCY, SKILL, 1 pick, any
} as const;

export const ITEMS = { pouch: 901, hammer: 902, saw: 903 } as const;

export function buildCatalogBackground(
  overrides: Partial<CatalogBackground> & Pick<CatalogBackground, "id" | "name">,
): CatalogBackground {
  return { homebrew: false, description: null, gold: 0, features: [], equipment: [], ...overrides };
}

// A background whose parts grant the given skills and tools, one GRANTED part
// per grant; ids count up from `id * 10`.
export function buildGrantingBackground(
  id: number,
  name: string,
  grants: { skills?: number[]; tools?: string[] },
  overrides: Partial<CatalogBackground> = {},
): CatalogBackground {
  const parts = [
    ...(grants.skills ?? []).map((skill) => buildGrant(0, "SKILL", skill)),
    ...(grants.tools ?? []).map((tool) => buildGrant(0, "TOOL", tool)),
  ];
  return buildCatalogBackground({
    id,
    name,
    features: parts.map((passive, index) => buildFeature({
      id: id * 10 + index, name: `${name} part ${index}`, passives: [{ ...passive, id: id * 10 + index }],
    })),
    ...overrides,
  });
}

// The Guide: grants Perception (the Hill Dwarf's too), Smith's tools (the Hill
// Dwarf's tool choice offers them) and Stealth, has a Skill choice of its own,
// and two equipment rows -- a fixed Pouch and a Hammer-or-Saw choice. The
// Wanderer has no parts and no equipment.
export function buildBackgroundCatalog(): CharacterCatalog {
  const catalog = buildFeatCatalog();
  catalog.backgrounds = [
    buildCatalogBackground({
      id: BACKGROUNDS.guide,
      name: "Guide",
      gold: 10,
      features: [
        buildFeature({ id: BACKGROUND_PARTS.grantPerception, name: "Keen Eye", passives: [buildGrant(1, "SKILL", SKILLS.perception)] }),
        buildFeature({ id: BACKGROUND_PARTS.grantSmiths, name: "Smithing", passives: [buildToolGrant(2, "SMITHS_TOOLS")] }),
        buildFeature({ id: BACKGROUND_PARTS.grantStealth, name: "Quiet Feet", passives: [buildGrant(3, "SKILL", SKILLS.stealth)] }),
        buildChoice(BACKGROUND_PARTS.skillChoice, "Trade Skill", 1, "PROFICIENCY", { 1: 1 }, {
          proficiencyCategory: "SKILL",
        }),
      ],
      equipment: [
        { quantity: 1, label: null, items: [{ id: ITEMS.pouch, name: "Pouch" }] },
        {
          quantity: 1,
          label: "Tool",
          items: [{ id: ITEMS.hammer, name: "Hammer" }, { id: ITEMS.saw, name: "Saw" }],
        },
      ],
    }),
    buildCatalogBackground({ id: BACKGROUNDS.wanderer, name: "Wanderer" }),
  ];
  return catalog;
}
