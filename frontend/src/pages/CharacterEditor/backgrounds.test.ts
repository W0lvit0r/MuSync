import { describe, it, expect } from "vitest";
import {
  backgroundDuplicates,
  backgroundErrors,
  backgroundOf,
  setBackground,
  trimBackground,
  unfinishedBackgroundItems,
} from "./backgrounds";
import {
  BACKGROUND_PARTS,
  BACKGROUNDS,
  buildBackgroundCatalog,
  buildCatalogBackground,
  buildChoice,
  buildFeatDraft,
  buildFeature,
  buildGrant,
  buildGrantingBackground,
  buildOption,
  buildPick,
  buildValidDraft,
  FEAT_PARTS,
  FEATS,
  FEATURES,
  ITEMS,
  SKILLS,
  VARIANT_HUMAN,
} from "@/test/characterEditorFixtures";
import type {
  BackgroundDraft,
  BackgroundReplacement,
  CharacterCatalog,
  CharacterDraft,
} from "@/types/CharacterEditorTypes";
import type { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";

const HILL_DWARF = 21;
const CHANGELING = 22;
const ROGUE = 5;
const LABELS: ProficiencyLabelsDTO = {
  armorProficiencies: {},
  weaponProficiencies: {},
  toolProficiencies: { SMITHS_TOOLS: "Smith's tools", MASONS_TOOLS: "Mason's tools", TINKERS_TOOLS: "Tinker's tools" },
  languages: {},
};

const base = buildBackgroundCatalog();

// A fresh copy of the catalogue to add a source to.
function copy(): CharacterCatalog {
  return structuredClone(base);
}

function chosen(overrides: Partial<BackgroundDraft> = {}, id: number | null = BACKGROUNDS.guide): BackgroundDraft {
  return { backgroundId: id, replacements: [], equipmentItemIds: [ITEMS.pouch, null], ...overrides };
}

// The Hill Dwarf Fighter (Perception from the species) with the given background.
function draftOf(background: BackgroundDraft | null, overrides: Partial<CharacterDraft> = {}): CharacterDraft {
  return buildValidDraft({ background, ...overrides });
}

function skillRow(replaced: number, replacement: number): BackgroundReplacement {
  return { replacedSkillId: replaced, replacedTool: null, replacementSkillId: replacement, replacementTool: null };
}

function toolRow(replaced: string, replacement: string): BackgroundReplacement {
  return { replacedSkillId: null, replacedTool: replaced, replacementSkillId: null, replacementTool: replacement };
}

// A background with these catalogue features added to the Fighter.
function withClassGrant(catalog: CharacterCatalog, ...passives: ReturnType<typeof buildGrant>[]): CharacterCatalog {
  catalog.classes[0].features.push(buildFeature({ id: 700, name: "Class grant", passives }));
  return catalog;
}

const DWARF_TOOLS = (tool: string) => buildPick(FEATURES.toolChoice, { values: [tool] });

describe("backgroundOf", () => {
  it("findsTheDraftsBackgroundInTheCatalogue", () => {
    expect(backgroundOf(draftOf(chosen()), base)?.name).toBe("Guide");
  });

  it("isNullWithoutABackgroundOrWithAnUnknownOne", () => {
    expect(backgroundOf(draftOf(null), base)).toBeNull();
    expect(backgroundOf(draftOf(chosen({}, null)), base)).toBeNull();
    expect(backgroundOf(draftOf(chosen({}, 999)), base)).toBeNull();
  });
});

// Mirrors BackgroundDraftRulesTest.
describe("backgroundDuplicates", () => {
  it("aSpeciesGrantIsADuplicate", () => {
    expect(backgroundDuplicates(draftOf(chosen()), base)).toEqual({ skillIds: [SKILLS.perception], tools: [] });
  });

  it("aClassGrantIsADuplicate", () => {
    const catalog = withClassGrant(copy(), buildGrant(7, "SKILL", SKILLS.stealth));
    const result = backgroundDuplicates(draftOf(chosen()), catalog);
    expect([...result.skillIds].sort()).toEqual([SKILLS.perception, SKILLS.stealth].sort());
  });

  it("aClassGrantOfAHigherLevelIsNotYetADuplicate", () => {
    const catalog = copy();
    catalog.classes[0].features.push(buildFeature({
      id: 701, level: 5, passives: [buildGrant(7, "SKILL", SKILLS.stealth)],
    }));
    expect(backgroundDuplicates(draftOf(chosen()), catalog).skillIds).toEqual([SKILLS.perception]);
  });

  it("aClassPickIsADuplicate", () => {
    const catalog = copy();
    catalog.backgrounds.push(buildGrantingBackground(BACKGROUNDS.sage, "Sage", { skills: [SKILLS.athletics, SKILLS.arcana] }));
    const draft = draftOf(chosen({}, BACKGROUNDS.sage), {
      picks: [buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.athletics, SKILLS.history] })],
    });
    expect(backgroundDuplicates(draft, catalog)).toEqual({ skillIds: [SKILLS.athletics], tools: [] });
  });

  it("aFeatPickIsADuplicate", () => {
    const catalog = copy();
    catalog.backgrounds.push(buildGrantingBackground(BACKGROUNDS.sage, "Sage", {
      skills: [SKILLS.arcana], tools: ["SMITHS_TOOLS"],
    }));
    const draft = draftOf(chosen({}, BACKGROUNDS.sage), {
      speciesId: VARIANT_HUMAN,
      feats: [buildFeatDraft(FEATS.skilled, FEAT_PARTS.variantFeat, [
        buildPick(FEAT_PARTS.skilledPicks, { skillIds: [SKILLS.arcana], values: ["SMITHS_TOOLS"] }),
      ])],
    });
    expect(backgroundDuplicates(draft, catalog)).toEqual({ skillIds: [SKILLS.arcana], tools: ["SMITHS_TOOLS"] });
  });

  it("aFeatsFixedGrantIsADuplicate", () => {
    const catalog = copy();
    catalog.feats.find((f) => f.id === FEATS.alert)!.features.push(
      buildFeature({ id: 800, name: "Trained", passives: [buildGrant(8, "SKILL", SKILLS.stealth)] }),
    );
    const draft = draftOf(chosen(), {
      speciesId: VARIANT_HUMAN,
      feats: [buildFeatDraft(FEATS.alert, FEAT_PARTS.variantFeat)],
    });
    // The Variant Human grants no Perception, so the feat's Stealth is the only duplicate.
    expect(backgroundDuplicates(draft, catalog).skillIds).toEqual([SKILLS.stealth]);
  });

  it("aSpeciesToolGrantIsADuplicate", () => {
    const catalog = copy();
    catalog.species.find((s) => s.id === HILL_DWARF)!.features.push(
      buildFeature({ id: 702, name: "Smith", passives: [buildGrant(9, "TOOL", "SMITHS_TOOLS")] }),
    );
    expect(backgroundDuplicates(draftOf(chosen()), catalog).tools).toEqual(["SMITHS_TOOLS"]);
  });

  it("aSpeciesToolPickIsADuplicate", () => {
    const draft = draftOf(chosen(), { picks: [DWARF_TOOLS("SMITHS_TOOLS")] });
    expect(backgroundDuplicates(draft, base).tools).toEqual(["SMITHS_TOOLS"]);
  });

  // The server's valueCategory: a value of a two-category choice is a tool when the labels know it as one.
  it("aToolPickOfAToolAndArmorChoiceIsADuplicateWhenTheLabelsKnowIt", () => {
    const catalog = copy();
    const choice = catalog.species.find((s) => s.id === HILL_DWARF)!.features.find((f) => f.id === FEATURES.toolChoice)!;
    choice.secondProficiencyCategory = "ARMOR";
    choice.allowedValues = ["SMITHS_TOOLS", "LIGHT_ARMOR"];
    const labels = { ...LABELS, armorProficiencies: { LIGHT_ARMOR: "Light armor" } };
    const tool = draftOf(chosen(), { picks: [DWARF_TOOLS("SMITHS_TOOLS")] });
    const armor = draftOf(chosen(), { picks: [DWARF_TOOLS("LIGHT_ARMOR")] });

    expect(backgroundDuplicates(tool, catalog, labels).tools).toEqual(["SMITHS_TOOLS"]);
    expect(backgroundDuplicates(armor, catalog, labels).tools).toEqual([]);
    // Without the labels the server decides.
    expect(backgroundDuplicates(tool, catalog).tools).toEqual([]);
  });

  it("anotherToolIsNotADuplicate", () => {
    const draft = draftOf(chosen(), { picks: [DWARF_TOOLS("MASONS_TOOLS")] });
    expect(backgroundDuplicates(draft, base).tools).toEqual([]);
  });

  it("itsOwnChoicePicksAreNotDuplicates", () => {
    // The Guide grants Stealth itself and picks it again in its own choice.
    const draft = draftOf(chosen(), { picks: [buildPick(BACKGROUND_PARTS.skillChoice, { skillIds: [SKILLS.stealth] })] });
    expect(backgroundDuplicates(draft, base).skillIds).toEqual([SKILLS.perception]);
  });

  it("onlyGrantedPartsAreFixed", () => {
    const catalog = copy();
    catalog.backgrounds.push(buildCatalogBackground({
      id: BACKGROUNDS.sage,
      name: "Sage",
      features: [buildChoice(750, "Gift", 1, "OPTIONS", { 1: 1 }, {
        options: [{ ...buildOption(751, "Eyes", 1), passives: [buildGrant(1, "SKILL", SKILLS.perception)] }],
      })],
    }));
    const draft = draftOf(chosen({}, BACKGROUNDS.sage), { picks: [buildPick(750, { optionIds: [751] })] });
    expect(backgroundDuplicates(draft, catalog)).toEqual({ skillIds: [], tools: [] });
  });

  it("expertiseOnlyPickIsNotADuplicate", () => {
    // A Rogue's Expertise pick of Stealth grants no proficiency itself.
    const draft = draftOf(chosen(), {
      classes: [{ classId: ROGUE, level: 3, subclassId: null }],
      picks: [buildPick(FEATURES.expertise, { skillIds: [SKILLS.stealth] })],
    });
    expect(backgroundDuplicates(draft, base).skillIds).toEqual([SKILLS.perception]);
  });

  it("anExpertiseGrantIsADuplicate", () => {
    const catalog = withClassGrant(copy(), buildGrant(7, "SKILL", SKILLS.stealth, "EXPERTISE"));
    expect(backgroundDuplicates(draftOf(chosen()), catalog).skillIds).toContain(SKILLS.stealth);
  });

  it("aHalfLevelGrantIsNotADuplicate", () => {
    const halfOther = withClassGrant(copy(), buildGrant(7, "SKILL", SKILLS.stealth, "HALF"));
    expect(backgroundDuplicates(draftOf(chosen()), halfOther).skillIds).toEqual([SKILLS.perception]);

    const halfFixed = copy();
    halfFixed.backgrounds.push(buildCatalogBackground({
      id: BACKGROUNDS.sage,
      name: "Sage",
      features: [buildFeature({ id: 760, passives: [buildGrant(1, "SKILL", SKILLS.perception, "HALF")] })],
    }));
    expect(backgroundDuplicates(draftOf(chosen({}, BACKGROUNDS.sage)), halfFixed).skillIds).toEqual([]);
  });

  it("anUnsetLevelCountsAsFull", () => {
    // The Hill Dwarf's Perception grant and the background's both carry the
    // level the fixture sets; an unset one is full as well.
    const catalog = withClassGrant(copy(), buildGrant(7, "SKILL", SKILLS.stealth, null));
    expect(backgroundDuplicates(draftOf(chosen()), catalog).skillIds).toContain(SKILLS.stealth);
  });

  it("languagesAreNeverDuplicates", () => {
    const catalog = copy();
    catalog.species.find((s) => s.id === HILL_DWARF)!.features.push(
      buildFeature({ id: 703, passives: [buildGrant(9, "LANGUAGE", "COMMON")] }),
    );
    catalog.backgrounds.push(buildCatalogBackground({
      id: BACKGROUNDS.sage,
      name: "Sage",
      features: [buildFeature({ id: 761, passives: [buildGrant(1, "LANGUAGE", "COMMON")] })],
    }));
    expect(backgroundDuplicates(draftOf(chosen({}, BACKGROUNDS.sage)), catalog)).toEqual({ skillIds: [], tools: [] });
  });

  it("hasNoDuplicatesWithoutAKnownBackground", () => {
    expect(backgroundDuplicates(draftOf(null), base)).toEqual({ skillIds: [], tools: [] });
    expect(backgroundDuplicates(draftOf(chosen({}, 999)), base)).toEqual({ skillIds: [], tools: [] });
  });
});

