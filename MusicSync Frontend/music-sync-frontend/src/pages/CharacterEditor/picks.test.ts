import { describe, it, expect } from "vitest";
import {
  abilityPickIncreases,
  activeFeatures,
  choiceSources,
  isPickable,
  openChoices,
  pickCount,
  pickOf,
  picksAt,
  proficientSkillIds,
  scopeMatches,
  setAbilityPick,
  togglePick,
  trimPicks,
  unfinishedChoices,
  validatePicks,
  type ChoiceSource,
  type OpenChoice,
} from "./picks";
import {
  BACKGROUND_PARTS,
  BACKGROUNDS,
  buildBackgroundCatalog,
  ITEMS,
  buildCatalog,
  buildCatalogClass,
  buildCatalogSpecies,
  buildChoice,
  buildFeatCatalog,
  buildFeatDraft,
  buildFeature,
  buildOption,
  buildPick,
  buildPickCatalog,
  buildScoreChoice,
  buildSkillGrant,
  buildSpellCatalog,
  buildSpellPick,
  buildSpells,
  buildValidDraft,
  FEAT_PARTS,
  FEATS,
  FEATURES,
  HALF_ELF,
  HIGH_ELF,
  SKILLS,
  SPELL_CHOICES,
  SPELL_CLASSES,
  SPELLS,
  VARIANT_HUMAN,
} from "@/test/characterEditorFixtures";
import type { CharacterCatalog, CharacterDraft, ClassEntryDraft, PickDraft } from "@/types/CharacterEditorTypes";
import type { Ability, ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import type { FeatureDTO } from "@/types/ClassesTypes";

const FIGHTER = 1;
const ROGUE = 5;
const CHAMPION = 11;
const CHANGELING = 22;

const catalog = buildPickCatalog();
// B3a: plus a Warlock and a High Elf with spell choices.
const spellCatalog = buildSpellCatalog();

function entry(classId: number, level: number, subclassId: number | null = null): ClassEntryDraft {
  return { classId, level, subclassId };
}

// The Hill Dwarf unless a test names another species.
function draftOf(classes: ClassEntryDraft[], picks: PickDraft[] = [], speciesId: number | null = 21): CharacterDraft {
  return buildValidDraft({ classes, picks, speciesId });
}

function classSource(feature: FeatureDTO, levelBasis: number, firstClass: boolean): ChoiceSource {
  return { tab: "CLASS", label: "Class", features: [feature], levelBasis, firstClass };
}

// A catalogue of one class (id 1) with the given features and no species features.
function catalogOf(features: FeatureDTO[]): CharacterCatalog {
  return {
    classes: [buildCatalogClass({ features, subclasses: [] })],
    species: [buildCatalogSpecies()],
    skills: buildCatalog().skills,
    feats: [],
    backgrounds: [],
  };
}

const names = (open: OpenChoice[]) => open.map((c) => c.feature.name);

// The ASI with its "Ability Score Increase" option picked, and with "Feat".
const asiScores = buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiScores] });
const asiFeat = buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiFeat] });
const abilities = (featureId: number, ...picked: Ability[]) => buildPick(featureId, { abilities: picked });

function openChoice(draft: CharacterDraft, featureId: number, source: CharacterCatalog = catalog): OpenChoice {
  const choice = openChoices(draft, source).find((c) => c.feature.id === featureId);
  if (!choice) throw new Error(`choice ${featureId} is not open`);
  return choice;
}

