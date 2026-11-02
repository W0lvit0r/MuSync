import { describe, it, expect } from "vitest";
import {
  activeFeats,
  emptyFeatChoices,
  featScoreIncreases,
  isNewFeat,
  openFeatChoices,
  originOf,
  trimDraft,
  trimFeats,
  unfinishedFeatItems,
  unmetPrerequisites,
  validateFeats,
  type FeatContext,
} from "./feats";
import { NO_SPELL_CONTEXT } from "./classSpells";
import {
  BACKGROUNDS,
  buildBackgroundCatalog,
  ITEMS,
  buildCatalogBackground,
  buildCastingCatalog,
  buildFeatCatalog,
  buildFeatContext,
  buildFeatDraft,
  buildFeature,
  buildPick,
  buildPrerequisite,
  buildScoreBonuses,
  buildCatalogSpecies,
  buildChoice,
  buildSpellPick,
  buildSpells,
  buildValidDraft,
  FEAT_PARTS,
  FEATS,
  FEATURES,
  PDF_FEATS,
  SKILLS,
  SPELL_CLASSES,
  SPELLS,
  VARIANT_HUMAN,
} from "@/test/characterEditorFixtures";
import type {
  CatalogFeat,
  CharacterCatalog,
  CharacterDraft,
  ClassEntryDraft,
  DraftFieldError,
  EditorFeat,
  FeatDraft,
  PickDraft,
} from "@/types/CharacterEditorTypes";
import type { Ability, ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import type { FeatPrerequisiteDTO } from "@/types/FeatsTypes";
import type { PassiveDTO } from "@/types/ClassesTypes";

const FIGHTER = 1;
const WIZARD = 2;
const CHAMPION = 11;
const CHANGELING = 22;

const catalog = buildFeatCatalog();

const labels: ProficiencyLabelsDTO = {
  armorProficiencies: { MEDIUM_ARMOR: "Medium Armor" },
  weaponProficiencies: {},
  toolProficiencies: { THIEVES_TOOLS: "Thieves' tools", SMITHS_TOOLS: "Smith's tools" },
  languages: {},
};

function entry(classId: number, level: number, subclassId: number | null = null): ClassEntryDraft {
  return { classId, level, subclassId };
}

// A Changeling (no species features) unless a test names another species.
function draftOf(
  classes: ClassEntryDraft[],
  picks: PickDraft[] = [],
  feats: FeatDraft[] = [],
  speciesId: number = CHANGELING,
  abilities: Partial<Record<Ability, number | null>> = {},
): CharacterDraft {
  const base = buildValidDraft();
  return buildValidDraft({ classes, picks, feats, speciesId, abilities: { ...base.abilities, ...abilities } });
}

// The ASI with its "Feat" option picked.
const asiFeat = buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiFeat] });
const onAsi = (featId: number | null, picks: PickDraft[] = [], id: number | null = null) =>
  buildFeatDraft(featId, FEATURES.asiFeatChoice, picks, id);
const onVariant = (featId: number | null, picks: PickDraft[] = []) =>
  buildFeatDraft(featId, FEAT_PARTS.variantFeat, picks);

// A Fighter 4 with the ASI's "Feat" picked, on a Variant Human.
function asiDraft(feats: FeatDraft[], abilities: Partial<Record<Ability, number | null>> = {}): CharacterDraft {
  return draftOf([entry(FIGHTER, 4)], [asiFeat], feats, VARIANT_HUMAN, abilities);
}

function stored(id: number, featId: number | null, featName: string, choiceFeatureId: number | null = null): EditorFeat {
  return { id, featId, featName, choiceFeatureId, picks: [], unmetPrerequisites: [] };
}

function imported(...storedFeats: EditorFeat[]): FeatContext {
  return buildFeatContext({ imported: true, storedFeats });
}

// B3a: the member spell list.
const spells = buildSpells();

function validate(draft: CharacterDraft, context: FeatContext = buildFeatContext()): DraftFieldError[] {
  return validateFeats(draft, catalog, context, labels, [], spells);
}

// Magic Initiate on the ASI with the given picks; wizardList / clericList
// pick its spell list.
const wizardList = buildPick(FEAT_PARTS.spellList, { optionIds: [FEAT_PARTS.wizardList] });
const clericList = buildPick(FEAT_PARTS.spellList, { optionIds: [FEAT_PARTS.clericList] });
const magicInitiate = (...picks: PickDraft[]) => asiDraft([onAsi(FEATS.magicInitiate, picks)]);

function expectSingle(errors: DraftFieldError[], field: string, message: string) {
  expect(errors).toEqual([{ tab: "FEATS", field, message }]);
}

const abilities = (featureId: number, ...picked: Ability[]) => buildPick(featureId, { abilities: picked });