describe("setBackground", () => {
  it("fillsFixedRowsAndLeavesChoiceRowsUnchosen", () => {
    const result = setBackground(draftOf(null), base, BACKGROUNDS.guide);
    expect(result.background).toEqual({
      backgroundId: BACKGROUNDS.guide, replacements: [], equipmentItemIds: [ITEMS.pouch, null],
    });
  });

  it("aBackgroundWithoutEquipmentHasAnEmptyList", () => {
    expect(setBackground(draftOf(null), base, BACKGROUNDS.wanderer).background).toEqual({
      backgroundId: BACKGROUNDS.wanderer, replacements: [], equipmentItemIds: [],
    });
  });

  it("aSwitchResetsReplacementsAndEquipment", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, SKILLS.arcana)], equipmentItemIds: [ITEMS.pouch, ITEMS.saw] }));
    const result = setBackground(draft, base, BACKGROUNDS.wanderer);
    expect(result.background).toEqual({ backgroundId: BACKGROUNDS.wanderer, replacements: [], equipmentItemIds: [] });
  });

  it("picksOfTheOldBackgroundAreDroppedOnASwitch", () => {
    const fighter = buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.athletics] });
    const own = buildPick(BACKGROUND_PARTS.skillChoice, { skillIds: [SKILLS.arcana] });
    const draft = draftOf(chosen(), { picks: [fighter, own] });
    expect(setBackground(draft, base, BACKGROUNDS.wanderer).picks).toEqual([fighter]);
    expect(setBackground(draft, base, null).picks).toEqual([fighter]);
  });

  it("clearingGivesNoBackground", () => {
    expect(setBackground(draftOf(chosen()), base, null).background).toBeNull();
  });

  it("pickingTheSameBackgroundKeepsTheDraft", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, SKILLS.arcana)] }));
    expect(setBackground(draft, base, BACKGROUNDS.guide)).toBe(draft);
  });

  it("neverMutatesTheDraft", () => {
    const draft = draftOf(chosen());
    const before = structuredClone(draft);
    setBackground(draft, base, BACKGROUNDS.wanderer);
    expect(draft).toEqual(before);
  });
});