// Mirrors the server's CharacterChoicesTest, test for test.
describe("choice rules", () => {
  it("picksAtUsesTheHighestReachedRow", () => {
    const selection = buildChoice(1, "Fighting Style", 1, "OPTIONS", { 2: 2, 7: 3 });
    expect([1, 2, 6, 7, 20].map((basis) => picksAt(selection, basis))).toEqual([0, 2, 2, 3, 3]);
  });

  it("scopeFirstClass", () => {
    const selection = buildChoice(1, "Skills", 1, "PROFICIENCY", { 1: 2 }, { classScope: "FIRST_CLASS" });
    expect(scopeMatches(selection, classSource(selection, 1, true))).toBe(true);
    expect(scopeMatches(selection, classSource(selection, 1, false))).toBe(false);
  });

  it("scopeMulticlass", () => {
    const selection = buildChoice(1, "Skills", 1, "PROFICIENCY", { 1: 2 }, { classScope: "MULTICLASS" });
    expect(scopeMatches(selection, classSource(selection, 1, true))).toBe(false);
    expect(scopeMatches(selection, classSource(selection, 1, false))).toBe(true);
  });

  it("scopeIgnoredOnSpecies", () => {
    const selection = buildChoice(1, "Skills", 1, "PROFICIENCY", { 1: 2 }, { classScope: "FIRST_CLASS" });
    const species: ChoiceSource = { tab: "SPECIES", label: "Human", features: [selection], levelBasis: 3, firstClass: false };
    expect(scopeMatches(selection, species)).toBe(true);
  });

  it("a missing or ANY scope matches every entry", () => {
    const unscoped = buildChoice(1, "Skills", 1, "PROFICIENCY", { 1: 2 });
    const any = buildChoice(2, "Skills", 1, "PROFICIENCY", { 1: 2 }, { classScope: "ANY" });
    for (const selection of [unscoped, any]) {
      expect(scopeMatches(selection, classSource(selection, 1, true))).toBe(true);
      expect(scopeMatches(selection, classSource(selection, 1, false))).toBe(true);
    }
  });

  it("abilityChoiceWithoutAPurposeIsNotPickable", () => {
    expect(isPickable(buildChoice(1, "A", 1, "ABILITY", { 1: 1 }))).toBe(false);
  });

  // B3a
  it("spellChoiceIsPickable", () => {
    expect(isPickable(buildChoice(3, "S", 1, "SPELLS", { 1: 1 }))).toBe(true);
  });

  // B2b F2
  it("featChoiceIsPickable", () => {
    expect(isPickable(buildChoice(2, "F", 1, "FEAT", { 1: 1 }))).toBe(true);
  });

  // B2b F2: a feat option no longer defers its choice.
  it("choiceWithAFeatOptionIsPickable", () => {
    const choice = buildChoice(1, "Choice", 4, "OPTIONS", { 4: 1 }, {
      options: [
        buildOption(2, "Feat", 4, [buildChoice(4, "Feat", 4, "FEAT", { 4: 1 })]),
        buildOption(3, "Spells", 4, [buildChoice(5, "Spells", 4, "SPELLS", { 4: 1 })]),
      ],
    });
    expect(isPickable(choice)).toBe(true);
  });

  it("a choice without a selection type is an OPTIONS choice", () => {
    const untyped = buildFeature({ id: 1, kind: "CHOICE", name: "Style" });
    expect(isPickable(untyped)).toBe(true);
    expect(isPickable(buildChoice(2, "Skills", 1, "PROFICIENCY", { 1: 1 }))).toBe(true);
  });

  // B3a: only a choice nobody picks (a one-ability spellcasting choice) still defers.
  it("choiceOfOnlyLaterOptionsIsDeferred", () => {
    const later = catalog.classes[0].features.find((f) => f.id === FEATURES.laterChoice)!;
    expect(isPickable(later)).toBe(false);
  });

  // B3a: Spell Mastery's shape -- the only option nests spell choices.
  it("spellMasteryIsNoLongerDeferred", () => {
    const mastery = buildChoice(1, "Spell Mastery", 18, "OPTIONS", { 18: 1 }, {
      options: [buildOption(2, "Spells", 18, [
        buildChoice(3, "1st-level spell", 18, "SPELLS", { 18: 1 }),
        buildChoice(4, "2nd-level spell", 18, "SPELLS", { 18: 1 }),
      ])],
    });
    expect(isPickable(mastery)).toBe(true);
  });

  it("scoreIncreaseAbilityChoiceIsPickable", () => {
    expect(isPickable(buildChoice(1, "Scores", 4, "ABILITY", { 4: 2 }, { abilityPurpose: "SCORE_INCREASE" }))).toBe(true);
  });

  // B3a P6: a spellcasting ability picked among several.
  it("multiAbilitySpellcastingChoiceIsPickable", () => {
    expect(isPickable(buildChoice(1, "Casting", 4, "ABILITY", { 4: 1 }, {
      abilityPurpose: "SPELLCASTING", abilities: ["INT", "WIS", "CHA"],
    }))).toBe(true);
  });

  // One ability is no choice: nothing to pick.
  it("oneAbilitySpellcastingChoiceIsNot", () => {
    expect(isPickable(buildChoice(1, "Casting", 4, "ABILITY", { 4: 1 }, {
      abilityPurpose: "SPELLCASTING", abilities: ["CHA"],
    }))).toBe(false);
    expect(isPickable(buildChoice(2, "Casting", 4, "ABILITY", { 4: 1 }, { abilityPurpose: "SPELLCASTING" }))).toBe(false);
  });

  it("spellChoiceOpensUnderItsPickedOption", () => {
    const warlock = [entry(SPELL_CLASSES.warlock, 3)];
    const open = (picks: PickDraft[]) => names(openChoices(draftOf(warlock, picks, CHANGELING), spellCatalog));

    expect(open([])).toEqual(["Book of Ancient Secrets", "Eldritch Spear", "Pact Boon"]);
    expect(open([buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.tome] })]))
      .toEqual(["Book of Ancient Secrets", "Eldritch Spear", "Pact Boon", "Cantrips"]);
  });

  // The real Ability Score Improvement shape: "Ability Score Increase" nests
  // the ability choice, "Feat" nests a feat choice.
  it("asiIsPickable", () => {
    const asi = catalog.classes[0].features.find((f) => f.id === FEATURES.abilityScoreImprovement)!;
    expect(isPickable(asi)).toBe(true);
  });

  it("asiAbilityChoiceOpensWhenScoresOptionIsPicked", () => {
    const open = openChoices(draftOf([entry(FIGHTER, 4)], [asiScores], CHANGELING), catalog).slice(3);

    expect(names(open)).toEqual(["Ability Score Improvement", "Abilities"]);
    expect(open[1].allowed).toBe(2);
  });

  // B2b F2
  it("asiFeatChoiceOpensWhenTheFeatOptionIsPicked", () => {
    const open = openChoices(draftOf([entry(FIGHTER, 4)], [asiFeat], CHANGELING), catalog).slice(3);

    expect(names(open)).toEqual(["Ability Score Improvement", "Feat"]);
    expect(open[1].allowed).toBe(1);
  });

  it("optionsWithOneSpellNestIsPickable", () => {
    const boon = buildChoice(1, "Pact Boon", 3, "OPTIONS", { 3: 1 }, {
      options: [
        buildOption(2, "Blade", 3),
        buildOption(3, "Chain", 3),
        buildOption(4, "Tome", 3, [buildChoice(5, "Cantrips", 3, "SPELLS", { 3: 3 })]),
      ],
    });
    expect(isPickable(boon)).toBe(true);
  });

  it("openListsReachedChoicesOnly", () => {
    const open = openChoices(draftOf([entry(FIGHTER, 2)], [], CHANGELING), catalog);

    expect(names(open)).toEqual(["Fighting Style", "Skills"]);
    expect(open.map((c) => c.allowed)).toEqual([1, 2]);
  });

  it("openSkipsScopeMismatch", () => {
    const open = openChoices(draftOf([entry(ROGUE, 1), entry(FIGHTER, 1)], [], CHANGELING), catalog);

    expect(names(open)).toEqual(["Skills", "Expertise", "Fighting Style"]);
    expect(open[0].feature.id).toBe(FEATURES.rogueSkills);
  });

  it("openIncludesSubclassAndSpecies", () => {
    const open = openChoices(draftOf([entry(FIGHTER, 3, CHAMPION), entry(ROGUE, 2)]), catalog);

    expect(names(open)).toEqual([
      "Fighting Style", "Maneuvers", "Skills", "Additional Training", "Expertise", "multiclass-skill", "Tool Proficiency",
    ]);
    const species = open[open.length - 1];
    expect(species.source.tab).toBe("SPECIES");
    expect(species.source.levelBasis).toBe(5);
  });

  it("nestedChoiceOpensWhenItsOptionIsPicked", () => {
    const classes = [entry(FIGHTER, 3, CHAMPION)];
    const subclassChoices = (picks: PickDraft[]) =>
      names(openChoices(draftOf(classes, picks, CHANGELING), catalog)).slice(3);

    expect(subclassChoices([])).toEqual(["Additional Training"]);
    expect(subclassChoices([buildPick(FEATURES.additionalTraining, { optionIds: [FEATURES.artisan] })]))
      .toEqual(["Additional Training"]);
    expect(subclassChoices([buildPick(FEATURES.additionalTraining, { optionIds: [FEATURES.scholar] })]))
      .toEqual(["Additional Training", "Scholar's Skill"]);
  });

  it("nestedAbilityChoiceStaysClosed", () => {
    const parent = buildChoice(1, "Parent", 1, "OPTIONS", { 1: 1 }, {
      options: [
        buildOption(2, "Picked", 1, [buildChoice(4, "Nested", 1, "ABILITY", { 1: 1 })]),
        buildOption(3, "Other", 1),
      ],
    });
    const draft = draftOf([entry(FIGHTER, 1)], [buildPick(1, { optionIds: [2] })]);

    expect(names(openChoices(draft, catalogOf([parent])))).toEqual(["Parent"]);
  });

  // P10: only the first `allowed` picked options open their nested choices.
  it("surplusOptionsAreIgnored", () => {
    const style = buildChoice(1, "Style", 1, "OPTIONS", { 1: 1 }, {
      options: [
        buildOption(2, "A", 1, [buildChoice(4, "Nested A", 1, "PROFICIENCY", { 1: 1 })]),
        buildOption(3, "B", 1, [buildChoice(5, "Nested B", 1, "PROFICIENCY", { 1: 1 })]),
      ],
    });
    const draft = draftOf([entry(FIGHTER, 1)], [buildPick(1, { optionIds: [2, 2, 3] })]);

    expect(names(openChoices(draft, catalogOf([style])))).toEqual(["Style", "Nested A"]);
  });

  it("foreignOptionIdsAreIgnored", () => {
    const style = buildChoice(1, "Style", 1, "OPTIONS", { 1: 1 }, { options: [buildOption(2, "A", 1)] });
    const other = buildChoice(5, "Other", 1, "OPTIONS", { 1: 1 }, {
      options: [buildOption(6, "Foreign", 1, [buildChoice(7, "Nested", 1, "PROFICIENCY", { 1: 1 })])],
    });
    const draft = draftOf([entry(FIGHTER, 1)], [buildPick(1, { optionIds: [6] })]);

    expect(names(openChoices(draft, catalogOf([style, other])))).toEqual(["Style", "Other"]);
  });

  it("unlinkedOrLevellessEntriesHaveNoSources", () => {
    const unknown = entry(99, 3);
    const levelless = entry(FIGHTER, null as unknown as number);
    const missing = null as unknown as ClassEntryDraft;

    expect(choiceSources(draftOf([unknown, levelless, missing], [], null), catalog)).toEqual([]);
    expect(choiceSources(draftOf([entry(FIGHTER, 1)], [], 99), catalog).map((s) => s.label)).toEqual(["Fighter"]);
  });

  it("lists each entry's class and subclass, then the species at the total level", () => {
    const sources = choiceSources(draftOf([entry(ROGUE, 2), entry(FIGHTER, 3, CHAMPION)]), catalog);

    expect(sources.map((s) => [s.tab, s.label, s.levelBasis, s.firstClass])).toEqual([
      ["CLASS", "Rogue", 2, true],
      ["CLASS", "Fighter", 3, false],
      ["CLASS", "Champion", 3, false],
      ["SPECIES", "Hill Dwarf", 5, false],
    ]);
    expect(sources[2].features.map((f) => f.id)).toEqual([FEATURES.additionalTraining]);
  });

  it("a species without classes has a level basis of 1", () => {
    expect(choiceSources(draftOf([]), catalog).map((s) => s.levelBasis)).toEqual([1]);
  });
});