// Mirrors the server's CharacterFeatValidatorTest, row for row.
describe("validateFeats", () => {
  it("validFeatOnAnAsi", () => {
    expect(validate(asiDraft([onAsi(FEATS.alert)]))).toEqual([]);
  });

  it("validFeatOnVariantHuman", () => {
    const draft = draftOf([entry(FIGHTER, 1)], [], [
      onVariant(FEATS.resilient, [abilities(FEAT_PARTS.resilientScore, "CON")]),
    ], VARIANT_HUMAN);
    expect(validate(draft)).toEqual([]);
  });

  it("unknownFeat", () => {
    expectSingle(validate(asiDraft([onAsi(999_999)])), "feats[0]", "Unknown feat.");
  });

  it("otherCampaignsFeat", () => {
    expectSingle(validate(asiDraft([onAsi(FEATS.foreign)])), "feats[0]", "Unknown feat.");
  });

  it("foreignRowId", () => {
    expectSingle(
      validate(asiDraft([onAsi(FEATS.alert, [], 999)]), imported(stored(PDF_FEATS.alert, FEATS.alert, "Alert"))),
      "feats[0]", "Unknown feat.",
    );
  });

  it("rowIdOnCreate", () => {
    expectSingle(validate(asiDraft([onAsi(FEATS.alert, [], PDF_FEATS.alert)])), "feats[0]", "Unknown feat.");
  });

  it("choiceNotOpen", () => {
    const draft = draftOf([entry(FIGHTER, 3)], [asiFeat], [onAsi(FEATS.alert)]);
    expectSingle(validate(draft), "feats[0]", "This choice isn't available.");
  });

  it("featOptionNotPicked", () => {
    const draft = draftOf([entry(FIGHTER, 4)], [], [onAsi(FEATS.alert)]);
    expectSingle(validate(draft), "feats[0]", "This choice isn't available.");
  });

  it("notAFeatChoice", () => {
    const draft = asiDraft([buildFeatDraft(FEATS.alert, FEATURES.fightingStyle)]);
    expectSingle(validate(draft), "feats[0]", "This choice isn't available.");
  });

  it("twoFeatsOnOneChoice", () => {
    expectSingle(validate(asiDraft([onAsi(FEATS.alert), onAsi(FEATS.resilient)])),
      "feats[1]", "This choice already has a feat.");
  });

  it("nonRepeatableTwice", () => {
    expectSingle(validate(asiDraft([onAsi(FEATS.alert), onVariant(FEATS.alert)])),
      "feats[1]", "This feat can only be taken once.");
  });

  it("repeatableTwice", () => {
    expect(validate(asiDraft([onAsi(FEATS.elementalAdept), onVariant(FEATS.elementalAdept)]))).toEqual([]);
  });

  it("nativeUnattached", () => {
    expectSingle(validate(asiDraft([buildFeatDraft(FEATS.alert, null)])), "feats[0]", "Attach this feat to a choice.");
  });

  it("importedUnattached", () => {
    const draft = asiDraft([buildFeatDraft(FEATS.alert, null, [], PDF_FEATS.alert)]);
    expect(validate(draft, imported(stored(PDF_FEATS.alert, FEATS.alert, "Alert")))).toEqual([]);
  });

  it("keptUnlinkedPdfRow", () => {
    const draft = asiDraft([buildFeatDraft(null, null, [], PDF_FEATS.unlinked)]);
    expect(validate(draft, imported(stored(PDF_FEATS.unlinked, null, "Lucky (PDF)")))).toEqual([]);
  });

  it("unlinkedRowCannotBeRelinked", () => {
    const draft = asiDraft([buildFeatDraft(FEATS.alert, null, [], PDF_FEATS.unlinked)]);
    expectSingle(validate(draft, imported(stored(PDF_FEATS.unlinked, null, "Lucky (PDF)"))),
      "feats[0]", "Unknown feat.");
  });

  it("unlinkedWithoutRow", () => {
    expectSingle(validate(asiDraft([onAsi(null)])), "feats[0]", "Unknown feat.");
  });

  it("newFeatClashesWithAKeptRowLaterInTheList", () => {
    const draft = asiDraft([onAsi(FEATS.alert), buildFeatDraft(FEATS.alert, null, [], PDF_FEATS.alert)]);
    expectSingle(validate(draft, imported(stored(PDF_FEATS.alert, FEATS.alert, "Alert"))),
      "feats[0]", "This feat can only be taken once.");
  });

  it("twoKeptRowsOfOneFeatStayValid", () => {
    const draft = asiDraft([
      buildFeatDraft(FEATS.alert, null, [], 71),
      buildFeatDraft(FEATS.alert, null, [], 73),
    ]);
    expect(validate(draft, imported(stored(71, FEATS.alert, "Alert"), stored(73, FEATS.alert, "Alert")))).toEqual([]);
  });

  it("featPickTooMany", () => {
    const draft = asiDraft([onAsi(FEATS.resilient, [abilities(FEAT_PARTS.resilientScore, "CON", "STR")])]);
    expectSingle(validate(draft), `feats[0].picks[${FEAT_PARTS.resilientScore}]`, "Pick at most 1.");
  });

  it("featPickNotAllowed", () => {
    const draft = asiDraft([onAsi(FEATS.athlete, [abilities(FEAT_PARTS.athleteScore, "CON")])]);
    expectSingle(validate(draft), `feats[0].picks[${FEAT_PARTS.athleteScore}]`, "Not an allowed pick.");
  });

  it("skilledSkillsAndTools", () => {
    const draft = asiDraft([onAsi(FEATS.skilled, [
      buildPick(FEAT_PARTS.skilledPicks, { skillIds: [SKILLS.athletics, SKILLS.arcana], values: ["THIEVES_TOOLS"] }),
    ])]);
    expect(validate(draft)).toEqual([]);
  });

  it("skilledUnknownValue", () => {
    const draft = asiDraft([onAsi(FEATS.skilled, [buildPick(FEAT_PARTS.skilledPicks, { values: ["BANJO"] })])]);
    expectSingle(validate(draft), `feats[0].picks[${FEAT_PARTS.skilledPicks}]`, "Unknown proficiency.");
  });

  it("skilledFourPicks", () => {
    const draft = asiDraft([onAsi(FEATS.skilled, [buildPick(FEAT_PARTS.skilledPicks, {
      skillIds: [SKILLS.athletics, SKILLS.arcana], values: ["THIEVES_TOOLS", "SMITHS_TOOLS"],
    })])]);
    expectSingle(validate(draft), `feats[0].picks[${FEAT_PARTS.skilledPicks}]`, "Pick at most 3.");
  });

  // B3a P6: a feat's spell picks are draft picks.
  it("featSpellPicksAreValid", () => {
    expect(validate(magicInitiate(
      clericList,
      buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.guidance, SPELLS.frostBolt),
      buildSpellPick(FEAT_PARTS.clericSpell, SPELLS.detectMagic),
    ))).toEqual([]);
  });

  it("featSpellOfAnotherClass", () => {
    const draft = magicInitiate(clericList, buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.guidance, SPELLS.fireBolt));
    expectSingle(validate(draft), `feats[0].picks[${FEAT_PARTS.clericCantrips}]`, "Not an allowed pick.");
  });

  it("featSpellUnderAnUnpickedOption", () => {
    const cantrip = buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.guidance);
    expectSingle(validate(magicInitiate(wizardList, cantrip)),
      `feats[0].picks[${FEAT_PARTS.clericCantrips}]`, "This choice isn't available.");
    expectSingle(validate(magicInitiate(cantrip)),
      `feats[0].picks[${FEAT_PARTS.clericCantrips}]`, "This choice isn't available.");
  });

  // B2b answered "This choice isn't available." for any pick on a spell choice.
  it("spellChoicePick", () => {
    const spell = `feats[0].picks[${FEAT_PARTS.clericSpell}]`;
    const cantrips = `feats[0].picks[${FEAT_PARTS.clericCantrips}]`;
    expectSingle(validate(magicInitiate(clericList, buildPick(FEAT_PARTS.clericSpell, { optionIds: [1] }))),
      spell, "Unknown spell.");
    expectSingle(validate(magicInitiate(clericList, buildSpellPick(FEAT_PARTS.clericSpell, 999_999))),
      spell, "Unknown spell.");
    expectSingle(
      validate(magicInitiate(clericList, buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.guidance, SPELLS.guidance))),
      cantrips, "This is already picked.",
    );
    expectSingle(
      validate(magicInitiate(clericList, buildSpellPick(FEAT_PARTS.clericSpell, SPELLS.detectMagic, SPELLS.detectMagic))),
      spell, "Pick at most 1.",
    );
  });

  it("spellOnAProficiencyChoiceOfAFeat", () => {
    const draft = asiDraft([onAsi(FEATS.skilled, [buildSpellPick(FEAT_PARTS.skilledPicks, SPELLS.fireBolt)])]);
    expectSingle(validate(draft), `feats[0].picks[${FEAT_PARTS.skilledPicks}]`, "Unknown proficiency.");
  });

  // Without the member spell list only the count, the kind and a repeat are checked.
  it("featSpellRulesAreSkippedWithoutTheList", () => {
    const unfitting = magicInitiate(clericList, buildSpellPick(FEAT_PARTS.clericCantrips, 999_999, SPELLS.fireBolt));
    expect(validateFeats(unfitting, catalog, buildFeatContext(), labels, [], null)).toEqual([]);
    expect(validateFeats(unfitting, catalog, buildFeatContext(), labels)).toEqual([]);
    const repeat = magicInitiate(clericList, buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.fireBolt, SPELLS.fireBolt));
    expectSingle(validateFeats(repeat, catalog, buildFeatContext(), labels, [], null),
      `feats[0].picks[${FEAT_PARTS.clericCantrips}]`, "This is already picked.");
  });

  it("multiAbilitySpellcastingPick", () => {
    const fey = (...picked: Ability[]) => asiDraft([onAsi(FEATS.feyTouched, [abilities(FEAT_PARTS.feyCasting, ...picked)])]);
    const field = `feats[0].picks[${FEAT_PARTS.feyCasting}]`;

    expect(validate(fey("WIS"))).toEqual([]);
    expectSingle(validate(fey("STR")), field, "Not an allowed pick.");
    expectSingle(validate(fey("INT", "WIS")), field, "Pick at most 1.");
  });

  // P7/P6: the one-ability pick stays the server's.
  it("oneAbilitySpellcastingPickIsStillUnavailable", () => {
    const draft = magicInitiate(clericList, abilities(FEAT_PARTS.clericCasting, "WIS"));
    expectSingle(validate(draft), `feats[0].picks[${FEAT_PARTS.clericCasting}]`, "This choice isn't available.");
  });

  it("nestedPickWithoutItsOption", () => {
    const draft = asiDraft([onAsi(FEATS.magicInitiate, [
      buildPick(FEAT_PARTS.spellList, { optionIds: [FEAT_PARTS.clericList] }),
      buildPick(FEAT_PARTS.wizardCantrips, { values: ["Fire Bolt"] }),
    ])]);
    expectSingle(validate(draft), `feats[0].picks[${FEAT_PARTS.wizardCantrips}]`, "This choice isn't available.");
  });

  // B2b final review: an Expertise choice that requires proficiency accepts
  // a skill the character is proficient in -- the baseline, or another
  // feat's skill pick.
  it("featExpertiseChoiceAcceptsAProficientSkill", () => {
    const SKILL_EXPERT = 320;
    const EXPERTISE = 321;
    const withExpert: CharacterCatalog = {
      ...catalog,
      feats: [...(catalog.feats ?? []), {
        id: SKILL_EXPERT, name: "Skill Expert", homebrew: false, description: "", repeatable: false,
        prerequisites: [],
        features: [buildChoice(EXPERTISE, "Expertise", 1, "PROFICIENCY", { 1: 1 }, {
          proficiencyCategory: "SKILL", proficiencyLevel: "EXPERTISE", requiresProficiency: true,
        })],
      }],
    };
    const expert = onAsi(SKILL_EXPERT, [buildPick(EXPERTISE, { skillIds: [SKILLS.stealth] })]);
    const field = `feats[0].picks[${EXPERTISE}]`;

    expectSingle(validateFeats(asiDraft([expert]), withExpert, buildFeatContext(), labels, []),
      field, "You need proficiency in this skill first.");
    expect(validateFeats(asiDraft([expert]), withExpert, buildFeatContext(), labels, [SKILLS.stealth])).toEqual([]);
    const skilled = onVariant(FEATS.skilled, [buildPick(FEAT_PARTS.skilledPicks, { skillIds: [SKILLS.stealth] })]);
    expect(validateFeats(asiDraft([expert, skilled]), withExpert, buildFeatContext(), labels, [])).toEqual([]);
  });

  it("tooFewFeatPicksIsFine", () => {
    expect(validate(asiDraft([onAsi(FEATS.resilient)]))).toEqual([]);
  });

  it("oneErrorPerEntry", () => {
    const draft = asiDraft([onAsi(999_999, [abilities(FEAT_PARTS.resilientScore, "CON", "STR")])]);
    expectSingle(validate(draft), "feats[0]", "Unknown feat.");
  });

  it("newFeatWithUnmetPrerequisiteIsAnError", () => {
    expectSingle(validate(asiDraft([onAsi(FEATS.grappler)], { STR: 10 })),
      "feats[0]", "You don't meet this feat's prerequisites.");
  });

  it("keptFeatWithUnmetPrerequisiteIsNot", () => {
    const draft = asiDraft([buildFeatDraft(FEATS.grappler, null, [], 74)], { STR: 10 });
    expect(validate(draft, imported(stored(74, FEATS.grappler, "Grappler")))).toEqual([]);
  });

  it("a stored row whose feat changes is new", () => {
    const draft = asiDraft([buildFeatDraft(FEATS.grappler, null, [], PDF_FEATS.alert)], { STR: 10 });
    expectSingle(validate(draft, imported(stored(PDF_FEATS.alert, FEATS.alert, "Alert"))),
      "feats[0]", "You don't meet this feat's prerequisites.");
  });
});