// Mirrors the "Background" part of CharacterDraftValidatorTest.
describe("backgroundErrors", () => {
  const errors = (
    draft: CharacterDraft,
    catalog = base,
    original: number | null = null,
    imported = false,
    sourcesValid = true,
    labels: ProficiencyLabelsDTO | null = null,
  ) => backgroundErrors(draft, catalog, original, imported, sourcesValid, labels);

  const problem = (field: string, message: string) => ({ tab: "BACKGROUND", field, message });

  it("absentBackgroundSkipsAll", () => {
    expect(errors(draftOf(null))).toEqual([]);
  });

  it("noBackgroundReadsNothingElse", () => {
    const draft = draftOf({
      backgroundId: null, replacements: [skillRow(1, 2)], equipmentItemIds: [999],
    });
    expect(errors(draft)).toEqual([]);
  });

  it("anUnknownBackgroundIsRejected", () => {
    expect(errors(draftOf(chosen({}, 999)))).toEqual([
      problem("background.backgroundId", "Unknown background."),
    ]);
  });

  it("aValidDraftHasNoErrors", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, SKILLS.arcana)] }));
    expect(errors(draft)).toEqual([]);
  });

  it("aReplacementOfANonDuplicateIsRejected", () => {
    // Nobody else grants Stealth.
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.stealth, SKILLS.arcana)] }));
    expect(errors(draft)).toEqual([problem("background.replacements[0]", "This proficiency isn't a duplicate.")]);
  });

  it("pdfProficienciesAreNotDuplicates", () => {
    // W1: the stored PDF proficiencies are never read; the draft has no source of Smith's tools.
    const draft = draftOf(chosen({ replacements: [toolRow("SMITHS_TOOLS", "MASONS_TOOLS")] }));
    expect(errors(draft, base, null, false, true, LABELS)).toEqual([
      problem("background.replacements[0]", "This proficiency isn't a duplicate."),
    ]);
  });

  it("namingOneDuplicateTwiceIsNotADuplicateTheSecondTime", () => {
    const draft = draftOf(chosen({
      replacements: [skillRow(SKILLS.perception, SKILLS.arcana), skillRow(SKILLS.perception, SKILLS.history)],
    }));
    expect(errors(draft)).toEqual([problem("background.replacements[1]", "This proficiency isn't a duplicate.")]);
  });

  it("aReplacementHeldByAnotherSourceIsRejected", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, SKILLS.athletics)] }), {
      picks: [buildPick(FEATURES.fighterSkills, { skillIds: [SKILLS.athletics] })],
    });
    expect(errors(draft)).toEqual([problem("background.replacements[0]", "You already have this proficiency.")]);
  });

  it("aReplacementTheBackgroundGrantsItselfIsRejected", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, SKILLS.stealth)] }));
    expect(errors(draft)).toEqual([problem("background.replacements[0]", "You already have this proficiency.")]);
  });

  it("aReplacementAnEarlierRowTookIsRejected", () => {
    const catalog = withClassGrant(copy(), buildGrant(7, "SKILL", SKILLS.stealth));
    const draft = draftOf(chosen({
      replacements: [skillRow(SKILLS.perception, SKILLS.arcana), skillRow(SKILLS.stealth, SKILLS.arcana)],
    }));
    expect(errors(draft, catalog)).toEqual([problem("background.replacements[1]", "You already have this proficiency.")]);
  });

  it("aReplacementThatIsNotAStandardSkillIsUnknown", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, 999)] }));
    expect(errors(draft)).toEqual([problem("background.replacements[0]", "Unknown proficiency.")]);
  });

  it("aReplacedSkillThatIsNeitherStandardNorADuplicateIsUnknown", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(999, SKILLS.arcana)] }));
    expect(errors(draft)).toEqual([problem("background.replacements[0]", "Unknown proficiency.")]);
  });

  it("aReplacedSkillThatIsNotStandardButADuplicateIsKnown", () => {
    const catalog = withClassGrant(copy(), buildGrant(7, "SKILL", 99));
    catalog.backgrounds.push(buildGrantingBackground(BACKGROUNDS.sage, "Sage", { skills: [99] }));
    const draft = draftOf(chosen({ replacements: [skillRow(99, SKILLS.arcana)], equipmentItemIds: [] }, BACKGROUNDS.sage));
    expect(errors(draft, catalog)).toEqual([]);
  });

  it("mixedKindsAreUnknown", () => {
    const mixed: BackgroundReplacement = {
      replacedSkillId: SKILLS.perception, replacedTool: null, replacementSkillId: null, replacementTool: "MASONS_TOOLS",
    };
    const both: BackgroundReplacement = { ...skillRow(SKILLS.perception, SKILLS.arcana), replacementTool: "MASONS_TOOLS" };
    const empty: BackgroundReplacement = {
      replacedSkillId: null, replacedTool: null, replacementSkillId: null, replacementTool: null,
    };
    const draft = draftOf(chosen({ replacements: [mixed, both, empty] }));
    expect(errors(draft)).toEqual([
      problem("background.replacements[0]", "Unknown proficiency."),
      problem("background.replacements[1]", "Unknown proficiency."),
      problem("background.replacements[2]", "Unknown proficiency."),
    ]);
  });

  it("aToolReplacementIsCheckedLikeASkillOne", () => {
    const draft = draftOf(chosen({ replacements: [toolRow("SMITHS_TOOLS", "MASONS_TOOLS")] }), {
      picks: [DWARF_TOOLS("SMITHS_TOOLS")],
    });
    expect(errors(draft, base, null, false, true, LABELS)).toEqual([]);
  });

  it("aToolReplacementHeldAlreadyIsRejected", () => {
    const catalog = copy();
    catalog.backgrounds.push(buildGrantingBackground(BACKGROUNDS.sage, "Sage", {
      tools: ["SMITHS_TOOLS", "TINKERS_TOOLS"],
    }));
    const draft = draftOf(chosen({ replacements: [toolRow("SMITHS_TOOLS", "TINKERS_TOOLS")], equipmentItemIds: [] }, BACKGROUNDS.sage), {
      picks: [DWARF_TOOLS("SMITHS_TOOLS")],
    });
    expect(errors(draft, catalog, null, false, true, LABELS)).toEqual([
      problem("background.replacements[0]", "You already have this proficiency."),
    ]);
  });

  it("anUnknownToolConstantIsUnknownWhenTheLabelsAreLoaded", () => {
    const draft = draftOf(chosen({ replacements: [toolRow("SMITHS_TOOLS", "NOT_A_TOOL")] }), {
      picks: [DWARF_TOOLS("SMITHS_TOOLS")],
    });
    expect(errors(draft, base, null, false, true, LABELS)).toEqual([
      problem("background.replacements[0]", "Unknown proficiency."),
    ]);
  });

  it("replacementsWaitForValidSources", () => {
    const draft = draftOf(chosen({
      replacements: [skillRow(SKILLS.stealth, SKILLS.arcana)], equipmentItemIds: [999, null],
    }));
    expect(errors(draft, base, null, false, false)).toEqual([problem("background.equipment[0]", "Not an allowed item.")]);
  });

  it("anItemOutsideTheRowsItemsIsRejected", () => {
    expect(errors(draftOf(chosen({ equipmentItemIds: [ITEMS.pouch, 999] })))).toEqual([
      problem("background.equipment[1]", "Not an allowed item."),
    ]);
    // A fixed row only offers its own item.
    expect(errors(draftOf(chosen({ equipmentItemIds: [ITEMS.hammer, null] })))).toEqual([
      problem("background.equipment[0]", "Not an allowed item."),
    ]);
  });

  it("aWrongLengthIsTheSameMessageOnTheList", () => {
    expect(errors(draftOf(chosen({ equipmentItemIds: [ITEMS.pouch] })))).toEqual([
      problem("background.equipment", "Not an allowed item."),
    ]);
    expect(errors(draftOf(chosen({ equipmentItemIds: [] })))).toEqual([
      problem("background.equipment", "Not an allowed item."),
    ]);
  });

  it("noItemChosenNeverBlocks", () => {
    expect(errors(draftOf(chosen({ equipmentItemIds: [null, null] })))).toEqual([]);
  });

  it("equipmentIsCheckedOnlyWhenTheBackgroundChanges", () => {
    const wrong = draftOf(chosen({ equipmentItemIds: [] }));
    expect(errors(wrong, base, BACKGROUNDS.guide)).toEqual([]);
    expect(errors(wrong, base, BACKGROUNDS.wanderer)).toEqual([problem("background.equipment", "Not an allowed item.")]);
    expect(errors(wrong, base, null)).toEqual([problem("background.equipment", "Not an allowed item.")]);
  });

  it("anImportedCharacterIsNeverCheckedForEquipment", () => {
    expect(errors(draftOf(chosen({ equipmentItemIds: [] })), base, null, true)).toEqual([]);
  });

  it("equipmentErrorsComeBeforeReplacementErrors", () => {
    const draft = draftOf(chosen({
      replacements: [skillRow(SKILLS.stealth, SKILLS.arcana)], equipmentItemIds: [ITEMS.pouch, 999],
    }));
    expect(errors(draft).map((e) => e.field)).toEqual(["background.equipment[1]", "background.replacements[0]"]);
  });
});