describe("pickOf / pickCount", () => {
  it("answers an empty entry for a choice without picks", () => {
    expect(pickOf([], 7)).toEqual({
      featureId: 7, optionIds: [], values: [], skillIds: [], abilities: [], spellIds: [],
    });
    expect(pickCount(pickOf([], 7))).toBe(0);
  });

  it("merges the entries of one feature in order and counts all five lists", () => {
    const picks = [
      buildPick(7, { skillIds: [1], abilities: ["STR"], spellIds: [SPELLS.guidance] }),
      buildPick(8, { optionIds: [3], spellIds: [SPELLS.eyebite] }),
      buildPick(7, { skillIds: [2], values: ["LUTE"], abilities: ["STR", "CON"], spellIds: [SPELLS.fireBolt] }),
    ];
    expect(pickOf(picks, 7)).toEqual({
      featureId: 7, optionIds: [], values: ["LUTE"], skillIds: [1, 2], abilities: ["STR", "STR", "CON"],
      spellIds: [SPELLS.guidance, SPELLS.fireBolt],
    });
    expect(pickCount(pickOf(picks, 7))).toBe(8);
  });

  it("reads an entry without abilities or spells as having none", () => {
    const stored = { featureId: 7, optionIds: [3], values: [], skillIds: [] } as unknown as PickDraft;
    expect(pickOf([stored], 7)).toEqual(buildPick(7, { optionIds: [3] }));
  });
});

describe("togglePick", () => {
  const level1 = draftOf([entry(FIGHTER, 1)]);
  const skills = openChoice(level1, FEATURES.fighterSkills);
  const style = openChoice(level1, FEATURES.fightingStyle);

  it("adds a pick, appending a new entry", () => {
    const existing = [buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.archery] })];

    const picks = togglePick(existing, skills, { skillId: SKILLS.athletics });

    expect(picks).toEqual([
      buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.archery] }),
      buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.athletics] }),
    ]);
    expect(existing).toHaveLength(1);
  });

  it("appends to an existing entry in pick order", () => {
    const picks = togglePick(
      [buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.history] }), buildPick(FEATURES.toolChoice, { values: ["SMITHS_TOOLS"] })],
      skills, { skillId: SKILLS.athletics },
    );

    expect(picks).toEqual([
      buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.history, SKILLS.athletics] }),
      buildPick(FEATURES.toolChoice, { values: ["SMITHS_TOOLS"] }),
    ]);
  });

  it("removes a pick that is already there", () => {
    const picks = togglePick(
      [buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.history, SKILLS.athletics] })],
      skills, { skillId: SKILLS.history },
    );

    expect(picks).toEqual([buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.athletics] })]);
  });

  it("replaces the pick when one is allowed (radio)", () => {
    const picks = togglePick(
      [buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.archery] })],
      style, { optionId: FEATURES.defense },
    );

    expect(picks).toEqual([buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] })]);
  });

  it("refuses a pick beyond the count", () => {
    const full = [buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.history, SKILLS.athletics] })];

    expect(togglePick(full, skills, { skillId: SKILLS.insight })).toBe(full);
  });

  it("removes an entry that becomes empty", () => {
    const picks = togglePick(
      [buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.archery] }), buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.history] })],
      style, { optionId: FEATURES.archery },
    );

    expect(picks).toEqual([buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.history] })]);
  });

  it("toggles a value pick", () => {
    const tool = openChoice(level1, FEATURES.toolChoice);

    const picked = togglePick([], tool, { value: "SMITHS_TOOLS" });
    expect(picked).toEqual([buildPick(FEATURES.toolChoice, { values: ["SMITHS_TOOLS"] })]);
    expect(togglePick(picked, tool, { value: "SMITHS_TOOLS" })).toEqual([]);
  });

  it("toggles an ability pick", () => {
    const scores = openChoice(draftOf([entry(FIGHTER, 1)], [], VARIANT_HUMAN), FEATURES.variantScores);

    const one = togglePick([], scores, { ability: "STR" });
    expect(one).toEqual([abilities(FEATURES.variantScores, "STR")]);
    const two = togglePick(one, scores, { ability: "DEX" });
    expect(two).toEqual([abilities(FEATURES.variantScores, "STR", "DEX")]);
    expect(togglePick(two, scores, { ability: "CON" })).toBe(two);
    expect(togglePick(two, scores, { ability: "STR" })).toEqual([abilities(FEATURES.variantScores, "DEX")]);
  });

  it("replaces the ability when one is allowed (radio)", () => {
    const score = buildScoreChoice(1, "Score", 1);
    score.pickCounts = [{ level: 1, picks: 1 }];
    const choice = openChoice(draftOf([entry(FIGHTER, 1)]), 1, catalogOf([score]));

    expect(togglePick([abilities(1, "STR")], choice, { ability: "WIS" })).toEqual([abilities(1, "WIS")]);
  });

  // B3a
  it("toggles a spell pick, keeping the other entries' spells", () => {
    const boon = buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.tome] });
    const ritual = buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.detectMagic);
    const warlock = draftOf([entry(SPELL_CLASSES.warlock, 3)], [boon], CHANGELING);
    const tome = openChoice(warlock, SPELL_CHOICES.tomeCantrips, spellCatalog);

    const one = togglePick([boon, ritual], tome, { spellId: SPELLS.fireBolt });
    expect(one).toEqual([boon, ritual, buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt)]);
    const three = togglePick(togglePick(one, tome, { spellId: SPELLS.guidance }), tome, { spellId: SPELLS.eldritchBlast });
    expect(three).toEqual([
      boon, ritual,
      buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt, SPELLS.guidance, SPELLS.eldritchBlast),
    ]);
    expect(togglePick(three, tome, { spellId: SPELLS.frostBolt })).toBe(three);
    expect(togglePick(three, tome, { spellId: SPELLS.guidance })).toEqual([
      boon, ritual, buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt, SPELLS.eldritchBlast),
    ]);
    expect(togglePick(one, tome, { spellId: SPELLS.fireBolt })).toEqual([boon, ritual]);
  });

  it("replaces the spell when one is allowed (radio)", () => {
    const elf = draftOf([entry(FIGHTER, 1)], [], HIGH_ELF);
    const cantrip = openChoice(elf, SPELL_CHOICES.highElfCantrip, spellCatalog);

    expect(togglePick([buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.fireBolt)], cantrip, { spellId: SPELLS.guidance }))
      .toEqual([buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.guidance)]);
  });

  // The server replaces the stored picks with the sent ones: toggling one
  // choice must not lose the spells of another.
  it("togglingAnotherChoiceKeepsTheSpellPicks", () => {
    const stored = [
      buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.fireBolt),
      buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.archery] }),
    ];

    expect(togglePick(stored, style, { optionId: FEATURES.defense })).toEqual([
      buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.fireBolt),
      buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] }),
    ]);
    expect(togglePick(stored, skills, { skillId: SKILLS.athletics })[0])
      .toEqual(buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.fireBolt));
  });
});

// One dropdown per pick of a choice that allows a repeat (the ASI's +2).
describe("setAbilityPick", () => {
  const id = FEATURES.asiScoresChoice;
  const choice = openChoice(draftOf([entry(FIGHTER, 4)], [asiScores]), id);

  it("sets the first pick, appending a new entry", () => {
    const existing = [asiScores];

    expect(setAbilityPick(existing, choice, 0, "STR")).toEqual([asiScores, abilities(id, "STR")]);
    expect(existing).toHaveLength(1);
  });

  it("sets the second pick to the same ability", () => {
    expect(setAbilityPick([asiScores, abilities(id, "STR")], choice, 1, "STR"))
      .toEqual([asiScores, abilities(id, "STR", "STR")]);
  });

  it("replaces the pick at the index", () => {
    expect(setAbilityPick([asiScores, abilities(id, "STR", "STR")], choice, 0, "CON"))
      .toEqual([asiScores, abilities(id, "CON", "STR")]);
    expect(setAbilityPick([abilities(id, "STR", "STR"), asiScores], choice, 1, "CON"))
      .toEqual([abilities(id, "STR", "CON"), asiScores]);
  });

  it("clears the pick at the index", () => {
    expect(setAbilityPick([asiScores, abilities(id, "CON", "STR")], choice, 0, null))
      .toEqual([asiScores, abilities(id, "STR")]);
  });

  it("refuses a pick beyond the count", () => {
    const full = [asiScores, abilities(id, "STR", "CON")];

    expect(setAbilityPick(full, choice, 2, "DEX")).toBe(full);
  });

  it("leaves the picks alone when there is nothing to clear", () => {
    const one = [asiScores, abilities(id, "STR")];

    expect(setAbilityPick(one, choice, 1, null)).toBe(one);
  });

  it("removes an entry that becomes empty", () => {
    expect(setAbilityPick([asiScores, abilities(id, "STR")], choice, 0, null)).toEqual([asiScores]);
  });
});

