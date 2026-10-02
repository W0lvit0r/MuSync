import { describe, it, expect } from "vitest";
import {
  choiceSources,
  isPickable,
  openChoices,
  pickCount,
  pickOf,
  picksAt,
  proficientSkillIds,
  scopeMatches,
  togglePick,
  trimPicks,
  unfinishedChoices,
  type ChoiceSource,
  type OpenChoice,
} from "./picks";
import {
  buildCatalog,
  buildCatalogClass,
  buildCatalogSpecies,
  buildChoice,
  buildFeature,
  buildOption,
  buildPick,
  buildPickCatalog,
  buildSkillGrant,
  buildValidDraft,
  FEATURES,
  SKILLS,
} from "@/test/characterEditorFixtures";
import type { CharacterCatalog, CharacterDraft, ClassEntryDraft, PickDraft } from "@/types/CharacterEditorTypes";
import type { FeatureDTO } from "@/types/ClassesTypes";

const FIGHTER = 1;
const ROGUE = 5;
const CHAMPION = 11;
const CHANGELING = 22;

const catalog = buildPickCatalog();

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
  };
}

const names = (open: OpenChoice[]) => open.map((c) => c.feature.name);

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

  it("abilityFeatSpellsAreNotPickable", () => {
    expect(isPickable(buildChoice(1, "A", 1, "ABILITY", { 1: 1 }))).toBe(false);
    expect(isPickable(buildChoice(2, "F", 1, "FEAT", { 1: 1 }))).toBe(false);
    expect(isPickable(buildChoice(3, "S", 1, "SPELLS", { 1: 1 }))).toBe(false);
  });

  it("a choice without a selection type is an OPTIONS choice", () => {
    const untyped = buildFeature({ id: 1, kind: "CHOICE", name: "Style" });
    expect(isPickable(untyped)).toBe(true);
    expect(isPickable(buildChoice(2, "Skills", 1, "PROFICIENCY", { 1: 1 }))).toBe(true);
  });

  it("asiIsDeferred", () => {
    const asi = catalog.classes[0].features.find((f) => f.id === FEATURES.abilityScoreImprovement)!;
    expect(isPickable(asi)).toBe(false);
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
    expect(pickOf([], 7)).toEqual({ featureId: 7, optionIds: [], values: [], skillIds: [] });
    expect(pickCount(pickOf([], 7))).toBe(0);
  });

  it("merges the entries of one feature in order and counts all three lists", () => {
    const picks = [
      buildPick(7, { skillIds: [1] }),
      buildPick(8, { optionIds: [3] }),
      buildPick(7, { skillIds: [2], values: ["LUTE"] }),
    ];
    expect(pickOf(picks, 7)).toEqual({ featureId: 7, optionIds: [], values: ["LUTE"], skillIds: [1, 2] });
    expect(pickCount(pickOf(picks, 7))).toBe(3);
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
});

describe("unfinishedChoices", () => {
  it("lists the choices with picks left, and omits finished and deferred ones", () => {
    const picks = [
      buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.athletics] }),
      buildPick(FEATURES.toolChoice, { values: ["SMITHS_TOOLS"] }),
    ];

    expect(unfinishedChoices(draftOf([entry(FIGHTER, 4)], picks), catalog)).toEqual([
      { tab: "CLASS", featureId: FEATURES.fightingStyle, text: "Fighter: Fighting Style (0/1)" },
      { tab: "CLASS", featureId: FEATURES.maneuvers, text: "Fighter: Maneuvers (0/2)" },
      { tab: "CLASS", featureId: FEATURES.fighterSkills, text: "Fighter: Skills (1/2)" },
    ]);
  });

  it("labels subclass and species choices by their own name", () => {
    expect(unfinishedChoices(draftOf([entry(FIGHTER, 3, CHAMPION)]), catalog).slice(3)).toEqual([
      { tab: "CLASS", featureId: FEATURES.additionalTraining, text: "Champion: Additional Training (0/1)" },
      { tab: "SPECIES", featureId: FEATURES.toolChoice, text: "Hill Dwarf: Tool Proficiency (0/1)" },
    ]);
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
});
