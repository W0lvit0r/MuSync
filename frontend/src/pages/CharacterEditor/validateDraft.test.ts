import { describe, it, expect } from "vitest";
import { emptyDraft, errorFor, firstErrorTab, TAB_ORDER, validateDraft } from "./validateDraft";
import {
  BACKGROUND_PARTS,
  BACKGROUNDS,
  buildBackgroundCatalog,
  ITEMS,
  buildCatalog,
  buildCatalogClass,
  buildCatalogSubclass,
  buildCastingCatalog,
  buildChoice,
  buildFeatCatalog,
  buildFeatContext,
  buildFeatDraft,
  buildPick,
  buildPickCatalog,
  buildScoreChoice,
  buildSpellCatalog,
  buildSpellPick,
  buildSpells,
  buildValidDraft,
  FEATURES,
  HALF_ELF,
  HIGH_ELF,
  SKILLS,
  SPELL_CHOICES,
  SPELL_CLASSES,
  SPELLS,
  VARIANT_HUMAN,
} from "@/test/characterEditorFixtures";
import type {
  CatalogSpell,
  CharacterCatalog,
  CharacterDraft,
  ClassEntryDraft,
  DraftFieldError,
  FeatDraft,
  PickDraft,
} from "@/types/CharacterEditorTypes";
import type { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import { NO_SPELL_CONTEXT, type SpellContext } from "./classSpells";

const catalog = buildCatalog();

function validate(draft: CharacterDraft): DraftFieldError[] {
  return validateDraft(draft, catalog);
}

function expectSingle(draft: CharacterDraft, tab: string, field: string, message: string) {
  expect(validate(draft)).toEqual([{ tab, field, message }]);
}

describe("validateDraft", () => {
  it("accepts a valid draft", () => {
    expect(validate(buildValidDraft())).toEqual([]);
  });

  it("requires a name", () => {
    expectSingle(buildValidDraft({ name: "   " }), "GENERAL", "name", "Name is required.");
  });

  it("rejects every general text field over 255 characters", () => {
    const tooLong = "x".repeat(256);
    for (const field of ["name", "age", "faith", "hair", "skin", "eyes", "height", "weight", "gender"] as const) {
      expectSingle(buildValidDraft({ [field]: tooLong }), "GENERAL", field, "Max 255 characters.");
    }
  });

  it("accepts 255 characters and measures the name after trimming", () => {
    expect(validate(buildValidDraft({ name: "x".repeat(255), age: "x".repeat(255) }))).toEqual([]);
    expect(validate(buildValidDraft({ name: "  " + "x".repeat(255) + "  " }))).toEqual([]);
  });

  it("reports a blank name instead of its length", () => {
    expectSingle(buildValidDraft({ name: " ".repeat(300) }), "GENERAL", "name", "Name is required.");
  });

  it("requires at least one class", () => {
    expectSingle(buildValidDraft({ classes: [] }), "CLASS", "classes", "Add at least one class.");
  });

  it("rejects a class that is not in the catalogue", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 99, level: 3, subclassId: null }] }),
      "CLASS", "classes[0].classId", "Unknown class.",
    );
  });

  it("reports a null class entry as an unknown class", () => {
    const draft = buildValidDraft();
    draft.classes = [...draft.classes, null as unknown as ClassEntryDraft];
    expectSingle(draft, "CLASS", "classes[1].classId", "Unknown class.");
  });

  it("accepts a global class that a homebrew class replaces", () => {
    const withReplaced = buildCatalog();
    withReplaced.classes[0] = { ...withReplaced.classes[0], replacedById: 4 };
    withReplaced.classes.push(buildCatalogClass({ id: 4, name: "Fighter (Homebrew)", homebrew: true }));
    expect(validateDraft(buildValidDraft(), withReplaced)).toEqual([]);
  });

  it("puts a repeated class error on the later entry", () => {
    expectSingle(
      buildValidDraft({
        classes: [
          { classId: 1, level: 3, subclassId: null },
          { classId: 1, level: 2, subclassId: null },
        ],
      }),
      "CLASS", "classes[1].classId", "This class is already added.",
    );
  });

  it("rejects a level outside 1-20 or missing", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 1, level: 0, subclassId: null }] }),
      "CLASS", "classes[0].level", "Level must be between 1 and 20.",
    );
    expectSingle(
      buildValidDraft({ classes: [{ classId: 1, level: null as unknown as number, subclassId: null }] }),
      "CLASS", "classes[0].level", "Level must be between 1 and 20.",
    );
  });

  it("rejects a total level over 20 only when every level is valid", () => {
    expectSingle(
      buildValidDraft({
        classes: [
          { classId: 1, level: 15, subclassId: null },
          { classId: 2, level: 6, subclassId: null },
        ],
      }),
      "CLASS", "classes", "Total level can't exceed 20.",
    );
    expect(
      validate(buildValidDraft({
        classes: [
          { classId: 1, level: 20, subclassId: null },
          { classId: 2, level: 21, subclassId: null },
        ],
      })),
    ).toEqual([{ tab: "CLASS", field: "classes[1].level", message: "Level must be between 1 and 20." }]);
  });

  it("rejects a subclass of another class", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 1, level: 3, subclassId: 12 }] }),
      "CLASS", "classes[0].subclassId", "This subclass doesn't belong to the class.",
    );
  });

  it("rejects a subclass below its choice level", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 1, level: 2, subclassId: 11 }] }),
      "CLASS", "classes[0].subclassId", "Subclass is chosen at level 3.",
    );
  });

  it("skips the choice-level check when the level itself is invalid", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 1, level: 0, subclassId: 11 }] }),
      "CLASS", "classes[0].level", "Level must be between 1 and 20.",
    );
  });

  it("rejects a subclass for a class without a subclass choice", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 3, level: 5, subclassId: 11 }] }),
      "CLASS", "classes[0].subclassId", "This class has no subclass choice.",
    );
  });

  it("checks no subclass for an unknown class", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 99, level: 1, subclassId: 11 }] }),
      "CLASS", "classes[0].classId", "Unknown class.",
    );
  });

  it("orders class errors per entry: classId, level, subclassId", () => {
    expect(
      validate(buildValidDraft({
        classes: [
          { classId: 99, level: 0, subclassId: null },
          { classId: 1, level: 2, subclassId: 11 },
        ],
      })).map((e) => e.field),
    ).toEqual(["classes[0].classId", "classes[0].level", "classes[1].subclassId"]);
  });

  it("requires a species", () => {
    expectSingle(buildValidDraft({ speciesId: null }), "SPECIES", "speciesId", "Choose a species.");
  });

  it("rejects a species not in the catalogue", () => {
    expectSingle(buildValidDraft({ speciesId: 99 }), "SPECIES", "speciesId", "Unknown species.");
  });

  it("rejects a parent species", () => {
    expectSingle(buildValidDraft({ speciesId: 20 }), "SPECIES", "speciesId", "Choose a subspecies.");
  });

  it("requires a size for a multi-size species", () => {
    expectSingle(buildValidDraft({ speciesId: 22 }), "SPECIES", "size", "Choose a size.");
    expect(validate(buildValidDraft({ speciesId: 22, size: "SMALL" }))).toEqual([]);
  });

  it("rejects a size the species doesn't allow", () => {
    expectSingle(buildValidDraft({ size: "LARGE" }), "SPECIES", "size", "This species can't be LARGE.");
    expectSingle(buildValidDraft({ speciesId: 22, size: "LARGE" }), "SPECIES", "size", "This species can't be LARGE.");
  });

  it("requires every ability score between 1 and 20", () => {
    const draft = buildValidDraft();
    expectSingle(
      { ...draft, abilities: { ...draft.abilities, CHA: null } },
      "ABILITIES", "abilities.CHA", "Enter a score from 1 to 20.",
    );
    expectSingle(
      { ...draft, abilities: { ...draft.abilities, STR: 21 } },
      "ABILITIES", "abilities.STR", "Enter a score from 1 to 20.",
    );
    const { WIS: _omitted, ...withoutWis } = draft.abilities;
    expectSingle(
      { ...draft, abilities: withoutWis as CharacterDraft["abilities"] },
      "ABILITIES", "abilities.WIS", "Enter a score from 1 to 20.",
    );
  });

  it("reports errors in tab order", () => {
    const errors = validate(emptyDraft());
    expect(errors).toEqual([
      { tab: "GENERAL", field: "name", message: "Name is required." },
      { tab: "CLASS", field: "classes", message: "Add at least one class." },
      { tab: "SPECIES", field: "speciesId", message: "Choose a species." },
      ...(["STR", "DEX", "CON", "INT", "WIS", "CHA"] as const).map((a) => ({
        tab: "ABILITIES", field: `abilities.${a}`, message: "Enter a score from 1 to 20.",
      })),
    ]);
  });
});