describe("trimPicks", () => {
  it("trims the newest picks when the level drops", () => {
    const picks = [buildPick(FEATURES.expertise, {
      skillIds: [SKILLS.athletics, SKILLS.history, SKILLS.insight, SKILLS.stealth],
    })];

    expect(trimPicks(draftOf([entry(ROGUE, 6)], picks), catalog).picks).toBe(picks);
    expect(trimPicks(draftOf([entry(ROGUE, 5)], picks), catalog)).toEqual({
      picks: [buildPick(FEATURES.expertise, { skillIds: [SKILLS.athletics, SKILLS.history] })],
      notices: ["Removed 2 picks from Expertise: the level allows 2."],
    });
  });

  it("names a single trimmed pick in the singular", () => {
    const picks = [buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.archery, FEATURES.defense] })];

    expect(trimPicks(draftOf([entry(FIGHTER, 1)], picks), catalog)).toEqual({
      picks: [buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.archery] })],
      notices: ["Removed 1 pick from Fighting Style: the level allows 1."],
    });
  });

  it("drops the entries of a removed class", () => {
    const picks = [
      buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] }),
      buildPick(FEATURES.multiclassSkill, { skillIds: [SKILLS.stealth] }),
    ];

    expect(trimPicks(draftOf([entry(FIGHTER, 1)], picks), catalog)).toEqual({
      picks: [buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] })],
      notices: ["Removed the picks of multiclass-skill: the choice is no longer available."],
    });
  });

  it("drops the entry of a choice the level no longer reaches", () => {
    const picks = [buildPick(FEATURES.maneuvers, { optionIds: [FEATURES.parry] })];

    expect(trimPicks(draftOf([entry(FIGHTER, 2)], picks), catalog)).toEqual({
      picks: [],
      notices: ["Removed the picks of Maneuvers: the choice is no longer available."],
    });
  });

  it("falls back to \"a choice\" for a feature the catalogue doesn't know", () => {
    const picks = [buildPick(999_999, { optionIds: [1] })];

    expect(trimPicks(draftOf([entry(FIGHTER, 1)], picks), catalog)).toEqual({
      picks: [],
      notices: ["Removed the picks of a choice: the choice is no longer available."],
    });
  });

  it("drops the nested picks of an unpicked option (fixpoint)", () => {
    const classes = [entry(FIGHTER, 3, CHAMPION)];
    const nested = buildPick(FEATURES.scholarSkill, { skillIds: [SKILLS.arcana] });
    const kept = [buildPick(FEATURES.additionalTraining, { optionIds: [FEATURES.scholar] }), nested];
    expect(trimPicks(draftOf(classes, kept), catalog).picks).toBe(kept);

    // The parent's only pick is no option of it any more, so the nested choice closes too.
    const stale = [buildPick(FEATURES.additionalTraining, { optionIds: [FEATURES.parry] }), nested];
    expect(trimPicks(draftOf(classes, stale), catalog)).toEqual({
      picks: [],
      notices: [
        "Removed 1 pick from Additional Training: no longer allowed.",
        "Removed the picks of Scholar's Skill: the choice is no longer available.",
      ],
    });

    const unpicked = [buildPick(FEATURES.additionalTraining, { optionIds: [FEATURES.artisan] }), nested];
    expect(trimPicks(draftOf(classes, unpicked), catalog)).toEqual({
      picks: [buildPick(FEATURES.additionalTraining, { optionIds: [FEATURES.artisan] })],
      notices: ["Removed the picks of Scholar's Skill: the choice is no longer available."],
    });
  });

  it("drops a pick outside a changed allowed list", () => {
    const picks = [
      buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.stealth, SKILLS.athletics] }),
      buildPick(FEATURES.toolChoice, { values: ["LUTE"] }),
    ];

    expect(trimPicks(draftOf([entry(FIGHTER, 1)], picks), catalog)).toEqual({
      picks: [buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.athletics] })],
      notices: [
        "Removed 1 pick from Skills: no longer allowed.",
        "Removed 1 pick from Tool Proficiency: no longer allowed.",
      ],
    });
  });

  it("drops a skill that is not in the catalogue and picks of the wrong kind", () => {
    const picks = [
      buildPick(FEATURES.multiclassSkill, { skillIds: [999_999] }),
      buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense], values: ["LUTE"], skillIds: [SKILLS.arcana] }),
    ];

    expect(trimPicks(draftOf([entry(FIGHTER, 1), entry(ROGUE, 1)], picks), catalog)).toEqual({
      picks: [buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] })],
      notices: [
        "Removed 1 pick from multiclass-skill: no longer allowed.",
        "Removed 2 picks from Fighting Style: no longer allowed.",
      ],
    });
  });

  it("returns the same array when there is nothing to trim", () => {
    const picks = [
      buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] }),
      buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.athletics] }),
      buildPick(FEATURES.toolChoice, { values: ["SMITHS_TOOLS"] }),
    ];
    const result = trimPicks(draftOf([entry(FIGHTER, 1)], picks), catalog);

    expect(result.picks).toBe(picks);
    expect(result.notices).toEqual([]);
  });

  it("keeps the ability picks of an open choice, repeats included", () => {
    const picks = [asiScores, abilities(FEATURES.asiScoresChoice, "STR", "STR")];
    const result = trimPicks(draftOf([entry(FIGHTER, 4)], picks), catalog);

    expect(result.picks).toBe(picks);
    expect(result.notices).toEqual([]);
  });

  it("drops the ability picks when the level drops below the ASI level", () => {
    const picks = [asiScores, abilities(FEATURES.asiScoresChoice, "STR", "CON")];

    expect(trimPicks(draftOf([entry(FIGHTER, 3)], picks), catalog)).toEqual({
      picks: [],
      notices: [
        "Removed the picks of Ability Score Improvement: the choice is no longer available.",
        "Removed the picks of Abilities: the choice is no longer available.",
      ],
    });
  });

  it("drops the ability picks when the scores option is unpicked (fixpoint)", () => {
    const picks = [asiFeat, abilities(FEATURES.asiScoresChoice, "STR", "CON")];

    expect(trimPicks(draftOf([entry(FIGHTER, 4)], picks), catalog)).toEqual({
      picks: [asiFeat],
      notices: ["Removed the picks of Abilities: the choice is no longer available."],
    });
  });

  it("drops an ability outside the choice's list", () => {
    const picks = [abilities(FEATURES.halfElfScores, "CHA", "STR")];

    expect(trimPicks(draftOf([entry(FIGHTER, 1)], picks, HALF_ELF), catalog)).toEqual({
      picks: [abilities(FEATURES.halfElfScores, "STR")],
      notices: ["Removed 1 pick from Ability Score Increase: no longer allowed."],
    });
  });

  it("drops an unknown ability, then the newest surplus", () => {
    const picks = [abilities(FEATURES.variantScores, "LUCK" as Ability, "STR", "DEX", "CON")];

    expect(trimPicks(draftOf([entry(FIGHTER, 1)], picks, VARIANT_HUMAN), catalog)).toEqual({
      picks: [abilities(FEATURES.variantScores, "STR", "DEX")],
      notices: [
        "Removed 1 pick from Ability Score Increase: no longer allowed.",
        "Removed 1 pick from Ability Score Increase: the level allows 2.",
      ],
    });
  });

  it("drops picks of another kind from an ability choice, and abilities from the other kinds", () => {
    const picks = [
      buildPick(FEATURES.variantScores, { abilities: ["STR"], skillIds: [SKILLS.arcana] }),
      buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense], abilities: ["STR"] }),
    ];

    expect(trimPicks(draftOf([entry(FIGHTER, 1)], picks, VARIANT_HUMAN), catalog)).toEqual({
      picks: [
        abilities(FEATURES.variantScores, "STR"),
        buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] }),
      ],
      notices: [
        "Removed 1 pick from Ability Score Increase: no longer allowed.",
        "Removed 1 pick from Fighting Style: no longer allowed.",
      ],
    });
  });
});