describe("isNewFeat", () => {
  it("is new without a row, or when the row's feat differs", () => {
    const context = imported(stored(PDF_FEATS.alert, FEATS.alert, "Alert"));
    expect(isNewFeat(onAsi(FEATS.alert), context)).toBe(true);
    expect(isNewFeat(onAsi(FEATS.grappler, [], PDF_FEATS.alert), context)).toBe(true);
    expect(isNewFeat(onAsi(FEATS.alert, [], PDF_FEATS.alert), context)).toBe(false);
  });
});

// A catalogue feat with the given prerequisites, for the prerequisite rules.
function featWith(prerequisites: FeatPrerequisiteDTO[], overrides: Partial<CatalogFeat> = {}): CatalogFeat {
  return {
    id: 350, name: "Test Feat", homebrew: true, description: "", repeatable: false, prerequisites, features: [],
    ...overrides,
  };
}

const STR_13 = buildPrerequisite({ type: "MIN_ABILITY", value: 13, abilities: ["STR"] });
const SPELLCASTING = buildPrerequisite({ type: "SPELLCASTING" });
const MEDIUM_ARMOR = buildPrerequisite({
  type: "PROFICIENCY", proficiencyCategory: "ARMOR", proficiencyValue: "MEDIUM_ARMOR",
});