describe("validateDraft with stored scores (editing an import)", () => {
  it("rejects an imported score above 20 when creating", () => {
    const draft = buildValidDraft();
    expect(validateDraft({ ...draft, abilities: { ...draft.abilities, STR: 24 } }, catalog)).toEqual([
      { tab: "ABILITIES", field: "abilities.STR", message: "Enter a score from 1 to 20." },
    ]);
  });

  it("accepts an unchanged stored score of 21-30 when editing", () => {
    const draft = buildValidDraft();
    const edited = { ...draft, abilities: { ...draft.abilities, STR: 24 } };
    expect(validateDraft(edited, catalog, { ...draft.abilities, STR: 24 })).toEqual([]);
  });

  it("rejects a changed score above 20 when editing", () => {
    const draft = buildValidDraft();
    const edited = { ...draft, abilities: { ...draft.abilities, STR: 25 } };
    expect(validateDraft(edited, catalog, { ...draft.abilities, STR: 24 })).toEqual([
      { tab: "ABILITIES", field: "abilities.STR", message: "Enter a score from 1 to 20." },
    ]);
  });

  it("rejects a stored score above 30 when editing", () => {
    const draft = buildValidDraft();
    const edited = { ...draft, abilities: { ...draft.abilities, STR: 31 } };
    expect(validateDraft(edited, catalog, { ...draft.abilities, STR: 31 })).toEqual([
      { tab: "ABILITIES", field: "abilities.STR", message: "Enter a score from 1 to 20." },
    ]);
  });

  it("a stored score only covers its own ability", () => {
    const draft = buildValidDraft();
    const edited = { ...draft, abilities: { ...draft.abilities, DEX: 24 } };
    expect(validateDraft(edited, catalog, { ...draft.abilities, STR: 24 })).toEqual([
      { tab: "ABILITIES", field: "abilities.DEX", message: "Enter a score from 1 to 20." },
    ]);
  });
});

describe("emptyDraft", () => {
  it("starts blank with no classes, species or scores", () => {
    expect(emptyDraft()).toEqual({
      name: "", age: "", faith: "", hair: "", skin: "", eyes: "", height: "", weight: "", gender: "",
      alignment: null,
      abilities: { STR: null, DEX: null, CON: null, INT: null, WIS: null, CHA: null },
      classes: [],
      speciesId: null,
      size: null,
      picks: [],
      feats: [],
      background: null,
    });
  });
});

// Mirrors the feat part of the server's CharacterDraftValidatorTest.
describe("validateDraft feats", () => {
  const featCatalog = buildFeatCatalog();
  const asiFeat = buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiFeat] });
  const unknownFeat = buildFeatDraft(999_999, FEATURES.asiFeatChoice);

  it("featErrorsComeAfterPickErrors", () => {
    const draft = buildValidDraft({
      classes: [{ classId: 1, level: 4, subclassId: 11 }],
      picks: [asiFeat, buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.archery, FEATURES.defense] })],
      feats: [unknownFeat],
    });
    expect(validateDraft(draft, featCatalog, null, [], null, buildFeatContext())).toEqual([
      { tab: "CLASS", field: `picks[${FEATURES.fightingStyle}]`, message: "Pick at most 1." },
      { tab: "FEATS", field: "feats[0]", message: "Unknown feat." },
    ]);
  });

  it("featsAreSkippedWhileClassesAreInvalid", () => {
    const draft = buildValidDraft({ classes: [{ classId: 99, level: 4, subclassId: null }], feats: [unknownFeat] });
    expect(validateDraft(draft, featCatalog, null, [], null, buildFeatContext())).toEqual([
      { tab: "CLASS", field: "classes[0].classId", message: "Unknown class." },
    ]);
  });

  it("nullFeatsAreNotValidated", () => {
    const draft = buildValidDraft({ feats: null as unknown as FeatDraft[] });
    expect(validateDraft(draft, featCatalog, null, [], null, buildFeatContext())).toEqual([]);
  });
});