// B3a S15: stored spell picks the choice no longer takes.
describe("trimPicks (spells)", () => {
  const spells = buildSpells();
  const boon = buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.tome] });
  const warlock = (level: number, picks: PickDraft[], speciesId: number = CHANGELING) =>
    draftOf([entry(SPELL_CLASSES.warlock, level)], picks, speciesId);

  it("keepsFittingSpellPicks", () => {
    const picks = [
      buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.detectMagic),
      buildSpellPick(SPELL_CHOICES.attackCantrip, SPELLS.eldritchBlast),
      boon,
      buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt, SPELLS.guidance, SPELLS.frostBolt),
      buildSpellPick(SPELL_CHOICES.mysticArcanum, SPELLS.eyebite),
      buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.fireBolt),
    ];
    const result = trimPicks(warlock(11, picks, HIGH_ELF), spellCatalog, spells);

    expect(result.picks).toBe(picks);
    expect(result.notices).toEqual([]);
  });

  it("storedSpellThatNoLongerFitsIsTrimmed", () => {
    const picks = [
      // The import and the DM's edit guard don't check the two filters.
      buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.magicMissile, SPELLS.detectMagic),
      buildSpellPick(SPELL_CHOICES.attackCantrip, SPELLS.guidance),
      // A spell of another level; a spell that is not on the class's list.
      buildSpellPick(SPELL_CHOICES.mysticArcanum, SPELLS.fireBolt),
      buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.guidance),
    ];

    expect(trimPicks(warlock(11, picks, HIGH_ELF), spellCatalog, spells)).toEqual({
      picks: [buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.detectMagic)],
      notices: [
        "Removed Magic Missile from Book of Ancient Secrets: no longer allowed.",
        "Removed Guidance from Eldritch Spear: no longer allowed.",
        "Removed Fire Bolt from Mystic Arcanum (6th level): no longer allowed.",
        "Removed Guidance from Cantrip: no longer allowed.",
      ],
    });
  });

  it("namesEveryRemovedSpellOfAChoice", () => {
    const picks = [buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.magicMissile, SPELLS.detectMagic, SPELLS.eyebite)];

    expect(trimPicks(warlock(1, picks), spellCatalog, spells)).toEqual({
      picks: [buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.detectMagic)],
      notices: ["Removed Magic Missile, Eyebite from Book of Ancient Secrets: no longer allowed."],
    });
  });

  // A spell the member list does not hold has no name: the count is said instead.
  it("drops a spell that is not in the member list", () => {
    const picks = [boon, buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.foreign, SPELLS.fireBolt)];

    expect(trimPicks(warlock(3, picks), spellCatalog, spells)).toEqual({
      picks: [boon, buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt)],
      notices: ["Removed 1 pick from Cantrips: no longer allowed."],
    });
  });

  it("drops the unfitting spells first, then the newest surplus", () => {
    const picks = [boon, buildSpellPick(SPELL_CHOICES.tomeCantrips,
      SPELLS.eyebite, SPELLS.fireBolt, SPELLS.guidance, SPELLS.eldritchBlast, SPELLS.frostBolt)];

    expect(trimPicks(warlock(3, picks), spellCatalog, spells)).toEqual({
      picks: [boon, buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt, SPELLS.guidance, SPELLS.eldritchBlast)],
      notices: [
        "Removed Eyebite from Cantrips: no longer allowed.",
        "Removed 1 pick from Cantrips: the level allows 3.",
      ],
    });
  });

  it("drops the spell picks of a closed choice (fixpoint)", () => {
    const blade = buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.blade] });
    const picks = [
      blade,
      buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt),
      buildSpellPick(SPELL_CHOICES.mysticArcanum, SPELLS.eyebite),
    ];

    expect(trimPicks(warlock(10, picks), spellCatalog, spells)).toEqual({
      picks: [blade],
      notices: [
        "Removed the picks of Cantrips: the choice is no longer available.",
        "Removed the picks of Mystic Arcanum (6th level): the choice is no longer available.",
      ],
    });
  });

  it("drops picks of another kind from a spell choice, and spells from the other kinds", () => {
    const picks = [
      buildPick(SPELL_CHOICES.highElfCantrip, { spellIds: [SPELLS.fireBolt], values: ["Fire Bolt"] }),
      buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense], spellIds: [SPELLS.fireBolt] }),
    ];

    expect(trimPicks(draftOf([entry(FIGHTER, 1)], picks, HIGH_ELF), spellCatalog, spells)).toEqual({
      picks: [
        buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.fireBolt),
        buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] }),
      ],
      notices: [
        // A value went: the count. A spell went: its name.
        "Removed 1 pick from Cantrip: no longer allowed.",
        "Removed Fire Bolt from Fighting Style: no longer allowed.",
      ],
    });
  });

  // Without the member list nothing says which spells fit: every stored
  // spell pick is kept (and sent) as it is; only the count is trimmed.
  it("spellTrimmingIsSkippedWithoutTheList", () => {
    const picks = [
      buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.magicMissile),
      buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.foreign),
    ];
    for (const list of [null, undefined]) {
      const result = trimPicks(warlock(1, picks, HIGH_ELF), spellCatalog, list);
      expect(result.picks).toBe(picks);
      expect(result.notices).toEqual([]);
    }

    const surplus = [buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.foreign, SPELLS.guidance)];
    expect(trimPicks(warlock(1, surplus, HIGH_ELF), spellCatalog, null)).toEqual({
      picks: [buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.foreign)],
      notices: ["Removed 1 pick from Cantrip: the level allows 1."],
    });
  });

  it("keeps the pick of a spellcasting ability chosen among several", () => {
    const casting = buildChoice(1, "Casting", 1, "ABILITY", { 1: 1 }, {
      abilityPurpose: "SPELLCASTING", abilities: ["INT", "WIS", "CHA"],
    });
    const kept = [abilities(1, "WIS")];
    expect(trimPicks(draftOf([entry(FIGHTER, 1)], kept), catalogOf([casting]), spells).picks).toBe(kept);
    expect(trimPicks(draftOf([entry(FIGHTER, 1)], [abilities(1, "STR")]), catalogOf([casting]), spells)).toEqual({
      picks: [],
      notices: ["Removed 1 pick from Casting: no longer allowed."],
    });
  });
});