function featById(id: number): CatalogFeat {
  return catalog.feats.find((f) => f.id === id)!;
}

function unmet(
  feat: CatalogFeat,
  draft: CharacterDraft,
  source: CharacterCatalog = catalog,
  context: FeatContext = buildFeatContext(),
  entryOf: FeatDraft | null = null,
): string[] {
  return unmetPrerequisites(feat, entryOf, draft, source, context, labels);
}

const armorGrant: PassiveDTO = {
  id: 7,
  name: "Armor",
  description: "",
  requiresAttunement: false,
  effects: [{
    id: 7, effectType: "PROFICIENCY", category: "ARMOR", value: "MEDIUM_ARMOR",
    skillDefinitionId: null, level: null, firstClassOnly: false,
  }],
};

// Mirrors the server's FeatPrerequisitesTest (F6).
describe("unmetPrerequisites", () => {
  it("minAbilityUsesTheDerivedScore", () => {
    const withStrongSpecies = buildFeatCatalog();
    withStrongSpecies.species.push(buildCatalogSpecies({
      id: 25, name: "Mountain Dwarf", parentId: null,
      features: [buildFeature({ id: 950, name: "Ability Score Increase", passives: [buildScoreBonuses(9, { STRENGTH: 2 })] })],
    }));
    const draft = draftOf([entry(FIGHTER, 1)], [], [], 25, { STR: 12 });
    expect(unmet(featById(FEATS.grappler), draft, withStrongSpecies)).toEqual([]);
    expect(unmet(featById(FEATS.grappler), draftOf([entry(FIGHTER, 1)], [], [], CHANGELING, { STR: 12 })))
      .toEqual(["STR 13+"]);
  });

  it("ownPlusOneDoesNotCount", () => {
    const strongAthlete = featWith([STR_13], { features: featById(FEATS.athlete).features });
    const own = onAsi(350, [abilities(FEAT_PARTS.athleteScore, "STR")]);
    const withFeat = buildFeatCatalog();
    withFeat.feats.push(strongAthlete);
    expect(unmet(strongAthlete, asiDraft([own], { STR: 12 }), withFeat, buildFeatContext(), own)).toEqual(["STR 13+"]);
  });

  it("anotherFeatsPlusOneCounts", () => {
    const draft = asiDraft([onVariant(FEATS.athlete, [abilities(FEAT_PARTS.athleteScore, "STR")])], { STR: 12 });
    expect(unmet(featById(FEATS.grappler), draft)).toEqual([]);
  });

  it("armorProficiencyFromAClassGrantCounts", () => {
    const armored = buildFeatCatalog();
    armored.classes[0].features.push(buildFeature({ id: 951, name: "Armor Training", passives: [armorGrant] }));
    const draft = draftOf([entry(FIGHTER, 1)]);
    expect(unmet(featById(FEATS.mediumArmorMaster), draft, armored)).toEqual([]);
    expect(unmet(featById(FEATS.mediumArmorMaster), draft)).toEqual(["proficiency with Medium Armor"]);
  });

  it("a first-class-only grant counts on the first class only", () => {
    const armored = buildFeatCatalog();
    armored.classes[0].features.push(buildFeature({
      id: 951, name: "Armor Training",
      passives: [{ ...armorGrant, effects: [{ ...armorGrant.effects[0], firstClassOnly: true } as PassiveDTO["effects"][0]] }],
    }));
    const mam = featById(FEATS.mediumArmorMaster);
    expect(unmet(mam, draftOf([entry(FIGHTER, 1), entry(WIZARD, 1)]), armored)).toEqual([]);
    expect(unmet(mam, draftOf([entry(WIZARD, 1), entry(FIGHTER, 1)]), armored))
      .toEqual(["proficiency with Medium Armor"]);
  });

  it("ownArmorGrantDoesNotCount", () => {
    const selfArmored = featWith([MEDIUM_ARMOR], { features: featById(FEATS.moderatelyArmored).features });
    const withFeat = buildFeatCatalog();
    withFeat.feats.push(selfArmored);
    const own = onAsi(350);
    expect(unmet(selfArmored, asiDraft([own]), withFeat, buildFeatContext(), own))
      .toEqual(["proficiency with Medium Armor"]);
  });

  it("anotherFeatsArmorGrantCounts", () => {
    const draft = asiDraft([onVariant(FEATS.moderatelyArmored)]);
    expect(unmet(featById(FEATS.mediumArmorMaster), draft)).toEqual([]);
  });

  // C2 P4: a replacement tool is held while the background is linked.
  it("featPrerequisitesSeeReplacementTools", () => {
    const withGuide = buildBackgroundCatalog();
    const masons = featWith([buildPrerequisite({
      type: "PROFICIENCY", proficiencyCategory: "TOOL", proficiencyValue: "MASONS_TOOLS",
    })]);
    const picked = [buildPick(FEATURES.toolChoice, { values: ["SMITHS_TOOLS"] })];
    const replaced = {
      ...draftOf([entry(FIGHTER, 1)], picked, [], 21),
      background: {
        backgroundId: BACKGROUNDS.guide,
        replacements: [{ replacedSkillId: null, replacedTool: "SMITHS_TOOLS", replacementSkillId: null, replacementTool: "MASONS_TOOLS" }],
        equipmentItemIds: [],
      },
    };
    const unreplaced = { ...replaced, background: { ...replaced.background, replacements: [] } };

    expect(unmet(masons, replaced, withGuide)).toEqual([]);
    expect(unmet(masons, unreplaced, withGuide)).toHaveLength(1);
  });

  // C2: the draft's background grants count like the species'.
  it("featPrerequisitesSeeBackgroundGrants", () => {
    const armored = buildFeatCatalog();
    armored.backgrounds.push(buildCatalogBackground({
      id: BACKGROUNDS.sage,
      name: "Squire",
      features: [buildFeature({ id: 952, name: "Armor Training", passives: [armorGrant] })],
    }));
    const draft = draftOf([entry(FIGHTER, 1)]);
    const withBackground = {
      ...draft, background: { backgroundId: BACKGROUNDS.sage, replacements: [], equipmentItemIds: [] },
    };
    expect(unmet(featById(FEATS.mediumArmorMaster), withBackground, armored)).toEqual([]);
    expect(unmet(featById(FEATS.mediumArmorMaster), draft, armored)).toEqual(["proficiency with Medium Armor"]);
  });

  it("storedProficienciesCount", () => {
    const context = buildFeatContext({ storedProficiencies: { armor: ["MEDIUM_ARMOR"], weapons: [], tools: [] } });
    expect(unmet(featById(FEATS.mediumArmorMaster), draftOf([entry(FIGHTER, 1)]), catalog, context)).toEqual([]);
  });

  it("aProficiencyPickOfAnOpenChoiceCounts", () => {
    const smith = featWith([buildPrerequisite({
      type: "PROFICIENCY", proficiencyCategory: "TOOL", proficiencyValue: "SMITHS_TOOLS",
    })]);
    const picked = draftOf([entry(FIGHTER, 1)], [buildPick(FEATURES.toolChoice, { values: ["SMITHS_TOOLS"] })], [], 21);
    expect(unmet(smith, picked)).toEqual([]);
    expect(unmet(smith, draftOf([entry(FIGHTER, 1)], [], [], 21))).toEqual(["proficiency with Smith's tools"]);
  });

  it("spellcastingFromACasterClass", () => {
    expect(unmet(featById(FEATS.warCaster), draftOf([entry(WIZARD, 1)]))).toEqual([]);
  });

  it("spellcastingFromACasterSubclass", () => {
    const knight = buildFeatCatalog();
    knight.classes[0].subclasses[0].spellcaster = true;
    expect(unmet(featById(FEATS.warCaster), draftOf([entry(FIGHTER, 3, CHAMPION)]), knight)).toEqual([]);
  });

  it("spellcastingFromTheSpecies", () => {
    const casting = buildFeatCatalog();
    casting.species.find((s) => s.id === CHANGELING)!.spellcaster = true;
    expect(unmet(featById(FEATS.warCaster), draftOf([entry(FIGHTER, 1)]), casting)).toEqual([]);
  });

  it("spellcastingFromAnotherFeat", () => {
    const draft = asiDraft([onVariant(FEATS.magicInitiate, [
      buildPick(FEAT_PARTS.spellList, { optionIds: [FEAT_PARTS.wizardList] }),
    ])]);
    expect(unmet(featById(FEATS.warCaster), draft)).toEqual([]);
  });

  it("spellcastingFromImportedRows", () => {
    const context = buildFeatContext({ importedSpellcasting: true });
    expect(unmet(featById(FEATS.warCaster), draftOf([entry(FIGHTER, 1)]), catalog, context)).toEqual([]);
  });

  it("nonCasterIsUnmet", () => {
    expect(unmet(featById(FEATS.warCaster), draftOf([entry(FIGHTER, 1)]))).toEqual(["spellcasting"]);
  });

  it("minLevelUsesTotalLevel", () => {
    const veteran = featWith([buildPrerequisite({ type: "MIN_LEVEL", value: 4 })]);
    expect(unmet(veteran, draftOf([entry(FIGHTER, 2), entry(WIZARD, 2)]))).toEqual([]);
    expect(unmet(veteran, draftOf([entry(FIGHTER, 2), entry(WIZARD, 1)]))).toEqual(["level 4+"]);
  });

  // Imported entries without a linked class are not in the draft.
  it("unlinkedClassLevelsCountForMinLevel", () => {
    const veteran = featWith([buildPrerequisite({ type: "MIN_LEVEL", value: 6 })]);
    const draft = draftOf([entry(FIGHTER, 4)]);
    expect(unmet(veteran, draft, catalog, buildFeatContext({ unlinkedClassLevels: 3 }))).toEqual([]);
    expect(unmet(veteran, draft)).toEqual(["level 6+"]);
  });

  // The player's own rows count on top of the capped sum, as on the sheet.
  it("manualScoreBonusCountsForMinAbility", () => {
    const draft = draftOf([entry(FIGHTER, 1)], [], [], CHANGELING, { STR: 11 });
    const context = buildFeatContext({ manualScoreBonuses: { STR: 2 } });
    expect(unmet(featById(FEATS.grappler), draft, catalog, context)).toEqual([]);
    expect(unmet(featById(FEATS.grappler), draft)).toEqual(["STR 13+"]);
  });

  it("otherFeatsFlatScoreEffectCounts", () => {
    const withStrong = buildFeatCatalog();
    withStrong.feats.push(featWith([], {
      id: 351, name: "Strong",
      features: [buildFeature({ id: 952, name: "Might", passives: [buildScoreBonuses(8, { STRENGTH: 1 })] })],
    }));
    const draft = asiDraft([onVariant(351)], { STR: 12 });
    expect(unmet(featById(FEATS.grappler), draft, withStrong)).toEqual([]);
    expect(unmet(featById(FEATS.grappler), asiDraft([], { STR: 12 }), withStrong)).toEqual(["STR 13+"]);
  });

  it("requiredFeatLooksAtOtherActiveRows", () => {
    const follower = featWith([buildPrerequisite({ type: "FEAT", requiredFeatId: FEATS.alert, requiredFeatName: "Alert" })]);
    expect(unmet(follower, asiDraft([onVariant(FEATS.alert)]))).toEqual([]);
    // The Alert entry's choice is closed below level 4: it is not active.
    const closed = draftOf([entry(FIGHTER, 3)], [asiFeat], [onAsi(FEATS.alert)]);
    expect(unmet(follower, closed)).toEqual(["feat 'Alert'"]);
  });

  it("textIsNeverChecked", () => {
    expect(unmet(featWith([buildPrerequisite({ type: "TEXT", text: "A trained heart" })]), draftOf([entry(FIGHTER, 1)])))
      .toEqual([]);
  });

  it("unmetTextsKeepTheExistingWording", () => {
    const everything = featWith([
      buildPrerequisite({ type: "MIN_ABILITY", value: 13, abilities: ["DEX", "STR"] }),
      SPELLCASTING,
      MEDIUM_ARMOR,
      buildPrerequisite({ type: "MIN_LEVEL", value: 4 }),
      buildPrerequisite({ type: "FEAT", requiredFeatId: 999, requiredFeatName: "X" }),
    ]);
    const draft = draftOf([entry(FIGHTER, 1)], [], [], CHANGELING, { STR: 10, DEX: 10 });
    expect(unmet(everything, draft)).toEqual([
      "STR or DEX 13+", "spellcasting", "proficiency with Medium Armor", "level 4+", "feat 'X'",
    ]);
    expect(unmetPrerequisites(everything, null, draft, catalog, buildFeatContext())[2])
      .toBe("proficiency with MEDIUM_ARMOR");
  });
});