// B3a: the spell rows of the server's CharacterPickValidatorTest, test for
// test. The member spell list stands in for the server's spell lookups.
describe("validateDraft spell picks", () => {
  const FIGHTER = 1;
  const WARLOCK = SPELL_CLASSES.warlock;
  const spellCatalog = buildSpellCatalog();
  const spells = buildSpells();
  const tome = buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.tome] });

  // A level 1 Fighter of the High Elf species.
  function validateElf(picks: PickDraft[], list: CatalogSpell[] | null = spells): DraftFieldError[] {
    const draft = buildValidDraft({ classes: [{ classId: FIGHTER, level: 1, subclassId: null }], speciesId: HIGH_ELF, picks });
    return validateDraft(draft, spellCatalog, null, [], null, undefined, list);
  }

  // A single-class Warlock of the given level (the Hill Dwarf of the valid draft).
  function validateWarlock(level: number, picks: PickDraft[], list: CatalogSpell[] | null = spells): DraftFieldError[] {
    const draft = buildValidDraft({ classes: [{ classId: WARLOCK, level, subclassId: null }], picks });
    return validateDraft(draft, spellCatalog, null, [], null, undefined, list);
  }

  function expectSinglePick(errors: DraftFieldError[], tab: string, featureId: number, message: string) {
    expect(errors).toEqual([{ tab, field: `picks[${featureId}]`, message }]);
  }

  it("validSpeciesCantrip", () => {
    expect(validateElf([buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.fireBolt)])).toEqual([]);
  });

  it("wrongClass", () => {
    expectSinglePick(validateElf([buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.guidance)]),
      "SPECIES", SPELL_CHOICES.highElfCantrip, "Not an allowed pick.");
  });

  it("wrongLevel", () => {
    expectSinglePick(validateElf([buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.eyebite)]),
      "SPECIES", SPELL_CHOICES.highElfCantrip, "Not an allowed pick.");
  });

  it("unknownSpell", () => {
    expectSinglePick(validateElf([buildSpellPick(SPELL_CHOICES.highElfCantrip, 999_999)]),
      "SPECIES", SPELL_CHOICES.highElfCantrip, "Unknown spell.");
  });

  // Another campaign's homebrew spell is never in the member spell list.
  it("otherCampaignsHomebrewSpell", () => {
    expectSinglePick(validateElf([buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.foreign)]),
      "SPECIES", SPELL_CHOICES.highElfCantrip, "Unknown spell.");
  });

  it("otherKindOnSpellChoice", () => {
    expectSinglePick(validateElf([buildPick(SPELL_CHOICES.highElfCantrip, { values: ["Fire Bolt"] })]),
      "SPECIES", SPELL_CHOICES.highElfCantrip, "Unknown spell.");
  });

  it("spellOnOptionsChoice", () => {
    expectSinglePick(validateElf([buildSpellPick(FEATURES.fightingStyle, SPELLS.fireBolt)]),
      "CLASS", FEATURES.fightingStyle, "Unknown option.");
  });

  // Spell ids on a skill, a value and an ability choice join their "unknown" rule.
  it("spellOnTheOtherChoiceTypes", () => {
    const validate = (speciesId: number, pick: PickDraft) => validateDraft(buildValidDraft({
      classes: [{ classId: FIGHTER, level: 1, subclassId: null }], speciesId, picks: [pick],
    }), spellCatalog, null, [], null, undefined, spells);

    expectSinglePick(validate(21, buildSpellPick(FEATURES.fighterSkills, SPELLS.fireBolt)),
      "CLASS", FEATURES.fighterSkills, "Unknown proficiency.");
    expectSinglePick(validate(21, buildSpellPick(FEATURES.toolChoice, SPELLS.fireBolt)),
      "SPECIES", FEATURES.toolChoice, "Unknown proficiency.");
    expectSinglePick(
      validate(VARIANT_HUMAN, buildPick(FEATURES.variantScores, { abilities: ["STR"], spellIds: [SPELLS.fireBolt] })),
      "SPECIES", FEATURES.variantScores, "Unknown ability.",
    );
  });

  it("sameSpellTwice", () => {
    expectSinglePick(
      validateWarlock(3, [tome, buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt, SPELLS.fireBolt)]),
      "CLASS", SPELL_CHOICES.tomeCantrips, "This is already picked.",
    );
  });

  it("tomeTakesAnyClass", () => {
    expect(validateWarlock(3, [
      tome, buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt, SPELLS.guidance, SPELLS.eldritchBlast),
    ])).toEqual([]);
  });

  it("tomeWithoutTheOption", () => {
    expectSinglePick(validateWarlock(3, [buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt)]),
      "CLASS", SPELL_CHOICES.tomeCantrips, "This choice isn't available.");
    const blade = buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.blade] });
    expectSinglePick(validateWarlock(3, [blade, buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt)]),
      "CLASS", SPELL_CHOICES.tomeCantrips, "This choice isn't available.");
  });

  it("tooManySpells", () => {
    expectSinglePick(
      validateWarlock(3, [tome, buildSpellPick(SPELL_CHOICES.tomeCantrips,
        SPELLS.fireBolt, SPELLS.guidance, SPELLS.eldritchBlast, SPELLS.frostBolt)]),
      "CLASS", SPELL_CHOICES.tomeCantrips, "Pick at most 3.",
    );
  });

  it("arcanumNeedsItsLevel", () => {
    expectSinglePick(validateWarlock(10, [buildSpellPick(SPELL_CHOICES.mysticArcanum, SPELLS.eyebite)]),
      "CLASS", SPELL_CHOICES.mysticArcanum, "This choice isn't available.");
    expect(validateWarlock(11, [buildSpellPick(SPELL_CHOICES.mysticArcanum, SPELLS.eyebite)])).toEqual([]);
  });

  it("ritualOnlyRejectsANonRitual", () => {
    expectSinglePick(validateWarlock(1, [buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.detectMagic, SPELLS.magicMissile)]),
      "CLASS", SPELL_CHOICES.ritualBook, "Not an allowed pick.");
    expect(validateWarlock(1, [buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.detectMagic)])).toEqual([]);
  });

  it("attackRollOnlyRejectsOthers", () => {
    expectSinglePick(validateWarlock(1, [buildSpellPick(SPELL_CHOICES.attackCantrip, SPELLS.guidance)]),
      "CLASS", SPELL_CHOICES.attackCantrip, "Not an allowed pick.");
    expect(validateWarlock(1, [buildSpellPick(SPELL_CHOICES.attackCantrip, SPELLS.eldritchBlast)])).toEqual([]);
  });

  // The server's order: count, unknown, not fitting, repeat.
  it("spellRulesKeepTheServersOrder", () => {
    const cantrips = (...ids: number[]) => validateWarlock(3, [tome, buildSpellPick(SPELL_CHOICES.tomeCantrips, ...ids)]);
    const message = (errors: DraftFieldError[]) => errors.map((e) => e.message);

    expect(message(cantrips(999_999, SPELLS.eyebite, SPELLS.eyebite, SPELLS.fireBolt))).toEqual(["Pick at most 3."]);
    expect(message(cantrips(999_999, SPELLS.eyebite, SPELLS.eyebite))).toEqual(["Unknown spell."]);
    expect(message(cantrips(SPELLS.eyebite, SPELLS.eyebite))).toEqual(["Not an allowed pick."]);
  });

  // The member spell list failed to load: only the count, the kind and a
  // repeat are checked; the server stays the judge of the rest.
  it("spellRulesAreSkippedWithoutTheList", () => {
    const validate = (picks: PickDraft[]) => validateElf(picks, null);
    expect(validate([buildSpellPick(SPELL_CHOICES.highElfCantrip, 999_999)])).toEqual([]);
    expect(validate([buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.guidance)])).toEqual([]);
    expectSinglePick(validate([buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.fireBolt, SPELLS.guidance)]),
      "SPECIES", SPELL_CHOICES.highElfCantrip, "Pick at most 1.");
    expectSinglePick(validate([buildPick(SPELL_CHOICES.highElfCantrip, { values: ["Fire Bolt"] })]),
      "SPECIES", SPELL_CHOICES.highElfCantrip, "Unknown spell.");
    // A caller that passes no list at all.
    const unfitting = buildValidDraft({
      classes: [{ classId: FIGHTER, level: 1, subclassId: null }],
      speciesId: HIGH_ELF,
      picks: [buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.guidance)],
    });
    expect(validateDraft(unfitting, spellCatalog)).toEqual([]);
    expectSinglePick(
      validateWarlock(3, [tome, buildSpellPick(SPELL_CHOICES.tomeCantrips, 999_999, 999_999)], null),
      "CLASS", SPELL_CHOICES.tomeCantrips, "This is already picked.",
    );
  });

  // B3a P6: a spellcasting ability picked among several goes by the rules of
  // a one-pick ability choice (B2a).
  it("multiAbilitySpellcastingPick", () => {
    const CASTING = 250;
    const catalog = buildSpellCatalog();
    catalog.classes[0].features.push(buildChoice(CASTING, "Casting", 1, "ABILITY", { 1: 1 }, {
      abilityPurpose: "SPELLCASTING", abilities: ["INT", "WIS", "CHA"],
    }));
    const validate = (...picked: string[]) => validateDraft(buildValidDraft({
      classes: [{ classId: FIGHTER, level: 1, subclassId: null }],
      picks: [buildPick(CASTING, { abilities: picked as PickDraft["abilities"] })],
    }), catalog, null, [], null, undefined, spells);

    expect(validate("WIS")).toEqual([]);
    expectSinglePick(validate("STR"), "CLASS", CASTING, "Not an allowed pick.");
    expectSinglePick(validate("INT", "WIS"), "CLASS", CASTING, "Pick at most 1.");
    expectSinglePick(validate("LUCK"), "CLASS", CASTING, "Unknown ability.");
  });
});