describe("unfinishedChoices", () => {
  // B3a: spell choices are open choices.
  it("lists a spell choice with picks left", () => {
    const picks = [
      buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.tome] }),
      buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt),
      buildSpellPick(SPELL_CHOICES.attackCantrip, SPELLS.eldritchBlast),
    ];
    const draft = draftOf([entry(SPELL_CLASSES.warlock, 3)], picks, HIGH_ELF);

    expect(unfinishedChoices(draft, spellCatalog)).toEqual([
      { tab: "CLASS", featureId: SPELL_CHOICES.ritualBook, text: "Warlock: Book of Ancient Secrets (0/2)" },
      { tab: "CLASS", featureId: SPELL_CHOICES.tomeCantrips, text: "Warlock: Pact Boon (1/3)" },
      { tab: "SPECIES", featureId: SPELL_CHOICES.highElfCantrip, text: "High Elf: Cantrip (0/1)" },
    ]);
  });

  it("lists the choices with picks left, and omits finished and deferred ones", () => {
    const picks = [
      buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.athletics] }),
      buildPick(FEATURES.toolChoice, { values: ["SMITHS_TOOLS"] }),
    ];

    expect(unfinishedChoices(draftOf([entry(FIGHTER, 4)], picks), catalog)).toEqual([
      { tab: "CLASS", featureId: FEATURES.fightingStyle, text: "Fighter: Fighting Style (0/1)" },
      { tab: "CLASS", featureId: FEATURES.maneuvers, text: "Fighter: Maneuvers (0/2)" },
      { tab: "CLASS", featureId: FEATURES.fighterSkills, text: "Fighter: Skills (1/2)" },
      { tab: "CLASS", featureId: FEATURES.abilityScoreImprovement, text: "Fighter: Ability Score Improvement (0/1)" },
    ]);
  });

  it("names a nested choice by its top-level feature", () => {
    const picks = [
      asiScores,
      abilities(FEATURES.asiScoresChoice, "STR"),
      buildPick(FEATURES.additionalTraining, { optionIds: [FEATURES.scholar] }),
    ];
    const unfinished = unfinishedChoices(draftOf([entry(FIGHTER, 4, CHAMPION)], picks, CHANGELING), catalog);

    expect(unfinished.slice(3)).toEqual([
      { tab: "CLASS", featureId: FEATURES.asiScoresChoice, text: "Fighter: Ability Score Improvement (1/2)" },
      { tab: "CLASS", featureId: FEATURES.scholarSkill, text: "Champion: Additional Training (0/1)" },
    ]);
  });

  it("omits a finished ability choice and lists a species one", () => {
    const full = [asiScores, abilities(FEATURES.asiScoresChoice, "STR", "STR")];

    expect(unfinishedChoices(draftOf([entry(FIGHTER, 4)], full, VARIANT_HUMAN), catalog).slice(3)).toEqual([
      { tab: "SPECIES", featureId: FEATURES.variantScores, text: "Variant Human: Ability Score Increase (0/2)" },
    ]);
  });

  it("labels subclass and species choices by their own name", () => {
    expect(unfinishedChoices(draftOf([entry(FIGHTER, 3, CHAMPION)]), catalog).slice(3)).toEqual([
      { tab: "CLASS", featureId: FEATURES.additionalTraining, text: "Champion: Additional Training (0/1)" },
      { tab: "SPECIES", featureId: FEATURES.toolChoice, text: "Hill Dwarf: Tool Proficiency (0/1)" },
    ]);
  });

  // B2b: feat choices are listed by unfinishedFeatItems.
  it("omits a feat choice", () => {
    expect(unfinishedChoices(draftOf([entry(FIGHTER, 4)], [asiFeat], CHANGELING), catalog).slice(3)).toEqual([]);
  });
});

// B2b P6 and F9: the pick rules the feats share (the server's PickRules).
describe("validatePicks (B2b)", () => {
  const labels: ProficiencyLabelsDTO = {
    armorProficiencies: { LIGHT_ARMOR: "Light Armor" },
    weaponProficiencies: {},
    toolProficiencies: { THIEVES_TOOLS: "Thieves' tools", SMITHS_TOOLS: "Smith's tools" },
    languages: {},
  };
  const TWO = 600;
  const twoCategory = (second: "TOOL" | "ARMOR", first: "SKILL" | "TOOL" = "SKILL") =>
    catalogOf([buildChoice(TWO, "Training", 1, "PROFICIENCY", { 1: 3 }, {
      proficiencyCategory: first,
      secondProficiencyCategory: second,
    })]);
  const validateOn = (source: CharacterCatalog, picks: PickDraft[]) =>
    validatePicks(draftOf([entry(FIGHTER, 1)], picks), source, [], labels);
  const error = (message: string) => [{ tab: "CLASS", field: `picks[${TWO}]`, message }];

  it("pickEntryOnAFeatChoice", () => {
    const feat = buildPick(FEATURES.asiFeatChoice, { optionIds: [FEATURES.defense] });
    const values = buildPick(FEATURES.asiFeatChoice, { values: ["LUTE", "FLUTE"] });
    for (const pick of [feat, values]) {
      expect(validatePicks(draftOf([entry(FIGHTER, 4)], [asiFeat, pick]), catalog, [], labels)).toEqual([
        { tab: "CLASS", field: `picks[${FEATURES.asiFeatChoice}]`, message: "Unknown option." },
      ]);
    }
  });

  it("twoCategoryChoiceTakesSkillsAndValues", () => {
    expect(validateOn(twoCategory("TOOL"), [
      buildPick(TWO, { skillIds: [SKILLS.arcana, SKILLS.history], values: ["THIEVES_TOOLS"] }),
    ])).toEqual([]);
  });

  it("twoCategoryChoiceRejectsAnUnknownValue", () => {
    expect(validateOn(twoCategory("TOOL"), [buildPick(TWO, { values: ["BANJO"] })]))
      .toEqual(error("Unknown proficiency."));
    expect(validateOn(twoCategory("TOOL"), [buildPick(TWO, { values: ["LIGHT_ARMOR"] })]))
      .toEqual(error("Unknown proficiency."));
  });

  it("twoCategoryChoiceWithoutSkillRejectsASkill", () => {
    expect(validateOn(twoCategory("ARMOR", "TOOL"), [buildPick(TWO, { values: ["LIGHT_ARMOR", "SMITHS_TOOLS"] })]))
      .toEqual([]);
    expect(validateOn(twoCategory("ARMOR", "TOOL"), [buildPick(TWO, { skillIds: [SKILLS.arcana] })]))
      .toEqual(error("Unknown proficiency."));
  });

  it("twoCategoryChoiceRejectsADuplicate", () => {
    expect(validateOn(twoCategory("TOOL"), [buildPick(TWO, { skillIds: [SKILLS.arcana, SKILLS.arcana] })]))
      .toEqual(error("This is already picked."));
    expect(validateOn(twoCategory("TOOL"), [buildPick(TWO, { values: ["SMITHS_TOOLS", "SMITHS_TOOLS"] })]))
      .toEqual(error("This is already picked."));
  });

  it("twoCategoryChoiceCountsEveryPick", () => {
    expect(validateOn(twoCategory("TOOL"), [
      buildPick(TWO, { skillIds: [SKILLS.arcana, SKILLS.history], values: ["THIEVES_TOOLS", "SMITHS_TOOLS"] }),
    ])).toEqual(error("Pick at most 3."));
  });

  it("trimPicks keeps both kinds of a two-category choice", () => {
    const pick = buildPick(TWO, { skillIds: [SKILLS.arcana, 999], values: ["THIEVES_TOOLS"] });
    expect(trimPicks(draftOf([entry(FIGHTER, 1)], [pick]), twoCategory("TOOL"))).toEqual({
      picks: [buildPick(TWO, { skillIds: [SKILLS.arcana], values: ["THIEVES_TOOLS"] })],
      notices: ["Removed 1 pick from Training: no longer allowed."],
    });
  });

  it("trimPicks drops a pick on a feat choice", () => {
    const pick = buildPick(FEATURES.asiFeatChoice, { optionIds: [FEATURES.defense] });
    expect(trimPicks(draftOf([entry(FIGHTER, 4)], [asiFeat, pick]), catalog)).toEqual({
      picks: [asiFeat],
      notices: ["Removed 1 pick from Feat: no longer allowed."],
    });
  });
});