describe("open feat choices and active feats", () => {
  it("lists the open FEAT choices, and the empty ones", () => {
    const draft = asiDraft([onAsi(FEATS.alert)]);
    expect(openFeatChoices(draft, catalog).map((c) => c.feature.id)).toEqual([FEATURES.asiFeatChoice, FEAT_PARTS.variantFeat]);
    expect(emptyFeatChoices(draft, catalog).map((c) => c.feature.id)).toEqual([FEAT_PARTS.variantFeat]);
  });

  it("drops an entry on a closed choice, keeps the unattached ones", () => {
    const closed = onAsi(FEATS.alert);
    const unattached = buildFeatDraft(FEATS.resilient, null, [], PDF_FEATS.alert);
    const open = onVariant(FEATS.skilled);
    const draft = draftOf([entry(FIGHTER, 3)], [asiFeat], [closed, unattached, open], VARIANT_HUMAN);
    expect(activeFeats(draft, catalog)).toEqual([unattached, open]);
  });

  it("keeps every entry when none is attached", () => {
    const feats = [buildFeatDraft(FEATS.alert, null, [], 1), buildFeatDraft(FEATS.skilled, null, [], 2)];
    expect(activeFeats(draftOf([entry(FIGHTER, 1)], [], feats), catalog)).toBe(feats);
  });
});