// Mirrors the server's CharacterPickValidatorTest, test for test.
describe("validateDraft picks", () => {
  const FIGHTER = 1;
  const ROGUE = 5;
  const BARD = 6;
  const CLERIC = 7;
  const CHAMPION = 11;
  const KNOWLEDGE_DOMAIN = 71;
  const CUSTOM_SKILL = 77;
  const BARD_SKILLS = 150;
  const BARD_EXPERTISE = 151;
  const BLESSINGS = 160;
  const CHANGELING_LANGUAGE = 170;
  const DWARF_LANGUAGE = 171;
  const DWARF_LATE_CHOICE = 172;
  const TRIPLE = 173;

  const labels: ProficiencyLabelsDTO = {
    armorProficiencies: {},
    weaponProficiencies: {},
    toolProficiencies: { SMITHS_TOOLS: "Smith's tools", MASONS_TOOLS: "Mason's tools", LUTE: "Lute" },
    languages: { ELVISH: "Elvish" },
  };

  // buildPickCatalog() plus: a Bard (any-skill Skills, Expertise), a Cleric
  // with the Knowledge Domain (an Expertise choice without the requirement),
  // a language choice on the Hill Dwarf and on the Changeling, a Hill
  // Dwarf choice at level 5, and a Fighter score choice of three picks that
  // allows a repeat.
  function pickCatalog(): CharacterCatalog {
    const result = buildPickCatalog();
    result.classes[0].features.push({
      ...buildScoreChoice(TRIPLE, "Triple", 4, undefined, true),
      pickCounts: [{ level: 4, picks: 3 }],
    });
    result.classes.push(
      buildCatalogClass({
        id: BARD,
        name: "Bard",
        subclasses: [],
        features: [
          buildChoice(BARD_SKILLS, "Skills", 1, "PROFICIENCY", { 1: 3 }, {
            proficiencyCategory: "SKILL",
            classScope: "FIRST_CLASS",
          }),
          buildChoice(BARD_EXPERTISE, "Expertise", 1, "PROFICIENCY", { 1: 2 }, {
            proficiencyCategory: "SKILL",
            proficiencyLevel: "EXPERTISE",
            requiresProficiency: true,
          }),
        ],
      }),
      buildCatalogClass({
        id: CLERIC,
        name: "Cleric",
        subclassChoiceLevel: 1,
        subclasses: [buildCatalogSubclass({
          id: KNOWLEDGE_DOMAIN,
          name: "Knowledge Domain",
          spellcaster: true,
          features: [
            buildChoice(BLESSINGS, "Blessings of Knowledge", 1, "PROFICIENCY", { 1: 2 }, {
              proficiencyCategory: "SKILL",
              proficiencyLevel: "EXPERTISE",
              allowedSkillIds: [SKILLS.arcana, SKILLS.history],
            }),
          ],
        })],
      }),
    );
    const language = (id: number, level: number) =>
      buildChoice(id, "Extra Language", level, "PROFICIENCY", { [level]: 1 }, { proficiencyCategory: "LANGUAGE" });
    result.species[1].features.push(language(DWARF_LANGUAGE, 1), language(DWARF_LATE_CHOICE, 5));
    result.species[2].features.push(language(CHANGELING_LANGUAGE, 1));
    return result;
  }

  const picksCatalog = pickCatalog();

  const entry = (classId: number, level: number, subclassId: number | null = null): ClassEntryDraft =>
    ({ classId, level, subclassId });
  const options = (featureId: number, ...optionIds: number[]) => buildPick(featureId, { optionIds });
  const values = (featureId: number, ...picked: string[]) => buildPick(featureId, { values: picked });
  const skills = (featureId: number, ...skillIds: number[]) => buildPick(featureId, { skillIds });
  // P5: abilities travel as strings, so an unknown one can arrive.
  const abilities = (featureId: number, ...picked: string[]) =>
    buildPick(featureId, { abilities: picked as PickDraft["abilities"] });
  const asiScores = options(FEATURES.abilityScoreImprovement, FEATURES.asiScores);

  // A single class at the given level, plus the Hill Dwarf.
  const single = (classId: number, level: number) => [entry(classId, level)];

  function validatePicked(classes: ClassEntryDraft[], picks: PickDraft[], baseline: number[] = []): DraftFieldError[] {
    return validateDraft(buildValidDraft({ classes, picks }), picksCatalog, null, baseline, labels);
  }

  // A level 1 Fighter of the given species.
  function validateSpecies(speciesId: number, picks: PickDraft[]): DraftFieldError[] {
    return validateDraft(buildValidDraft({ classes: single(FIGHTER, 1), speciesId, picks }), picksCatalog, null, [], labels);
  }

  function expectSinglePick(errors: DraftFieldError[], tab: string, featureId: number, message: string) {
    expect(errors).toEqual([{ tab, field: `picks[${featureId}]`, message }]);
  }

  it("validPicks", () => {
    expect(validatePicked(single(FIGHTER, 1), [
      options(FEATURES.fightingStyle, FEATURES.defense),
      skills(FEATURES.fighterSkills, SKILLS.athletics, SKILLS.history),
      values(FEATURES.toolChoice, "SMITHS_TOOLS"),
      values(DWARF_LANGUAGE, "ELVISH"),
    ])).toEqual([]);
  });

  // B5
  it("tooFewIsFine", () => {
    expect(validatePicked(single(FIGHTER, 1), [])).toEqual([]);
  });

  // P7
  it("emptyEntriesAreIgnored", () => {
    expect(validatePicked(single(FIGHTER, 1), [buildPick(999_999)])).toEqual([]);
  });

  it("unknownFeature", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 1), [options(999_999, FEATURES.defense)]),
      "CLASS", 999_999, "This choice isn't available.");
  });

  it("notReached", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 2), [options(FEATURES.maneuvers, FEATURES.parry)]),
      "CLASS", FEATURES.maneuvers, "This choice isn't available.");
  });

  it("wrongScope", () => {
    expectSinglePick(
      validatePicked([entry(ROGUE, 1), entry(FIGHTER, 1)], [skills(FEATURES.fighterSkills, SKILLS.athletics)]),
      "CLASS", FEATURES.fighterSkills, "This choice isn't available.",
    );
  });

  it("multiclassScopeOnSecondEntry", () => {
    expect(validatePicked([entry(FIGHTER, 1), entry(ROGUE, 1)], [skills(FEATURES.multiclassSkill, SKILLS.stealth)]))
      .toEqual([]);
  });

  it("otherClassChoice", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 1), [skills(FEATURES.rogueSkills, SKILLS.stealth)]),
      "CLASS", FEATURES.rogueSkills, "This choice isn't available.");
  });

  // The tab is SPECIES only for a feature of the draft's own species.
  it("speciesChoiceOfAnotherSpecies", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 1), [values(CHANGELING_LANGUAGE, "ELVISH")]),
      "CLASS", CHANGELING_LANGUAGE, "This choice isn't available.");
  });

  it("closedChoiceOfTheOwnSpecies", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 4), [values(DWARF_LATE_CHOICE, "ELVISH")]),
      "SPECIES", DWARF_LATE_CHOICE, "This choice isn't available.");
  });

  // P4
  it("deferredChoice", () => {
    expectSinglePick(
      validatePicked(single(FIGHTER, 4), [options(FEATURES.laterChoice, FEATURES.laterBard)]),
      "CLASS", FEATURES.laterChoice, "This choice isn't available.",
    );
  });

  it("asiPlusOnePlusOne", () => {
    expect(validatePicked(single(FIGHTER, 4), [asiScores, abilities(FEATURES.asiScoresChoice, "STR", "CON")]))
      .toEqual([]);
  });

  it("asiPlusTwo", () => {
    expect(validatePicked(single(FIGHTER, 4), [asiScores, abilities(FEATURES.asiScoresChoice, "STR", "STR")]))
      .toEqual([]);
  });

  it("asiThreeTimesTheSame", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 4), [abilities(TRIPLE, "STR", "STR", "STR")]),
      "CLASS", TRIPLE, "This is already picked.");
  });

  it("asiTooMany", () => {
    expectSinglePick(
      validatePicked(single(FIGHTER, 4), [asiScores, abilities(FEATURES.asiScoresChoice, "STR", "CON", "DEX")]),
      "CLASS", FEATURES.asiScoresChoice, "Pick at most 2.",
    );
  });

  it("asiWithoutTheOption", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 4), [abilities(FEATURES.asiScoresChoice, "STR", "CON")]),
      "CLASS", FEATURES.asiScoresChoice, "This choice isn't available.");
    expectSinglePick(
      validatePicked(single(FIGHTER, 4), [
        options(FEATURES.abilityScoreImprovement, FEATURES.asiFeat),
        abilities(FEATURES.asiScoresChoice, "STR"),
      ]),
      "CLASS", FEATURES.asiScoresChoice, "This choice isn't available.",
    );
  });

  it("asiBelowLevel", () => {
    const message = "This choice isn't available.";
    expect(validatePicked(single(FIGHTER, 3), [asiScores, abilities(FEATURES.asiScoresChoice, "STR", "CON")]))
      .toEqual([
        { tab: "CLASS", field: `picks[${FEATURES.abilityScoreImprovement}]`, message },
        { tab: "CLASS", field: `picks[${FEATURES.asiScoresChoice}]`, message },
      ]);
  });

  it("unknownAbility", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 4), [asiScores, abilities(FEATURES.asiScoresChoice, "LUCK")]),
      "CLASS", FEATURES.asiScoresChoice, "Unknown ability.");
  });

  it("otherKindOnAbilityChoice", () => {
    expectSinglePick(
      validatePicked(single(FIGHTER, 4), [asiScores, skills(FEATURES.asiScoresChoice, SKILLS.athletics)]),
      "CLASS", FEATURES.asiScoresChoice, "Unknown ability.",
    );
  });

  it("abilityOnOptionsChoice", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 1), [abilities(FEATURES.fightingStyle, "STR")]),
      "CLASS", FEATURES.fightingStyle, "Unknown option.");
  });

  it("abilityOnSkillChoice", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 1), [abilities(FEATURES.fighterSkills, "STR")]),
      "CLASS", FEATURES.fighterSkills, "Unknown proficiency.");
  });

  it("abilityOnValueChoice", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 1), [abilities(FEATURES.toolChoice, "STR")]),
      "SPECIES", FEATURES.toolChoice, "Unknown proficiency.");
  });

  it("notAllowedAbility", () => {
    expectSinglePick(validateSpecies(HALF_ELF, [abilities(FEATURES.halfElfScores, "CHA")]),
      "SPECIES", FEATURES.halfElfScores, "Not an allowed pick.");
  });

  it("repeatWithoutAllowRepeat", () => {
    expectSinglePick(validateSpecies(VARIANT_HUMAN, [abilities(FEATURES.variantScores, "STR", "STR")]),
      "SPECIES", FEATURES.variantScores, "This is already picked.");
  });

  it("speciesAbilityPicks", () => {
    expect(validateSpecies(VARIANT_HUMAN, [abilities(FEATURES.variantScores, "STR", "DEX")])).toEqual([]);
  });

  it("featOptionCanBePicked", () => {
    expect(validatePicked(single(FIGHTER, 4), [options(FEATURES.abilityScoreImprovement, FEATURES.asiFeat)]))
      .toEqual([]);
  });

  // B12
  it("nestedWithoutParent", () => {
    expectSinglePick(
      validatePicked([entry(FIGHTER, 3, CHAMPION)], [
        options(FEATURES.additionalTraining, FEATURES.artisan),
        skills(FEATURES.scholarSkill, SKILLS.arcana),
      ]),
      "CLASS", FEATURES.scholarSkill, "This choice isn't available.",
    );
  });

  it("nestedWithParent", () => {
    expect(validatePicked([entry(FIGHTER, 3, CHAMPION)], [
      options(FEATURES.additionalTraining, FEATURES.scholar),
      skills(FEATURES.scholarSkill, SKILLS.arcana),
    ])).toEqual([]);
  });

  it("tooMany", () => {
    expectSinglePick(
      validatePicked(single(FIGHTER, 1), [options(FEATURES.fightingStyle, FEATURES.archery, FEATURES.defense)]),
      "CLASS", FEATURES.fightingStyle, "Pick at most 1.",
    );
  });

  it("countFollowsLevel", () => {
    const proficient = [SKILLS.athletics, SKILLS.history, SKILLS.insight, SKILLS.stealth];
    expectSinglePick(
      validatePicked(single(ROGUE, 5),
        [skills(FEATURES.expertise, SKILLS.athletics, SKILLS.history, SKILLS.insight)], proficient),
      "CLASS", FEATURES.expertise, "Pick at most 2.",
    );
    expect(validatePicked(single(ROGUE, 6),
      [skills(FEATURES.expertise, SKILLS.athletics, SKILLS.history, SKILLS.insight, SKILLS.stealth)], proficient))
      .toEqual([]);
  });

  it("foreignOption", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 3), [options(FEATURES.fightingStyle, FEATURES.parry)]),
      "CLASS", FEATURES.fightingStyle, "Unknown option.");
  });

  it("valueOnOptionsChoice", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 1), [values(FEATURES.fightingStyle, "LUTE")]),
      "CLASS", FEATURES.fightingStyle, "Unknown option.");
  });

  it("duplicateOption", () => {
    expectSinglePick(
      validatePicked(single(FIGHTER, 3), [options(FEATURES.maneuvers, FEATURES.parry, FEATURES.parry)]),
      "CLASS", FEATURES.maneuvers, "This option is already picked.",
    );
  });

  it("unknownConstant", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 1), [values(FEATURES.toolChoice, "BANJO")]),
      "SPECIES", FEATURES.toolChoice, "Unknown proficiency.");
    expectSinglePick(validatePicked(single(FIGHTER, 1), [values(DWARF_LANGUAGE, "KLINGON")]),
      "SPECIES", DWARF_LANGUAGE, "Unknown proficiency.");
  });

  // Without the label maps the client can't know the constants; the server decides.
  it("unknownConstantIsLeftToTheServerWithoutLabels", () => {
    const draft = buildValidDraft({
      classes: single(FIGHTER, 1),
      picks: [values(DWARF_LANGUAGE, "KLINGON"), values(FEATURES.toolChoice, "BANJO")],
    });
    for (const noLabels of [undefined, null]) {
      expectSinglePick(validateDraft(draft, picksCatalog, null, [], noLabels),
        "SPECIES", FEATURES.toolChoice, "Not an allowed pick.");
    }
  });

  it("unknownSkill", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 1), [skills(FEATURES.fighterSkills, 999_999)]),
      "CLASS", FEATURES.fighterSkills, "Unknown proficiency.");
  });

  // P2: only the catalogue's standard skills can be picked.
  it("customSkillIsUnknown", () => {
    expectSinglePick(validatePicked(single(BARD, 1), [skills(BARD_SKILLS, CUSTOM_SKILL)]),
      "CLASS", BARD_SKILLS, "Unknown proficiency.");
  });

  it("skillOnToolChoice", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 1), [skills(FEATURES.toolChoice, SKILLS.athletics)]),
      "SPECIES", FEATURES.toolChoice, "Unknown proficiency.");
  });

  it("notAllowed", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 1), [skills(FEATURES.fighterSkills, SKILLS.stealth)]),
      "CLASS", FEATURES.fighterSkills, "Not an allowed pick.");
  });

  it("notAllowedValue", () => {
    expectSinglePick(validatePicked(single(FIGHTER, 1), [values(FEATURES.toolChoice, "LUTE")]),
      "SPECIES", FEATURES.toolChoice, "Not an allowed pick.");
  });

  it("duplicateSkill", () => {
    expectSinglePick(
      validatePicked(single(FIGHTER, 1), [skills(FEATURES.fighterSkills, SKILLS.athletics, SKILLS.athletics)]),
      "CLASS", FEATURES.fighterSkills, "This is already picked.",
    );
  });

  it("duplicateValue", () => {
    const twoTools = pickCatalog();
    twoTools.species[1].features[0].pickCounts = [{ level: 1, picks: 2 }];
    const draft = buildValidDraft({
      classes: single(FIGHTER, 1),
      picks: [values(FEATURES.toolChoice, "SMITHS_TOOLS", "SMITHS_TOOLS")],
    });
    expectSinglePick(validateDraft(draft, twoTools, null, [], labels),
      "SPECIES", FEATURES.toolChoice, "This is already picked.");
  });

  // B10
  it("expertiseNeedsProficiency", () => {
    expectSinglePick(validatePicked(single(ROGUE, 1), [skills(FEATURES.expertise, SKILLS.arcana)]),
      "CLASS", FEATURES.expertise, "You need proficiency in this skill first.");
  });

  it("expertiseFromSameDraftPick", () => {
    expect(validatePicked(single(ROGUE, 1), [
      skills(FEATURES.rogueSkills, SKILLS.stealth),
      skills(FEATURES.expertise, SKILLS.stealth),
    ])).toEqual([]);
  });

  // P3
  it("expertiseFromBaseline", () => {
    expect(validatePicked(single(ROGUE, 1), [skills(FEATURES.expertise, SKILLS.arcana)], [SKILLS.arcana])).toEqual([]);
  });

  it("expertiseFromAFeatureGrant", () => {
    expect(validatePicked(single(ROGUE, 1), [skills(FEATURES.expertise, SKILLS.perception)])).toEqual([]);
  });

  it("expertiseWithoutRequirement", () => {
    expect(validatePicked([entry(CLERIC, 1, KNOWLEDGE_DOMAIN)], [skills(BLESSINGS, SKILLS.arcana)])).toEqual([]);
  });

  // B10: a requiring Expertise pick is no proficiency for another one.
  it("expertiseChoicesDoNotJustifyEachOther", () => {
    const message = "You need proficiency in this skill first.";
    expect(validatePicked([entry(ROGUE, 1), entry(BARD, 1)], [
      skills(FEATURES.expertise, SKILLS.arcana),
      skills(BARD_EXPERTISE, SKILLS.arcana),
    ])).toEqual([
      { tab: "CLASS", field: `picks[${FEATURES.expertise}]`, message },
      { tab: "CLASS", field: `picks[${BARD_EXPERTISE}]`, message },
    ]);
  });

  // An Expertise choice without the requirement grants the proficiency itself.
  it("expertiseFromANonRequiringExpertisePick", () => {
    expect(validatePicked([entry(ROGUE, 1), entry(CLERIC, 1, KNOWLEDGE_DOMAIN)], [
      skills(BLESSINGS, SKILLS.arcana),
      skills(FEATURES.expertise, SKILLS.arcana),
    ])).toEqual([]);
  });

  // P8: the count rule comes before the foreign option.
  it("oneErrorPerChoice", () => {
    expectSinglePick(
      validatePicked(single(FIGHTER, 3), [options(FEATURES.fightingStyle, FEATURES.archery, FEATURES.parry)]),
      "CLASS", FEATURES.fightingStyle, "Pick at most 1.",
    );
  });

  it("errorsFollowTheOrderOfThePicks", () => {
    expect(validatePicked(single(FIGHTER, 1), [
      values(FEATURES.toolChoice, "BANJO"),
      skills(FEATURES.fighterSkills, SKILLS.stealth),
    ]).map((e) => e.field)).toEqual([`picks[${FEATURES.toolChoice}]`, `picks[${FEATURES.fighterSkills}]`]);
  });

  it("entriesOfOneChoiceAreMerged", () => {
    expectSinglePick(
      validatePicked(single(FIGHTER, 1), [
        options(FEATURES.fightingStyle, FEATURES.archery),
        options(FEATURES.fightingStyle, FEATURES.defense),
      ]),
      "CLASS", FEATURES.fightingStyle, "Pick at most 1.",
    );
  });

  it("pickErrorsComeLast", () => {
    const valid = buildValidDraft();
    const draft = buildValidDraft({
      name: " ",
      abilities: { ...valid.abilities, CHA: null },
      picks: [options(FEATURES.fightingStyle, FEATURES.parry)],
    });
    expect(validateDraft(draft, picksCatalog)).toEqual([
      { tab: "GENERAL", field: "name", message: "Name is required." },
      { tab: "ABILITIES", field: "abilities.CHA", message: "Enter a score from 1 to 20." },
      { tab: "CLASS", field: `picks[${FEATURES.fightingStyle}]`, message: "Unknown option." },
    ]);
  });

  // P7
  it("picksAreSkippedWhileClassesAreInvalid", () => {
    const bad = [options(FEATURES.fightingStyle, FEATURES.parry)];
    expect(validateDraft(
      buildValidDraft({ classes: [entry(FIGHTER, 3), entry(99, 1)], picks: bad }), picksCatalog,
    )).toEqual([{ tab: "CLASS", field: "classes[1].classId", message: "Unknown class." }]);
    expect(validateDraft(buildValidDraft({ speciesId: null, picks: bad }), picksCatalog))
      .toEqual([{ tab: "SPECIES", field: "speciesId", message: "Choose a species." }]);
  });

  // P6: the client always sends an array; a draft without one is not checked.
  it("nullPicksAreNotValidated", () => {
    const draft = buildValidDraft({ picks: null as unknown as PickDraft[] });
    expect(validateDraft(draft, picksCatalog)).toEqual([]);
  });
});