describe("proficientSkillIds", () => {
  const ids = (draft: CharacterDraft, baseline: number[] = [], except?: number, source: CharacterCatalog = catalog) =>
    [...proficientSkillIds(draft, source, baseline, except)].sort((a, b) => a - b);

  it("starts from the baseline", () => {
    expect(ids(draftOf([entry(FIGHTER, 1)], [], CHANGELING), [SKILLS.arcana])).toEqual([SKILLS.arcana]);
  });

  it("adds the species' granted skill", () => {
    expect(ids(draftOf([entry(FIGHTER, 1)]))).toEqual([SKILLS.perception]);
  });

  it("adds the skills picked in the same draft", () => {
    const picks = [buildPick(FEATURES.rogueSkills, { skillIds: [SKILLS.stealth] })];

    expect(ids(draftOf([entry(ROGUE, 1)], picks, CHANGELING))).toEqual([SKILLS.stealth]);
  });

  it("leaves out the picks of the excepted choice", () => {
    const picks = [
      buildPick(FEATURES.rogueSkills, { skillIds: [SKILLS.stealth] }),
      buildPick(FEATURES.multiclassSkill, { skillIds: [SKILLS.arcana] }),
    ];
    const draft = draftOf([entry(FIGHTER, 1), entry(ROGUE, 1)], picks, CHANGELING);

    expect(ids(draft)).toEqual([SKILLS.arcana]);
    expect(ids(draft, [], FEATURES.multiclassSkill)).toEqual([]);
  });

  // P3: an Expertise choice that requires proficiency grants none itself.
  it("leaves out the picks of a requiring Expertise choice", () => {
    const picks = [buildPick(FEATURES.expertise, { skillIds: [SKILLS.arcana] })];

    expect(ids(draftOf([entry(ROGUE, 1)], picks, CHANGELING))).toEqual([]);
  });

  it("counts the picks of an Expertise choice without the requirement", () => {
    const blessings = buildChoice(1, "Blessings of Knowledge", 1, "PROFICIENCY", { 1: 2 }, {
      proficiencyCategory: "SKILL",
      proficiencyLevel: "EXPERTISE",
    });
    const draft = draftOf([entry(FIGHTER, 1)], [buildPick(1, { skillIds: [SKILLS.arcana] })]);

    expect(ids(draft, [], undefined, catalogOf([blessings]))).toEqual([SKILLS.arcana]);
  });

  it("leaves out picks of a choice that is not open and of non-skill choices", () => {
    const picks = [
      buildPick(FEATURES.rogueSkills, { skillIds: [SKILLS.stealth] }),
      buildPick(FEATURES.toolChoice, { skillIds: [SKILLS.arcana] }),
    ];

    expect(ids(draftOf([entry(FIGHTER, 1)], picks))).toEqual([SKILLS.perception]);
  });

  it("respects firstClassOnly on a class grant", () => {
    const proficiencies = buildFeature({ id: 1, name: "Proficiencies", passives: [buildSkillGrant(1, SKILLS.athletics, true)] });
    const granting: CharacterCatalog = {
      ...catalog,
      classes: [...catalog.classes, buildCatalogClass({ id: 8, name: "Ranger", features: [proficiencies], subclasses: [] })],
    };

    expect(ids(draftOf([entry(8, 1)], [], CHANGELING), [], undefined, granting)).toEqual([SKILLS.athletics]);
    expect(ids(draftOf([entry(FIGHTER, 1), entry(8, 1)], [], CHANGELING), [], undefined, granting)).toEqual([]);
  });

  it("counts the grants of reached features and picked options only", () => {
    const reached = buildFeature({ id: 1, name: "Reached", passives: [buildSkillGrant(1, SKILLS.athletics)] });
    const later = buildFeature({ id: 2, name: "Later", level: 5, passives: [buildSkillGrant(2, SKILLS.stealth)] });
    const style = buildChoice(10, "Style", 1, "OPTIONS", { 1: 1 }, {
      options: [
        { ...buildOption(11, "Picked", 1), passives: [buildSkillGrant(3, SKILLS.history)] },
        { ...buildOption(12, "Unpicked", 1), passives: [buildSkillGrant(4, SKILLS.insight)] },
      ],
    });
    const draft = draftOf([entry(FIGHTER, 1)], [buildPick(10, { optionIds: [11] })]);

    expect(ids(draft, [], undefined, catalogOf([reached, later, style]))).toEqual([SKILLS.athletics, SKILLS.history]);
  });

  // B2b final review: a Variant Human Rogue whose Skilled picks Stealth may
  // take Expertise in Stealth.
  it("expertiseAcceptsASkillPickedThroughAFeat", () => {
    const featCatalog = buildFeatCatalog();
    const expertise = buildPick(FEATURES.expertise, { skillIds: [SKILLS.stealth] });
    const skilled = (skillIds: number[]) => buildFeatDraft(FEATS.skilled, FEAT_PARTS.variantFeat,
      [buildPick(FEAT_PARTS.skilledPicks, { skillIds })]);
    const draft = buildValidDraft({
      classes: [entry(ROGUE, 1)], speciesId: VARIANT_HUMAN, picks: [expertise], feats: [skilled([SKILLS.stealth])],
    });

    expect(ids(draft, [], undefined, featCatalog)).toEqual([SKILLS.stealth]);
    expect(validatePicks(draft, featCatalog, [])).toEqual([]);
    expect(validatePicks({ ...draft, feats: [skilled([])] }, featCatalog, [])).toEqual([
      { tab: "CLASS", field: `picks[${FEATURES.expertise}]`, message: "You need proficiency in this skill first." },
    ]);
  });

  it("leaves out a feat's skill picks on a closed feat choice", () => {
    const draft = buildValidDraft({
      classes: [entry(ROGUE, 1)], speciesId: CHANGELING,
      feats: [buildFeatDraft(FEATS.skilled, FEAT_PARTS.variantFeat,
        [buildPick(FEAT_PARTS.skilledPicks, { skillIds: [SKILLS.stealth] })])],
    });

    expect(ids(draft, [], undefined, buildFeatCatalog())).toEqual([]);
  });
});

// Mirrors the pick cases of the server's ActiveFeatureResolverTest (scoreIncreases).
describe("abilityPickIncreases", () => {
  const asi = (level: number, ...picked: Ability[]) =>
    draftOf([entry(FIGHTER, level)], [asiScores, abilities(FEATURES.asiScoresChoice, ...picked)], CHANGELING);
  const variant = (...picked: Ability[]) =>
    draftOf([entry(FIGHTER, 1)], [abilities(FEATURES.variantScores, ...picked)], VARIANT_HUMAN);

  it("abilityPicksOfAnOpenChoiceAreIncreases", () => {
    expect(abilityPickIncreases(variant("STR", "DEX"), catalog)).toEqual([
      { ability: "STR", amount: 1, label: "Variant Human" },
      { ability: "DEX", amount: 1, label: "Variant Human" },
    ]);
  });

  it("asiPicksAreIncreasesLabelledByTheTopFeature", () => {
    expect(abilityPickIncreases(asi(4, "CON", "CON"), catalog)).toEqual([
      { ability: "CON", amount: 1, label: "Fighter level 4" },
      { ability: "CON", amount: 1, label: "Fighter level 4" },
    ]);
  });

  it("asiPicksWithoutTheirOptionAreIgnored", () => {
    const picks = [abilities(FEATURES.asiScoresChoice, "CON", "CON")];

    expect(abilityPickIncreases(draftOf([entry(FIGHTER, 4)], picks, CHANGELING), catalog)).toEqual([]);
    expect(abilityPickIncreases(draftOf([entry(FIGHTER, 4)], [asiFeat, ...picks], CHANGELING), catalog)).toEqual([]);
  });

  // B3a: a picked spellcasting ability is an open ABILITY choice too.
  it("spellcastingAbilityPickIsNoIncrease", () => {
    const casting = buildChoice(1, "Casting", 1, "ABILITY", { 1: 1 }, {
      abilityPurpose: "SPELLCASTING", abilities: ["INT", "WIS", "CHA"],
    });
    const draft = draftOf([entry(FIGHTER, 1)], [abilities(1, "WIS")]);

    expect(names(openChoices(draft, catalogOf([casting])))).toEqual(["Casting"]);
    expect(abilityPickIncreases(draft, catalogOf([casting]))).toEqual([]);
  });

  it("closedChoiceAbilityPicksAreIgnored", () => {
    expect(abilityPickIncreases(asi(3, "CON", "CON"), catalog)).toEqual([]);
  });

  it("surplusAbilityPicksAreIgnored", () => {
    expect(abilityPickIncreases(variant("STR", "DEX", "CON"), catalog).map((i) => i.ability)).toEqual(["STR", "DEX"]);
  });

  it("thirdRepeatIsIgnored", () => {
    const triple = buildScoreChoice(1, "Triple", 1, undefined, true);
    triple.pickCounts = [{ level: 1, picks: 3 }];
    const draft = draftOf([entry(FIGHTER, 1)], [abilities(1, "STR", "STR", "STR")]);

    expect(abilityPickIncreases(draft, catalogOf([triple])).map((i) => i.ability)).toEqual(["STR", "STR"]);
  });

  it("repeatWithoutAllowRepeatCountsOnce", () => {
    expect(abilityPickIncreases(variant("STR", "STR"), catalog).map((i) => i.ability)).toEqual(["STR"]);
  });

  it("noPicksNoIncreases", () => {
    expect(abilityPickIncreases(draftOf([entry(FIGHTER, 4)], [asiScores], VARIANT_HUMAN), catalog)).toEqual([]);
    expect(abilityPickIncreases(draftOf([entry(FIGHTER, 4)], null as unknown as PickDraft[]), catalog)).toEqual([]);
  });

  it("ignores an unknown ability and picks on a choice of another type", () => {
    const picks = [
      abilities(FEATURES.variantScores, "LUCK" as Ability, "WIS"),
      abilities(FEATURES.fightingStyle, "STR"),
    ];

    expect(abilityPickIncreases(draftOf([entry(FIGHTER, 1)], picks, VARIANT_HUMAN), catalog)).toEqual([
      { ability: "WIS", amount: 1, label: "Variant Human" },
    ]);
  });

  it("labels class and subclass picks by the level of their top-level feature", () => {
    const withSubclass = buildPickCatalog();
    withSubclass.classes[0].subclasses[0].features.push(buildScoreChoice(300, "Champion's Gift", 3));
    const picks = [asiScores, abilities(FEATURES.asiScoresChoice, "DEX"), abilities(300, "CHA")];

    expect(abilityPickIncreases(draftOf([entry(FIGHTER, 7, CHAMPION)], picks, CHANGELING), withSubclass)).toEqual([
      { ability: "DEX", amount: 1, label: "Fighter level 4" },
      { ability: "CHA", amount: 1, label: "Champion level 3" },
    ]);
  });
});