describe("trimFeats", () => {
  it("removes a native feat whose choice closed", () => {
    const draft = draftOf([entry(FIGHTER, 3)], [asiFeat], [onAsi(FEATS.alert)]);
    expect(trimFeats(draft, catalog, buildFeatContext())).toEqual({
      feats: [],
      notices: ["Removed Alert: its choice is no longer available."],
    });
  });

  it("detaches an imported character's feat whose choice closed", () => {
    const draft = draftOf([entry(FIGHTER, 3)], [asiFeat], [onAsi(FEATS.alert, [], PDF_FEATS.alert)]);
    const context = imported(stored(PDF_FEATS.alert, FEATS.alert, "Alert", FEATURES.asiFeatChoice));
    expect(trimFeats(draft, catalog, context)).toEqual({
      feats: [buildFeatDraft(FEATS.alert, null, [], PDF_FEATS.alert)],
      notices: ["Alert is no longer attached to a choice."],
    });
  });

  // B2b final review: only a stored row is detached; a new entry has none.
  it("newEntryOnAClosedChoiceIsRemovedOnImportedCharacters", () => {
    const draft = draftOf([entry(FIGHTER, 3)], [asiFeat], [onAsi(FEATS.alert)]);
    expect(trimFeats(draft, catalog, imported())).toEqual({
      feats: [],
      notices: ["Removed Alert: its choice is no longer available."],
    });
  });

  it("trims a feat's picks like the character's picks", () => {
    const draft = asiDraft([
      onAsi(FEATS.resilient, [abilities(FEAT_PARTS.resilientScore, "CON", "STR")]),
      onVariant(FEATS.athlete, [abilities(FEAT_PARTS.athleteScore, "CON")]),
    ]);
    expect(trimFeats(draft, catalog, buildFeatContext())).toEqual({
      feats: [
        onAsi(FEATS.resilient, [abilities(FEAT_PARTS.resilientScore, "CON")]),
        onVariant(FEATS.athlete, []),
      ],
      notices: [
        "Removed 1 pick from Resilient — Ability Score Increase: the level allows 1.",
        "Removed 1 pick from Athlete — Ability Score Increase: no longer allowed.",
      ],
    });
  });

  it("drops the picks of a closed nested choice", () => {
    const draft = asiDraft([onAsi(FEATS.magicInitiate, [
      buildPick(FEAT_PARTS.spellList, { optionIds: [FEAT_PARTS.clericList] }),
      buildPick(FEAT_PARTS.wizardCantrips, { values: ["Fire Bolt"] }),
    ])]);
    expect(trimFeats(draft, catalog, buildFeatContext())).toEqual({
      feats: [onAsi(FEATS.magicInitiate, [buildPick(FEAT_PARTS.spellList, { optionIds: [FEAT_PARTS.clericList] })])],
      notices: ["Removed the picks of Magic Initiate — Cantrips: the choice is no longer available."],
    });
  });

  // B3a S15
  it("storedFeatSpellThatNoLongerFitsIsTrimmed", () => {
    const draft = magicInitiate(
      clericList,
      buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.fireBolt, SPELLS.guidance),
      buildSpellPick(FEAT_PARTS.clericSpell, SPELLS.magicMissile),
    );
    expect(trimFeats(draft, catalog, buildFeatContext(), spells)).toEqual({
      feats: [onAsi(FEATS.magicInitiate, [clericList, buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.guidance)])],
      notices: [
        "Removed Fire Bolt from Magic Initiate — Cantrips: no longer allowed.",
        "Removed Magic Missile from Magic Initiate — 1st-level Spell: no longer allowed.",
      ],
    });
  });

  it("trims a feat's surplus spell picks", () => {
    const draft = magicInitiate(
      clericList, buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.guidance, SPELLS.frostBolt, SPELLS.guidance),
    );
    expect(trimFeats(draft, catalog, buildFeatContext(), spells)).toEqual({
      feats: [onAsi(FEATS.magicInitiate, [
        clericList, buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.guidance, SPELLS.frostBolt),
      ])],
      notices: ["Removed 1 pick from Magic Initiate — Cantrips: the level allows 2."],
    });
  });

  it("keeps a feat's fitting spell picks and its picked spellcasting ability", () => {
    const draft = asiDraft([
      onAsi(FEATS.magicInitiate, [
        clericList,
        buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.guidance, SPELLS.frostBolt),
        buildSpellPick(FEAT_PARTS.clericSpell, SPELLS.detectMagic),
      ]),
      onVariant(FEATS.feyTouched, [abilities(FEAT_PARTS.feyCasting, "WIS")]),
    ]);
    const trimmed = trimFeats(draft, catalog, buildFeatContext(), spells);
    expect(trimmed.feats).toBe(draft.feats);
    expect(trimmed.notices).toEqual([]);
  });

  // Without the member list every stored spell pick is kept as it is.
  it("featSpellTrimmingIsSkippedWithoutTheList", () => {
    const draft = magicInitiate(
      clericList,
      buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.fireBolt, 999_999),
      buildSpellPick(FEAT_PARTS.clericSpell, SPELLS.magicMissile),
    );
    for (const list of [null, undefined]) {
      const trimmed = trimFeats(draft, catalog, buildFeatContext(), list);
      expect(trimmed.feats).toBe(draft.feats);
      expect(trimmed.notices).toEqual([]);
    }
    expect(trimDraft(draft, catalog, buildFeatContext(), null).draft).toBe(draft);
    expect(trimDraft(draft, catalog, buildFeatContext(), spells).draft.feats[0].picks).toEqual([clericList]);
  });

  it("drops the one-ability spellcasting pick the server makes", () => {
    const draft = magicInitiate(clericList, abilities(FEAT_PARTS.clericCasting, "WIS"));
    expect(trimFeats(draft, catalog, buildFeatContext(), spells)).toEqual({
      feats: [onAsi(FEATS.magicInitiate, [clericList])],
      notices: ["Removed the picks of Magic Initiate — Spellcasting Ability: the choice is no longer available."],
    });
  });

  it("returns the same list when nothing changes", () => {
    const draft = asiDraft([onAsi(FEATS.resilient, [abilities(FEAT_PARTS.resilientScore, "CON")])]);
    expect(trimFeats(draft, catalog, buildFeatContext())).toEqual({ feats: draft.feats, notices: [] });
    expect(trimFeats(draft, catalog, buildFeatContext()).feats).toBe(draft.feats);
  });

  // B3b: the rules themselves are covered in classSpells.test.ts.
  it("trims the classes' newly chosen spells when the spell context is given", () => {
    const casting = buildCastingCatalog();
    const stored = [SPELLS.guidance, SPELLS.eyebite];
    // Wizard 1 (Int 16: 4 spells): Guidance and Eyebite are stored; Magic
    // Missile fits, the Warlock's cantrip does not.
    const draft = buildValidDraft({
      abilities: { STR: 10, DEX: 12, CON: 14, INT: 16, WIS: 13, CHA: 15 },
      classes: [{
        classId: SPELL_CLASSES.wizard, level: 1, subclassId: null,
        spellIds: [...stored, SPELLS.magicMissile, SPELLS.eldritchBlast],
      }],
    });
    const context = { ...NO_SPELL_CONTEXT, baseline: { [SPELL_CLASSES.wizard]: stored } };

    const trimmed = trimDraft(draft, casting, buildFeatContext(), spells, context);
    expect(trimmed.draft.classes[0].spellIds).toEqual([...stored, SPELLS.magicMissile]);
    expect(trimmed.notices).toEqual(["Removed Eldritch Blast from Wizard: no longer allowed."]);
    // Without the context every spell would count as new: nothing is touched.
    expect(trimDraft(draft, casting, buildFeatContext(), spells).draft).toBe(draft);
    // Without the spell list nothing is trimmed either.
    expect(trimDraft(draft, casting, buildFeatContext(), null, context).draft).toBe(draft);
  });

  it("reaches a fixpoint with trimPicks", () => {
    const draft = draftOf([entry(FIGHTER, 3)], [asiFeat], [onAsi(FEATS.alert)]);
    const trimmed = trimDraft(draft, catalog, buildFeatContext());
    expect(trimmed.draft.picks).toEqual([]);
    expect(trimmed.draft.feats).toEqual([]);
    expect(trimmed.notices).toEqual([
      "Removed the picks of Ability Score Improvement: the choice is no longer available.",
      "Removed Alert: its choice is no longer available.",
    ]);
  });

  // C2: a replacement whose duplicate is gone is trimmed with the rest.
  it("trimsAReplacementWhoseDuplicateIsGone", () => {
    const withBackgrounds = buildBackgroundCatalog();
    const replacement = {
      replacedSkillId: SKILLS.perception, replacedTool: null, replacementSkillId: SKILLS.arcana, replacementTool: null,
    };
    const background = { backgroundId: BACKGROUNDS.guide, replacements: [replacement], equipmentItemIds: [] };
    // The Changeling grants no Perception.
    const trimmed = trimDraft(buildValidDraft({ speciesId: 22, size: "MEDIUM", background }), withBackgrounds, buildFeatContext());
    expect(trimmed.draft.background?.replacements).toEqual([]);
    expect(trimmed.notices).toHaveLength(1);
    expect(trimmed.notices[0]).toContain("Perception");

    const kept = buildValidDraft({ speciesId: 21, background: { ...background, equipmentItemIds: [ITEMS.pouch, null] } });
    expect(trimDraft(kept, withBackgrounds, buildFeatContext()).draft).toBe(kept);
  });
});