// Character creation B3b: the rules themselves are covered in classSpells.test.ts.
describe("validateDraft class spells (B3b)", () => {
  const casting = buildCastingCatalog();
  const wizard = (spellIds: number[], level = 1): CharacterDraft =>
    buildValidDraft({ classes: [{ classId: SPELL_CLASSES.wizard, level, subclassId: null, spellIds }] });
  const spellErrors = (draft: CharacterDraft, context?: SpellContext) =>
    validateDraft(draft, casting, null, [], null, undefined, buildSpells(), context).filter((e) => e.tab === "SPELLS");

  it("spellErrorsAreIncluded", () => {
    // Checks 1 to 5 per spell, then the count.
    const draft = wizard([SPELLS.guidance, SPELLS.fireBolt, SPELLS.eyebite]);
    expect(spellErrors(draft)).toEqual([
      { tab: "SPELLS", field: `classes[0].spells[${SPELLS.guidance}]`, message: "Not on the Wizard spell list." },
      { tab: "SPELLS", field: `classes[0].spells[${SPELLS.eyebite}]`, message: "Not on the Wizard spell list." },
    ]);
    // The count reads the previewed score: Int 8 at level 1 prepares 1 spell.
    expect(spellErrors(wizard([SPELLS.detectMagic, SPELLS.magicMissile]))).toEqual([
      { tab: "SPELLS", field: "classes[0].spells", message: "Too many spells: 2 of 1." },
    ]);
    expect(validateDraft(wizard([SPELLS.fireBolt, SPELLS.magicMissile]), casting, null, [], null, undefined,
      buildSpells())).toEqual([]);
  });

  it("stored spells and the spells chosen elsewhere come from the spell context", () => {
    const draft = wizard([SPELLS.guidance, SPELLS.fireBolt]);
    const context: SpellContext = {
      ...NO_SPELL_CONTEXT,
      baseline: { [SPELL_CLASSES.wizard]: [SPELLS.guidance] },
      chosenElsewhere: { [SPELLS.fireBolt]: "" },
    };
    expect(spellErrors(draft, context)).toEqual([
      { tab: "SPELLS", field: `classes[0].spells[${SPELLS.fireBolt}]`, message: "Already chosen without a class." },
    ]);
  });

  // The server decides "the classes are valid" before the pick errors, which
  // carry the tab of their source.
  it("a pick error of a class choice does not hide the spell errors", () => {
    const draft = buildValidDraft({
      classes: [
        { classId: 1, level: 3, subclassId: 11 },
        { classId: SPELL_CLASSES.wizard, level: 1, subclassId: null, spellIds: [SPELLS.guidance] },
      ],
      picks: [buildPick(FEATURES.fightingStyle, { optionIds: [999] })],
    });
    const errors = validateDraft(draft, casting, null, [], null, undefined, buildSpells());
    expect(errors.map((e) => [e.tab, e.field])).toEqual([
      ["CLASS", `picks[${FEATURES.fightingStyle}]`],
      ["SPELLS", `classes[1].spells[${SPELLS.guidance}]`],
    ]);
  });

  it("the prepared number counts the player's own score bonuses", () => {
    // Int 8 at level 1 prepares 1 spell; a manual +4 makes it 2.
    const draft = wizard([SPELLS.detectMagic, SPELLS.magicMissile]);
    const stored = buildFeatContext({ manualScoreBonuses: { INT: 4 } });
    expect(validateDraft(draft, casting, null, [], null, stored, buildSpells())).toEqual([]);
  });

  it("spells are checked only once the classes are valid, and not without the spell list", () => {
    expect(spellErrors(wizard([SPELLS.guidance], 0))).toEqual([]);
    expect(validateDraft(wizard([SPELLS.guidance]), casting)).toEqual([]);
  });
});