// Character creation C2: the draft's background is a choice source.
describe("background choices", () => {
  const backgrounds = buildBackgroundCatalog();
  const guide = { backgroundId: BACKGROUNDS.guide, replacements: [], equipmentItemIds: [ITEMS.pouch, null] };
  const withGuide = (overrides: Partial<CharacterDraft> = {}) => buildValidDraft({ background: guide, ...overrides });
  const skillPick = (...skillIds: number[]) => buildPick(BACKGROUND_PARTS.skillChoice, { skillIds });

  it("sourcesIncludeTheBackground", () => {
    const sources = choiceSources(withGuide(), backgrounds);
    const last = sources[sources.length - 1];
    expect(sources.map((s) => s.tab)).toEqual(["CLASS", "CLASS", "SPECIES", "BACKGROUND"]);
    expect(last).toMatchObject({ tab: "BACKGROUND", label: "Guide", levelBasis: 3, firstClass: false });
    expect(last.features.map((f) => f.id)).toEqual(backgrounds.backgrounds[0].features.map((f) => f.id));
  });

  it("theBackgroundsLevelBasisIsTheTotalLevel", () => {
    const draft = withGuide({ classes: [entry(FIGHTER, 3, CHAMPION), entry(ROGUE, 2)] });
    const sources = choiceSources(draft, backgrounds);
    expect(sources[sources.length - 1].levelBasis).toBe(5);
  });

  it("noBackgroundNoSource", () => {
    expect(choiceSources(buildValidDraft(), backgrounds).map((s) => s.tab)).toEqual(["CLASS", "CLASS", "SPECIES"]);
    const unknown = buildValidDraft({ background: { ...guide, backgroundId: 999 } });
    expect(choiceSources(unknown, backgrounds).map((s) => s.tab)).toEqual(["CLASS", "CLASS", "SPECIES"]);
  });

  it("itsChoiceIsOpenAndUnfinished", () => {
    const draft = withGuide();
    expect(openChoices(draft, backgrounds).map((c) => c.feature.id)).toContain(BACKGROUND_PARTS.skillChoice);
    expect(unfinishedChoices(draft, backgrounds)).toContainEqual({
      tab: "BACKGROUND", featureId: BACKGROUND_PARTS.skillChoice, text: "Guide: Trade Skill (0/1)",
    });
    const done = withGuide({ picks: [skillPick(SKILLS.arcana)] });
    expect(unfinishedChoices(done, backgrounds).some((c) => c.tab === "BACKGROUND")).toBe(false);
  });

  it("aPickOfTheBackgroundsChoiceIsValidated", () => {
    expect(validatePicks(withGuide({ picks: [skillPick(SKILLS.arcana)] }), backgrounds, [])).toEqual([]);
    expect(validatePicks(withGuide({ picks: [skillPick(999)] }), backgrounds, [])).toEqual([
      { tab: "BACKGROUND", field: `picks[${BACKGROUND_PARTS.skillChoice}]`, message: "Unknown proficiency." },
    ]);
    expect(validatePicks(withGuide({ picks: [skillPick(SKILLS.arcana, SKILLS.history)] }), backgrounds, [])).toEqual([
      { tab: "BACKGROUND", field: `picks[${BACKGROUND_PARTS.skillChoice}]`, message: "Pick at most 1." },
    ]);
  });

  it("aPickOfANotChosenBackgroundIsUnavailable", () => {
    const expected = [
      { tab: "CLASS", field: `picks[${BACKGROUND_PARTS.skillChoice}]`, message: "This choice isn't available." },
    ];
    expect(validatePicks(buildValidDraft({ picks: [skillPick(SKILLS.arcana)] }), backgrounds, [])).toEqual(expected);
    const wanderer = buildValidDraft({
      background: { backgroundId: BACKGROUNDS.wanderer, replacements: [], equipmentItemIds: [] },
      picks: [skillPick(SKILLS.arcana)],
    });
    expect(validatePicks(wanderer, backgrounds, [])).toEqual(expected);
  });

  it("aClosedChoiceOfTheDraftsBackgroundKeepsItsTab", () => {
    const catalog = structuredClone(backgrounds);
    catalog.backgrounds[0].features.push(buildChoice(790, "Later", 9, "PROFICIENCY", { 9: 1 }, {
      proficiencyCategory: "TOOL",
    }));
    const draft = withGuide({ picks: [buildPick(790, { values: ["MASONS_TOOLS"] })] });
    expect(validatePicks(draft, catalog, [])).toEqual([
      { tab: "BACKGROUND", field: "picks[790]", message: "This choice isn't available." },
    ]);
  });

  it("trimPicksDropsAPickWhoseBackgroundIsGone", () => {
    const draft = buildValidDraft({ picks: [skillPick(SKILLS.arcana)] });
    const trimmed = trimPicks(draft, backgrounds);
    expect(trimmed.picks).toEqual([]);
    expect(trimmed.notices).toHaveLength(1);
  });

  it("activeFeaturesOfTheBackgroundAreItsGrantedParts", () => {
    const source = choiceSources(withGuide(), backgrounds).find((s) => s.tab === "BACKGROUND")!;
    expect(activeFeatures(source, []).map((f) => f.id)).toEqual([
      BACKGROUND_PARTS.grantPerception, BACKGROUND_PARTS.grantSmiths, BACKGROUND_PARTS.grantStealth,
    ]);
  });

  // The server's proficientSkillIds leaves the replacement skills out; the
  // client adds the draft's own (P4).
  it("aReplacementSkillCountsForAnExpertiseCheck", () => {
    const replacement = {
      replacedSkillId: SKILLS.perception, replacedTool: null, replacementSkillId: SKILLS.arcana, replacementTool: null,
    };
    const rogue = (replacements: typeof guide["replacements"]) => buildValidDraft({
      classes: [entry(ROGUE, 3)],
      background: { ...guide, replacements },
      picks: [buildPick(FEATURES.expertise, { skillIds: [SKILLS.arcana] })],
    });
    const needs = [{
      tab: "CLASS", field: `picks[${FEATURES.expertise}]`, message: "You need proficiency in this skill first.",
    }];

    expect(validatePicks(rogue([]), backgrounds, [])).toEqual(needs);
    expect(validatePicks(rogue([replacement as never]), backgrounds, [])).toEqual([]);
    expect(proficientSkillIds(rogue([replacement as never]), backgrounds, []).has(SKILLS.arcana)).toBe(true);
    expect(proficientSkillIds(rogue([]), backgrounds, []).has(SKILLS.arcana)).toBe(false);
  });

  it("aReplacementOfAnUnknownBackgroundCountsForNothing", () => {
    const replacement = {
      replacedSkillId: SKILLS.perception, replacedTool: null, replacementSkillId: SKILLS.arcana, replacementTool: null,
    };
    const draft = buildValidDraft({
      classes: [entry(ROGUE, 3)],
      background: { backgroundId: null, replacements: [replacement], equipmentItemIds: [] },
    });
    expect(proficientSkillIds(draft, backgrounds, []).has(SKILLS.arcana)).toBe(false);
  });
});