describe("unfinishedFeatItems", () => {
  it("lists every empty feat choice by its top-level feature", () => {
    expect(unfinishedFeatItems(asiDraft([]), catalog, buildFeatContext())).toEqual([
      { tab: "CLASS", text: "Fighter: Ability Score Improvement — Feat (0/1)" },
      { tab: "SPECIES", text: "Variant Human: Feat (0/1)" },
    ]);
  });

  it("lists a feat's choice with picks left", () => {
    const draft = asiDraft([
      onAsi(FEATS.skilled, [buildPick(FEAT_PARTS.skilledPicks, { skillIds: [SKILLS.arcana] })]),
      onVariant(FEATS.resilient, [abilities(FEAT_PARTS.resilientScore, "CON")]),
    ]);
    expect(unfinishedFeatItems(draft, catalog, buildFeatContext())).toEqual([
      { tab: "FEATS", text: "Skilled: Proficiencies (1/3)" },
    ]);
  });

  // B3a: a feat's spell choices and a spellcasting ability picked among
  // several are open choices; the one-ability choice is the server's.
  it("lists a feat's spell choices with picks left", () => {
    const draft = asiDraft([
      onAsi(FEATS.magicInitiate, [clericList, buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.guidance)]),
      onVariant(FEATS.feyTouched),
    ]);
    expect(unfinishedFeatItems(draft, catalog, buildFeatContext())).toEqual([
      { tab: "FEATS", text: "Magic Initiate: Cantrips (1/2)" },
      { tab: "FEATS", text: "Magic Initiate: 1st-level Spell (0/1)" },
      { tab: "FEATS", text: "Fey Touched: Spellcasting Ability (0/1)" },
    ]);
  });

  it("lists the unmet prerequisites of a kept feat only", () => {
    const draft = asiDraft([onAsi(FEATS.alert), buildFeatDraft(FEATS.grappler, null, [], 74)], { STR: 10 });
    expect(unfinishedFeatItems(draft, catalog, imported(stored(74, FEATS.grappler, "Grappler")))).toEqual([
      { tab: "SPECIES", text: "Variant Human: Feat (0/1)" },
      { tab: "FEATS", text: "Grappler: prerequisite not met — STR 13+" },
    ]);
    expect(unfinishedFeatItems(asiDraft([onAsi(FEATS.grappler)], { STR: 10 }), catalog, buildFeatContext()))
      .toEqual([{ tab: "SPECIES", text: "Variant Human: Feat (0/1)" }]);
  });
});