describe("firstErrorTab / errorFor", () => {
  const errors: DraftFieldError[] = [
    { tab: "ABILITIES", field: "abilities.STR", message: "Enter a score from 1 to 20." },
    { tab: "CLASS", field: "classes", message: "Add at least one class." },
  ];

  it("follows TAB_ORDER, not the list order", () => {
    expect(firstErrorTab(errors)).toBe("CLASS");
    expect(firstErrorTab([])).toBeNull();
  });

  it("spellsTabIsInTheTabOrder", () => {
    expect(TAB_ORDER).toEqual(["GENERAL", "CLASS", "SPECIES", "ABILITIES", "FEATS", "SPELLS", "BACKGROUND"]);
    const spellError: DraftFieldError = { tab: "SPELLS", field: "classes[0].spells[1]", message: "Unknown spell." };
    expect(firstErrorTab([spellError])).toBe("SPELLS");
    expect(firstErrorTab([spellError, { tab: "FEATS", field: "feats[0]", message: "Unknown feat." }])).toBe("FEATS");
    const background: DraftFieldError = {
      tab: "BACKGROUND", field: "background.backgroundId", message: "Unknown background.",
    };
    expect(firstErrorTab([background])).toBe("BACKGROUND");
    expect(firstErrorTab([background, spellError])).toBe("SPELLS");
  });

  // C2: the background's rules in the draft's order (after the abilities,
  // before the picks and feats).
  describe("background", () => {
    const backgroundCatalog = buildBackgroundCatalog();
    const validateWith = (draft: CharacterDraft, original: number | null = null, imported = false) =>
      validateDraft(draft, backgroundCatalog, null, [], null, buildFeatContext({ imported }), null, undefined, original);
    const guide = (overrides: Partial<NonNullable<CharacterDraft["background"]>> = {}) => ({
      backgroundId: BACKGROUNDS.guide, replacements: [], equipmentItemIds: [ITEMS.pouch, null], ...overrides,
    });

    it("aDraftWithoutABackgroundIsValid", () => {
      expect(validateWith(buildValidDraft())).toEqual([]);
    });

    it("aKnownBackgroundIsValid", () => {
      expect(validateWith(buildValidDraft({ background: guide() }))).toEqual([]);
    });

    it("anUnknownBackgroundHoldsBackThePickChecks", () => {
      const draft = buildValidDraft({
        background: guide({ backgroundId: 999 }),
        picks: [buildPick(FEATURES.fightingStyle, { optionIds: [999] })],
      });
      expect(validateWith(draft)).toEqual([
        { tab: "BACKGROUND", field: "background.backgroundId", message: "Unknown background." },
      ]);
    });

    it("equipmentIsCheckedOnACreateAndOnAChange", () => {
      const draft = buildValidDraft({ background: guide({ equipmentItemIds: [] }) });
      const expected = [{ tab: "BACKGROUND", field: "background.equipment", message: "Not an allowed item." }];
      expect(validateWith(draft, null)).toEqual(expected);
      expect(validateWith(draft, BACKGROUNDS.wanderer)).toEqual(expected);
      expect(validateWith(draft, BACKGROUNDS.guide)).toEqual([]);
      expect(validateWith(draft, null, true)).toEqual([]);
    });

    it("aBadReplacementIsReportedAfterTheAbilitiesAndBeforeThePicks", () => {
      const draft = buildValidDraft({
        abilities: { STR: null, DEX: 12, CON: 14, INT: 8, WIS: 13, CHA: 15 },
        background: guide({
          replacements: [{
            replacedSkillId: SKILLS.stealth, replacedTool: null, replacementSkillId: SKILLS.arcana, replacementTool: null,
          }],
        }),
        picks: [buildPick(FEATURES.fightingStyle, { optionIds: [999] })],
      });
      expect(validateWith(draft).map((e) => e.field)).toEqual([
        "abilities.STR", "background.replacements[0]", `picks[${FEATURES.fightingStyle}]`,
      ]);
    });

    it("replacementsWaitForAValidClassAndSpecies", () => {
      const draft = buildValidDraft({
        speciesId: null,
        background: guide({
          replacements: [{
            replacedSkillId: SKILLS.stealth, replacedTool: null, replacementSkillId: SKILLS.arcana, replacementTool: null,
          }],
        }),
      });
      expect(validateWith(draft).map((e) => e.field)).toEqual(["speciesId"]);
    });

    it("aPickOfTheBackgroundsChoiceIsCheckedWithTheBackgroundTab", () => {
      const draft = buildValidDraft({
        background: guide(),
        picks: [buildPick(BACKGROUND_PARTS.skillChoice, { skillIds: [999] })],
      });
      expect(validateWith(draft)).toEqual([
        { tab: "BACKGROUND", field: `picks[${BACKGROUND_PARTS.skillChoice}]`, message: "Unknown proficiency." },
      ]);
    });
  });

  it("finds a field's message", () => {
    expect(errorFor(errors, "classes")).toBe("Add at least one class.");
    expect(errorFor(errors, "name")).toBeUndefined();
  });
});