describe("trimBackground", () => {
  it("leavesADraftWithoutABackgroundAlone", () => {
    const draft = draftOf(null);
    expect(trimBackground(draft, base)).toEqual({ draft, notices: [] });
  });

  it("returnsTheSameDraftWhenNothingChanges", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, SKILLS.arcana)] }));
    const result = trimBackground(draft, base);
    expect(result.draft).toBe(draft);
    expect(result.notices).toEqual([]);
  });

  it("trimmedReplacementIsNamedInTheNotice", () => {
    // The Changeling grants no Perception: the duplicate is gone.
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, SKILLS.arcana)] }), { speciesId: CHANGELING, size: "MEDIUM" });
    const result = trimBackground(draft, base);
    expect(result.draft.background?.replacements).toEqual([]);
    expect(result.notices).toHaveLength(1);
    expect(result.notices[0]).toContain("Perception");
    expect(result.notices[0]).toContain("Arcana");
  });

  it("aGoneToolReplacementIsNamedByItsLabel", () => {
    const draft = draftOf(chosen({ replacements: [toolRow("SMITHS_TOOLS", "MASONS_TOOLS")] }));
    const result = trimBackground(draft, base, LABELS);
    expect(result.draft.background?.replacements).toEqual([]);
    expect(result.notices[0]).toContain("Smith's tools");
  });

  // The server reads replacements only while classes and species are valid: a
  // transitional state of the form must not lose them.
  it("keepsTheRowsWhileTheSpeciesIsNotChosen", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, SKILLS.arcana)] }), { speciesId: null });
    const result = trimBackground(draft, base);
    expect(result.draft).toBe(draft);
    expect(result.notices).toEqual([]);
  });

  it("keepsTheRowsWhileAClassLevelIsBlank", () => {
    // Stealth is no duplicate: without the gate this row would go.
    const base2 = draftOf(chosen({ replacements: [skillRow(SKILLS.stealth, SKILLS.arcana)] }));
    const draft = { ...base2, classes: base2.classes.map((entry) => ({ ...entry, level: Number.NaN })) };
    const result = trimBackground(draft, base);
    expect(result.draft).toBe(draft);
    expect(result.notices).toEqual([]);
  });

  it("keepsTheRowsThatStillHold", () => {
    const keep = skillRow(SKILLS.perception, SKILLS.arcana);
    const draft = draftOf(chosen({ replacements: [keep, skillRow(SKILLS.stealth, SKILLS.history)] }));
    const result = trimBackground(draft, base);
    expect(result.draft.background?.replacements).toEqual([keep]);
    expect(result.notices).toHaveLength(1);
  });

  it("aMissingEquipmentListIsFilledSilently", () => {
    const result = trimBackground(draftOf(chosen({ equipmentItemIds: [] })), base);
    expect(result.draft.background?.equipmentItemIds).toEqual([ITEMS.pouch, null]);
    expect(result.notices).toEqual([]);
  });

  it("aChoiceThatIsNoLongerAllowedIsClearedWithANotice", () => {
    const result = trimBackground(draftOf(chosen({ equipmentItemIds: [ITEMS.pouch, 999] })), base);
    expect(result.draft.background?.equipmentItemIds).toEqual([ITEMS.pouch, null]);
    expect(result.notices).toHaveLength(1);
    expect(result.notices[0]).toContain("Guide");
  });

  it("keepsAChoiceThatIsStillAllowed", () => {
    const draft = draftOf(chosen({ equipmentItemIds: [ITEMS.pouch, ITEMS.saw] }));
    expect(trimBackground(draft, base).draft).toBe(draft);
  });

  it("neverMutatesTheDraft", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.stealth, SKILLS.arcana)], equipmentItemIds: [] }));
    const before = structuredClone(draft);
    trimBackground(draft, base);
    expect(draft).toEqual(before);
  });
});