describe("featScoreIncreases", () => {
  it("counts the +1 picks of active feats, labelled by the feat", () => {
    const draft = asiDraft([onAsi(FEATS.resilient, [abilities(FEAT_PARTS.resilientScore, "CON")])]);
    expect(featScoreIncreases(draft, catalog)).toEqual([{ ability: "CON", amount: 1, label: "Resilient" }]);
  });

  it("ignores inactive feats", () => {
    const draft = draftOf([entry(FIGHTER, 3)], [asiFeat], [
      onAsi(FEATS.resilient, [abilities(FEAT_PARTS.resilientScore, "CON")]),
    ]);
    expect(featScoreIncreases(draft, catalog)).toEqual([]);
  });

  it("counts no more picks than the choice allows", () => {
    const draft = asiDraft([onAsi(FEATS.resilient, [abilities(FEAT_PARTS.resilientScore, "CON", "STR")])]);
    expect(featScoreIncreases(draft, catalog)).toEqual([{ ability: "CON", amount: 1, label: "Resilient" }]);
  });
});

describe("originOf", () => {
  it("names the choice's source", () => {
    const draft = asiDraft([onAsi(FEATS.alert), onVariant(FEATS.resilient)]);
    expect(originOf(draft.feats[0], draft, catalog)).toBe("Fighter level 4");
    expect(originOf(draft.feats[1], draft, catalog)).toBe("Variant Human");
  });

  it("an unattached PDF feat", () => {
    const pdf = buildFeatDraft(FEATS.alert, null, [], PDF_FEATS.alert);
    expect(originOf(pdf, asiDraft([pdf]), catalog)).toBe("from the PDF, not attached");
  });
});