describe("unfinishedBackgroundItems", () => {
  const items = (draft: CharacterDraft, original: number | null = null, imported = false) =>
    unfinishedBackgroundItems(draft, base, original, imported, LABELS);

  it("hasNothingWithoutABackground", () => {
    expect(items(draftOf(null))).toEqual([]);
  });

  it("anOpenDuplicateIsListed", () => {
    const list = items(draftOf(chosen({ equipmentItemIds: [ITEMS.pouch, ITEMS.saw] })));
    expect(list).toHaveLength(1);
    expect(list[0].tab).toBe("BACKGROUND");
    expect(list[0].text).toContain("Perception");
  });

  it("aReplacedDuplicateIsNotListed", () => {
    const draft = draftOf(chosen({
      replacements: [skillRow(SKILLS.perception, SKILLS.arcana)], equipmentItemIds: [ITEMS.pouch, ITEMS.saw],
    }));
    expect(items(draft)).toEqual([]);
  });

  it("anOpenToolDuplicateIsNamedByItsLabel", () => {
    const draft = draftOf(chosen({
      replacements: [skillRow(SKILLS.perception, SKILLS.arcana)], equipmentItemIds: [ITEMS.pouch, ITEMS.saw],
    }), { picks: [DWARF_TOOLS("SMITHS_TOOLS")] });
    const list = items(draft);
    expect(list).toHaveLength(1);
    expect(list[0].text).toContain("Smith's tools");
  });

  it("anUnchosenChoiceRowIsListedOnAChange", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, SKILLS.arcana)] }));
    const list = items(draft);
    expect(list).toHaveLength(1);
    expect(list[0].tab).toBe("BACKGROUND");
    expect(list[0].text).toContain("Tool");
  });

  it("aFixedRowIsNeverListed", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, SKILLS.arcana)], equipmentItemIds: [null, ITEMS.saw] }));
    expect(items(draft)).toEqual([]);
  });

  it("equipmentIsNotListedWhenTheBackgroundIsUnchanged", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, SKILLS.arcana)] }));
    expect(items(draft, BACKGROUNDS.guide)).toEqual([]);
  });

  it("equipmentIsNotListedForAnImportedCharacter", () => {
    const draft = draftOf(chosen({ replacements: [skillRow(SKILLS.perception, SKILLS.arcana)] }));
    expect(items(draft, null, true)).toEqual([]);
  });
});
