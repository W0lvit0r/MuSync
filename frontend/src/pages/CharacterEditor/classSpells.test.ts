import { describe, it, expect } from "vitest";
import {
  abilityLabel,
  addProblem,
  availableSpells,
  classSpellErrors,
  draftSpellBlocks,
  NO_SPELL_CONTEXT,
  spellBlocks,
  spellCounts,
  storedWarning,
  trimClassSpells,
  unfinishedSpellItems,
  type SpellBlock,
  type SpellContext,
} from "./classSpells";
import {
  buildCatalogClass, buildCatalogSpell, buildCatalogSubclass, buildSpellLimits, buildValidDraft,
} from "@/test/characterEditorFixtures";
import type { CatalogSpell, CharacterCatalog, CharacterDraft, ClassEntryDraft } from "@/types/CharacterEditorTypes";
import type { Ability } from "@/types/CharacterSheetTypes";

const FIGHTER = 1;
const WIZARD = 2;
const COMMONER = 3;
const CLERIC = 7;
const SORCERER = 8;
const PALADIN = 30;
const ARTIFICER = 31;
const HEXER = 40;
const CHAMPION = 11;
const EVOKER = 12;
const ELDRITCH_KNIGHT = 13;

const fullCaster = (level: number) => Math.min(9, Math.ceil(level / 2));

// Wizard, Cleric (ability modifier + level), Paladin (half level down, no
// cantrips, casts from level 2), Artificer (half level up), Sorcerer (a
// table), Hexer (a custom class without table rows: every number unknown),
// Fighter (casts only as an Eldritch Knight, from level 3, off the Wizard
// list) and the Commoner, who never casts.
function catalog(): CharacterCatalog {
  return {
    classes: [
      buildCatalogClass({
        id: FIGHTER,
        subclasses: [
          buildCatalogSubclass({ id: CHAMPION, name: "Champion" }),
          buildCatalogSubclass({
            id: ELDRITCH_KNIGHT, name: "Eldritch Knight", spellcaster: true, spellcastingAbility: "INT",
            spellListClassId: WIZARD,
            // No table row below level 3: the numbers are unknown there.
            spellLimits: buildSpellLimits((level) => level < 3
              ? { cantrips: null, spells: null, maxSpellLevel: 0 }
              : { cantrips: 2, spells: 3, maxSpellLevel: 1 }),
          }),
        ],
      }),
      buildCatalogClass({
        id: WIZARD, name: "Wizard", subclassChoiceLevel: 2, spellcaster: true, preparedFormula: "LEVEL",
        spellcastingAbility: "INT",
        spellLimits: buildSpellLimits((level) => ({ cantrips: 3, spells: null, maxSpellLevel: fullCaster(level) })),
        subclasses: [buildCatalogSubclass({ id: EVOKER, name: "Evoker", preparedFormula: "LEVEL" })],
      }),
      buildCatalogClass({ id: COMMONER, name: "Commoner", subclassChoiceLevel: null, subclasses: [] }),
      buildCatalogClass({
        id: CLERIC, name: "Cleric", spellcaster: true, preparedFormula: "LEVEL", spellcastingAbility: "WIS",
        spellLimits: buildSpellLimits((level) => ({ cantrips: 3, spells: null, maxSpellLevel: fullCaster(level) })),
        subclasses: [],
      }),
      buildCatalogClass({
        id: SORCERER, name: "Sorcerer", spellcaster: true, spellcastingAbility: "CHA",
        spellLimits: buildSpellLimits((level) => ({ cantrips: 4, spells: level + 1, maxSpellLevel: fullCaster(level) })),
        subclasses: [],
      }),
      buildCatalogClass({
        id: PALADIN, name: "Paladin", spellcaster: true, preparedFormula: "HALF_DOWN", spellcastingAbility: "CHA",
        spellLimits: buildSpellLimits((level) => ({ cantrips: 0, spells: null, maxSpellLevel: level < 2 ? 0 : 1 })),
        subclasses: [],
      }),
      buildCatalogClass({
        id: ARTIFICER, name: "Artificer", spellcaster: true, preparedFormula: "HALF_UP", spellcastingAbility: "INT",
        spellLimits: buildSpellLimits(() => ({ cantrips: 2, spells: null, maxSpellLevel: 1 })),
        subclasses: [],
      }),
      buildCatalogClass({
        id: HEXER, name: "Hexer", homebrew: true, spellcaster: true, spellcastingAbility: "CHA",
        spellLimits: buildSpellLimits((level) => ({ cantrips: null, spells: null, maxSpellLevel: fullCaster(level) })),
        subclasses: [],
      }),
    ],
    species: [],
    skills: [],
    feats: [],
    backgrounds: [],
  };
}

const S = {
  fireBolt: 501, light: 502, mageHand: 503, prestidigitation: 504, rayOfFrost: 505, guidance: 506, spark: 507,
  magicMissile: 511, shield: 512, detectMagic: 513, bless: 514, sleep: 515,
  fireball: 531, counterspell: 532,
  unknown: 999,
} as const;

const SPELL_LIST: CatalogSpell[] = [
  buildCatalogSpell({ id: S.fireBolt, name: "Fire Bolt", classIds: [WIZARD, SORCERER, HEXER] }),
  buildCatalogSpell({ id: S.light, name: "Light", classIds: [WIZARD, CLERIC, SORCERER] }),
  buildCatalogSpell({ id: S.mageHand, name: "Mage Hand", classIds: [WIZARD] }),
  buildCatalogSpell({ id: S.prestidigitation, name: "Prestidigitation", classIds: [WIZARD] }),
  buildCatalogSpell({ id: S.rayOfFrost, name: "Ray of Frost", classIds: [WIZARD] }),
  buildCatalogSpell({ id: S.guidance, name: "Guidance", classIds: [CLERIC] }),
  // A homebrew cantrip a DM put on the Paladin's list.
  buildCatalogSpell({ id: S.spark, name: "Spark", homebrew: true, classIds: [PALADIN] }),
  buildCatalogSpell({ id: S.magicMissile, name: "Magic Missile", level: 1, classIds: [WIZARD, SORCERER] }),
  buildCatalogSpell({ id: S.shield, name: "Shield", level: 1, classIds: [WIZARD, SORCERER] }),
  buildCatalogSpell({ id: S.detectMagic, name: "Detect Magic", level: 1, classIds: [WIZARD, CLERIC, SORCERER] }),
  buildCatalogSpell({ id: S.bless, name: "Bless", level: 1, classIds: [CLERIC, PALADIN] }),
  buildCatalogSpell({ id: S.sleep, name: "Sleep", level: 1, classIds: [WIZARD, SORCERER] }),
  buildCatalogSpell({ id: S.fireball, name: "Fireball", level: 3, classIds: [WIZARD, SORCERER] }),
  buildCatalogSpell({ id: S.counterspell, name: "Counterspell", level: 3, classIds: [WIZARD, SORCERER] }),
];
const SPELLS = new Map(SPELL_LIST.map((spell) => [spell.id, spell]));
const spell = (id: number) => SPELLS.get(id)!;

const SCORES: Record<Ability, number | null> = { STR: 16, DEX: 16, CON: 16, INT: 16, WIS: 16, CHA: 16 };

function entry(classId: number, level: number, spellIds?: (number | null)[], subclassId: number | null = null): ClassEntryDraft {
  return { classId, level, subclassId, ...(spellIds ? { spellIds: spellIds as number[] } : {}) };
}

function context(overrides: Partial<SpellContext> = {}): SpellContext {
  return { ...NO_SPELL_CONTEXT, ...overrides };
}

function blocksOf(classes: ClassEntryDraft[], ctx: SpellContext = NO_SPELL_CONTEXT, scores = SCORES): SpellBlock[] {
  return spellBlocks(buildValidDraft({ classes }), catalog(), ctx, scores);
}

// The errors of a draft's entries, as validateDraft asks for them.
function errorsOf(classes: ClassEntryDraft[], ctx: SpellContext = NO_SPELL_CONTEXT) {
  return classSpellErrors(blocksOf(classes, ctx), SPELLS, ctx.chosenElsewhere);
}

describe("spellBlocks", () => {
  it("blocksFollowP3", () => {
    // A Paladin 1 has neither cantrips nor a spell level.
    expect(blocksOf([entry(PALADIN, 1)])).toEqual([]);
    expect(blocksOf([entry(PALADIN, 2)]).map((b) => [b.index, b.className])).toEqual([[0, "Paladin"]]);
    // A non-caster with stored chosen spells keeps a block for them.
    const kept = blocksOf([entry(COMMONER, 1, [S.fireBolt])], context({ baseline: { [COMMONER]: [S.fireBolt] } }));
    expect(kept).toHaveLength(1);
    expect(kept[0]).toMatchObject({
      index: 0, classId: COMMONER, stored: [S.fireBolt], chosen: [S.fireBolt], maxCantrips: null, maxSpells: null,
      maxSpellLevel: 0,
    });
    // No casting entry: no block, so no tab.
    expect(blocksOf([entry(FIGHTER, 3, undefined, CHAMPION), entry(COMMONER, 2)])).toEqual([]);
    // An entry the catalogue does not know is not linked.
    expect(blocksOf([entry(77, 5)])).toEqual([]);
    // The index is the entry's position in the draft.
    expect(blocksOf([entry(COMMONER, 1), entry(WIZARD, 1)]).map((b) => b.index)).toEqual([1]);
  });

  it("subclassCasterUsesItsRowsAndListClass", () => {
    const [block] = blocksOf([entry(FIGHTER, 3, undefined, ELDRITCH_KNIGHT)]);
    expect(block).toMatchObject({
      classId: FIGHTER, className: "Fighter", listClassId: WIZARD, listClassName: "Wizard", ability: "INT",
      maxCantrips: 2, maxSpells: 3, maxSpellLevel: 1, prepared: false, formulaText: null,
    });
    // A level without a table row of the subclass: nothing to choose.
    expect(blocksOf([entry(FIGHTER, 2, undefined, ELDRITCH_KNIGHT)])).toEqual([]);
    // A subclass that does not cast leaves the class's rows and list.
    const [wizard] = blocksOf([entry(WIZARD, 3, undefined, EVOKER)]);
    expect(wizard).toMatchObject({ listClassId: WIZARD, listClassName: "Wizard", maxCantrips: 3, maxSpellLevel: 2 });
  });

  it("aSubclassWithRowsThatDoesNotCastKeepsTheClassList", () => {
    // The catalogue gives a subclass rows whenever the server's numbers for
    // it differ from the class's (an explicit "no casting", a number row of
    // its own); the list is the subclass's only when it CASTS
    // (ClassSpellLists.listClass).
    const withRows = catalog();
    const sorcerer = withRows.classes.find((c) => c.id === SORCERER)!;
    sorcerer.subclasses = [buildCatalogSubclass({
      id: 81, name: "Wild Magic", spellcaster: false, spellListClassId: WIZARD,
      spellLimits: buildSpellLimits(() => ({ cantrips: 5, spells: 9, maxSpellLevel: 1 })),
    })];
    const [block] = spellBlocks(buildValidDraft({ classes: [entry(SORCERER, 1, undefined, 81)] }), withRows,
      NO_SPELL_CONTEXT, SCORES);
    expect(block).toMatchObject({
      listClassId: SORCERER, listClassName: "Sorcerer", maxCantrips: 5, maxSpells: 9, maxSpellLevel: 1,
    });
  });

  it("formulaBudget", () => {
    // LEVEL: modifier + level.
    expect(blocksOf([entry(CLERIC, 3)])[0]).toMatchObject({
      prepared: true, maxSpells: 6, formulaText: "Wis +3 + level 3", ability: "WIS",
    });
    // HALF_DOWN: half the level rounded down, and never below 1.
    expect(blocksOf([entry(PALADIN, 5)])[0]).toMatchObject({ maxSpells: 5, formulaText: "Cha +3 + half level 2" });
    expect(blocksOf([entry(PALADIN, 2)], NO_SPELL_CONTEXT, { ...SCORES, CHA: 6 })[0]).toMatchObject({
      maxSpells: 1, formulaText: "Cha -2 + half level 1",
    });
    // HALF_UP.
    expect(blocksOf([entry(ARTIFICER, 3)], NO_SPELL_CONTEXT, { ...SCORES, INT: 15 })[0]).toMatchObject({
      maxSpells: 4, formulaText: "Int +2 + half level 2",
    });
    // An unknown score: no number, no text.
    expect(blocksOf([entry(CLERIC, 3)], NO_SPELL_CONTEXT, { ...SCORES, WIS: null })[0]).toMatchObject({
      prepared: true, maxSpells: null, formulaText: null,
    });
    // A table class reads its row.
    expect(blocksOf([entry(SORCERER, 3)])[0]).toMatchObject({
      prepared: false, maxCantrips: 4, maxSpells: 4, formulaText: null,
    });
  });

  it("abilityFromTheEditorDataWhileTheSubclassIsUnchanged", () => {
    // P5: the imported sheet casts Wizard spells with Charisma.
    const ctx = context({ abilities: { [WIZARD]: "CHA" }, subclassIds: { [WIZARD]: null } });
    const scores = { ...SCORES, INT: 10, CHA: 18 };
    expect(blocksOf([entry(WIZARD, 3)], ctx, scores)[0]).toMatchObject({
      ability: "CHA", maxSpells: 7, formulaText: "Cha +4 + level 3",
    });
    // A changed subclass: the catalogue answers, subclass first, then class.
    expect(blocksOf([entry(WIZARD, 3, undefined, EVOKER)], ctx, scores)[0]).toMatchObject({
      ability: "INT", maxSpells: 3,
    });
    // A class that was not loaded has nothing to keep.
    expect(blocksOf([entry(CLERIC, 1)], ctx, scores)[0].ability).toBe("WIS");
    expect(blocksOf([entry(FIGHTER, 3, undefined, ELDRITCH_KNIGHT)], ctx, scores)[0].ability).toBe("INT");
  });

  it("chosenIsTheDraftListElseTheStoredOne", () => {
    const ctx = context({ baseline: { [WIZARD]: [S.fireBolt, S.shield] } });
    expect(blocksOf([entry(WIZARD, 3, [S.shield])], ctx)[0]).toMatchObject({
      stored: [S.fireBolt, S.shield], chosen: [S.shield],
    });
    expect(blocksOf([entry(WIZARD, 3, [])], ctx)[0].chosen).toEqual([]);
    // An entry without a list was not touched: its stored spells stay.
    expect(blocksOf([entry(WIZARD, 3)], ctx)[0].chosen).toEqual([S.fireBolt, S.shield]);
  });

  it("draftSpellBlocksReadsTheScorePreview", () => {
    const draft = buildValidDraft({
      classes: [entry(CLERIC, 3)],
      abilities: { STR: 10, DEX: 10, CON: 10, INT: 10, WIS: 14, CHA: 10 },
    });
    // The import adjustment counts inside the previewed score: 14 + 2.
    const adjustments = [{ kind: "VALUE" as const, id: 1, target: "WISDOM", value: 2 }];
    const none = { adjustments: [], manualScoreBonuses: {} };
    expect(draftSpellBlocks(draft, catalog(), NO_SPELL_CONTEXT, none)[0].maxSpells).toBe(5);
    expect(draftSpellBlocks(draft, catalog(), NO_SPELL_CONTEXT, { ...none, adjustments })[0].maxSpells).toBe(6);
  });

  it("draftSpellBlocksCountsThePlayersOwnScoreBonuses", () => {
    // Cleric 1 with Wis 8 prepares 1 spell; the player's own +4 on Wisdom
    // makes it 2, as on the sheet.
    const draft = buildValidDraft({
      classes: [entry(CLERIC, 1, [S.bless, S.detectMagic])],
      abilities: { STR: 10, DEX: 10, CON: 10, INT: 10, WIS: 8, CHA: 10 },
    });
    const without = draftSpellBlocks(draft, catalog(), NO_SPELL_CONTEXT, { adjustments: [], manualScoreBonuses: {} });
    expect(without[0]).toMatchObject({ maxSpells: 1, formulaText: "Wis -1 + level 1" });
    expect(classSpellErrors(without, SPELLS, {}).map((e) => e.message)).toEqual(["Too many spells: 2 of 1."]);

    const bonus = draftSpellBlocks(draft, catalog(), NO_SPELL_CONTEXT, {
      adjustments: [], manualScoreBonuses: { WIS: 4 },
    });
    expect(bonus[0]).toMatchObject({ maxSpells: 2, formulaText: "Wis +1 + level 1" });
    expect(classSpellErrors(bonus, SPELLS, {})).toEqual([]);
  });
});

describe("availableSpells", () => {
  const ids = (block: SpellBlock) => availableSpells(block, SPELL_LIST).map((s) => s.id);

  it("listsTheListClassUpToTheCastableLevelByLevelThenName", () => {
    // Wizard 1: its cantrips and 1st-level spells; chosen ones stay listed.
    const [wizard] = blocksOf([entry(WIZARD, 1, [S.shield, S.fireBolt])]);
    expect(ids(wizard)).toEqual([
      S.fireBolt, S.light, S.mageHand, S.prestidigitation, S.rayOfFrost,
      S.detectMagic, S.magicMissile, S.shield, S.sleep,
    ]);
    // Level 5 reaches the 3rd-level spells.
    expect(ids(blocksOf([entry(WIZARD, 5)])[0]).slice(-2)).toEqual([S.counterspell, S.fireball]);
    // Neither the count nor a spell chosen through another class hides one.
    const [full] = blocksOf([entry(CLERIC, 1, [S.guidance, S.light, S.bless]), entry(WIZARD, 1, [S.detectMagic])]);
    expect(ids(full)).toEqual([S.guidance, S.light, S.bless, S.detectMagic]);
    // The input is not reordered.
    expect(SPELL_LIST[0].id).toBe(S.fireBolt);
  });

  it("cantripsNeedANumberThatIsNotAKnownZero", () => {
    // The Paladin has no cantrips: Spark is on its list but not offered.
    expect(ids(blocksOf([entry(PALADIN, 2)])[0])).toEqual([S.bless]);
    // An unknown cantrip number offers them.
    expect(ids(blocksOf([entry(HEXER, 1)])[0])).toEqual([S.fireBolt]);
  });

  it("aSubclassCasterIsOfferedItsListClass", () => {
    const [knight] = blocksOf([entry(FIGHTER, 3, undefined, ELDRITCH_KNIGHT)]);
    expect(ids(knight)).toEqual([
      S.fireBolt, S.light, S.mageHand, S.prestidigitation, S.rayOfFrost,
      S.detectMagic, S.magicMissile, S.shield, S.sleep,
    ]);
  });

  it("aStoredSpellIsOfferedWhateverRuleItBreaks", () => {
    // Stored for the Cleric 1: Guidance fits, Shield is off its list, Fireball
    // off its list and too high. All were removed in this session; addProblem
    // lets them be put back, so they are offered. Counterspell is not stored.
    const ctx = context({ baseline: { [CLERIC]: [S.fireball, S.shield, S.guidance] } });
    const [cleric] = blocksOf([entry(CLERIC, 1, [])], ctx);
    expect(ids(cleric)).toEqual([S.guidance, S.light, S.bless, S.detectMagic, S.shield, S.fireball]);
    expect(ids(cleric)).not.toContain(S.counterspell);
    for (const id of [S.shield, S.fireball]) expect(addProblem(cleric, spell(id), [cleric], SPELLS, {})).toBeNull();
    // A stored cantrip of a class without cantrips.
    const [paladin] = blocksOf([entry(PALADIN, 2, [])], context({ baseline: { [PALADIN]: [S.spark] } }));
    expect(ids(paladin)).toEqual([S.spark, S.bless]);
    // A block kept only for stored spells offers exactly those.
    const [commoner] = blocksOf([entry(COMMONER, 1)], context({ baseline: { [COMMONER]: [S.fireBolt] } }));
    expect(ids(commoner)).toEqual([S.fireBolt]);
  });
});

describe("spellCounts / abilityLabel", () => {
  it("countsTheChosenSpellsAsTheChecksDo", () => {
    // Each id once; an id the spell list does not know is not counted.
    const [wizard] = blocksOf([entry(WIZARD, 3, [S.fireBolt, S.light, S.shield, S.shield, S.unknown, S.fireball])]);
    expect(spellCounts(wizard, SPELLS)).toEqual({ cantrips: 2, spells: 2 });
    expect(spellCounts(blocksOf([entry(WIZARD, 3, [])])[0], SPELLS)).toEqual({ cantrips: 0, spells: 0 });
  });

  it("labelsAnAbilityAsTheFormulaTextDoes", () => {
    expect(abilityLabel("INT")).toBe("Int");
    expect(abilityLabel("WIS")).toBe("Wis");
    expect(blocksOf([entry(CLERIC, 3)])[0].formulaText).toContain(abilityLabel("WIS"));
  });
});

// Built from the cases of the server's ClassSpellDraftRulesTest.
describe("classSpellErrors", () => {
  const error = (index: number, spellId: number | null, message: string) => ({
    tab: "SPELLS", field: `classes[${index}].spells[${spellId}]`, message,
  });

  it("unknownSpell", () => {
    expect(errorsOf([entry(WIZARD, 3, [S.unknown])])).toEqual([error(0, S.unknown, "Unknown spell.")]);
    // Malformed data is reported, not thrown on.
    expect(errorsOf([entry(WIZARD, 3, [null])])).toEqual([error(0, null, "Unknown spell.")]);
  });

  it("listedTwice", () => {
    expect(errorsOf([entry(WIZARD, 3, [S.shield, S.shield])])).toEqual([
      error(0, S.shield, "This is already chosen."),
    ]);
  });

  it("alreadyChosenThroughAnotherEntry", () => {
    // Two entries adding the same spell both get the error, naming each other.
    expect(errorsOf([entry(CLERIC, 3, [S.light]), entry(WIZARD, 3, [S.light])])).toEqual([
      error(0, S.light, "Already chosen through Wizard."),
      error(1, S.light, "Already chosen through Cleric."),
    ]);
    // Stored for the Cleric, new to the Wizard: only the Wizard's is an error.
    const stored = context({ baseline: { [CLERIC]: [S.light] } });
    expect(errorsOf([entry(CLERIC, 3, [S.light]), entry(WIZARD, 3, [S.light])], stored)).toEqual([
      error(1, S.light, "Already chosen through Cleric."),
    ]);
    // ... also while the Cleric's entry carries no list of its own.
    expect(errorsOf([entry(CLERIC, 3), entry(WIZARD, 3, [S.light])], stored)).toEqual([
      error(1, S.light, "Already chosen through Cleric."),
    ]);
    // Moved: the Cleric's list no longer holds it.
    expect(errorsOf([entry(CLERIC, 3, []), entry(WIZARD, 3, [S.light])], stored)).toEqual([]);
    // Three entries: the first other entry in draft order is named.
    expect(errorsOf([
      entry(SORCERER, 3, [S.light]), entry(CLERIC, 3, [S.light]), entry(WIZARD, 3, [S.light]),
    ]).map((e) => e.message)).toEqual([
      "Already chosen through Cleric.", "Already chosen through Sorcerer.", "Already chosen through Sorcerer.",
    ]);
  });

  it("alreadyChosenOutsideTheDraft", () => {
    // A chosen spell on a class entry the import could not link.
    const unlinked = context({ chosenElsewhere: { [S.shield]: "Artificer (PDF)" } });
    expect(errorsOf([entry(WIZARD, 3, [S.shield])], unlinked)).toEqual([
      error(0, S.shield, "Already chosen through Artificer (PDF)."),
    ]);
    const classless = context({ chosenElsewhere: { [S.shield]: "" } });
    expect(errorsOf([entry(WIZARD, 3, [S.shield])], classless)).toEqual([
      error(0, S.shield, "Already chosen without a class."),
    ]);
  });

  it("notOnTheClassList", () => {
    expect(errorsOf([entry(WIZARD, 3, [S.bless])])).toEqual([error(0, S.bless, "Not on the Wizard spell list.")]);
    // An Eldritch Knight chooses from the Wizard's list, and the message says so.
    const knight = [entry(FIGHTER, 3, [S.bless, S.shield], ELDRITCH_KNIGHT)];
    expect(errorsOf(knight)).toEqual([error(0, S.bless, "Not on the Wizard spell list.")]);
  });

  it("spellLevelTooHigh", () => {
    expect(errorsOf([entry(WIZARD, 3, [S.fireball])])).toEqual([
      error(0, S.fireball, "Wizard can't cast level 3 spells yet."),
    ]);
    expect(errorsOf([entry(WIZARD, 5, [S.fireball])])).toEqual([]);
    // The entry's own class is named, not the list's.
    expect(errorsOf([entry(FIGHTER, 3, [S.fireball], ELDRITCH_KNIGHT)])).toEqual([
      error(0, S.fireball, "Fighter can't cast level 3 spells yet."),
    ]);
  });

  it("cantripNeedsACantripNumber", () => {
    expect(errorsOf([entry(PALADIN, 2, [S.spark])])).toEqual([error(0, S.spark, "Paladin has no cantrips.")]);
    // An unknown cantrip number does not block a cantrip.
    expect(errorsOf([entry(HEXER, 1, [S.fireBolt])])).toEqual([]);
  });

  it("orderOfChecks", () => {
    // Fireball for a Cleric 1: chosen elsewhere, off the list and too high.
    expect(errorsOf([entry(CLERIC, 1, [S.fireball]), entry(WIZARD, 5, [S.fireball])])[0]).toEqual(
      error(0, S.fireball, "Already chosen through Wizard."),
    );
    // Off the list and too high.
    expect(errorsOf([entry(CLERIC, 1, [S.fireball])])).toEqual([error(0, S.fireball, "Not on the Cleric spell list.")]);
  });

  it("tooManyCantrips", () => {
    const four = [S.fireBolt, S.light, S.mageHand, S.prestidigitation];
    expect(errorsOf([entry(WIZARD, 1, four)])).toEqual([
      { tab: "SPELLS", field: "classes[0].spells", message: "Too many cantrips: 4 of 3." },
    ]);
    // Over through stored spells alone never blocks.
    expect(errorsOf([entry(WIZARD, 1, four)], context({ baseline: { [WIZARD]: four } }))).toEqual([]);
    // ... but one new cantrip on top does.
    const stored = context({ baseline: { [WIZARD]: [S.fireBolt, S.light, S.mageHand] } });
    expect(errorsOf([entry(WIZARD, 1, four)], stored).map((e) => e.message)).toEqual(["Too many cantrips: 4 of 3."]);
    // An unknown number is no limit.
    expect(errorsOf([entry(HEXER, 1, [S.fireBolt])])).toEqual([]);
  });

  it("tooManySpells", () => {
    // Sorcerer 1 knows 2 spells; the cantrips are counted on their own.
    const spells = [S.fireBolt, S.light, S.magicMissile, S.shield, S.sleep];
    expect(errorsOf([entry(SORCERER, 1, spells)])).toEqual([
      { tab: "SPELLS", field: "classes[0].spells", message: "Too many spells: 3 of 2." },
    ]);
    // A new cantrip does not make stored spells over the number an error.
    const stored = context({ baseline: { [SORCERER]: [S.magicMissile, S.shield, S.sleep] } });
    expect(errorsOf([entry(SORCERER, 1, spells)], stored)).toEqual([]);
    // A spell listed twice is counted once; an id the list does not know is not counted.
    expect(errorsOf([entry(SORCERER, 1, [S.magicMissile, S.shield, S.unknown])]).map((e) => e.message))
      .toEqual(["Unknown spell."]);
    // A formula class counts against its sum: Cleric 1 with Wis 12 prepares 2.
    const cleric = blocksOf([entry(CLERIC, 1, [S.bless, S.detectMagic, S.guidance])], NO_SPELL_CONTEXT,
      { ...SCORES, WIS: 12 });
    expect(classSpellErrors(cleric, SPELLS, {})).toEqual([]);
    const full = blocksOf([entry(CLERIC, 1, [S.bless, S.detectMagic])], NO_SPELL_CONTEXT, { ...SCORES, WIS: 8 });
    expect(classSpellErrors(full, SPELLS, {}).map((e) => e.message)).toEqual(["Too many spells: 2 of 1."]);
  });

  it("storedSpellsAreExempt", () => {
    // Stored for the Cleric: off its list, too high, and chosen through the Wizard too.
    const ctx = context({
      baseline: { [CLERIC]: [S.fireball, S.unknown], [WIZARD]: [S.fireball] },
      chosenElsewhere: { [S.fireball]: "" },
    });
    expect(errorsOf([entry(CLERIC, 1, [S.fireball, S.unknown]), entry(WIZARD, 5, [S.fireball])], ctx)).toEqual([]);
  });

  it("withoutTheSpellListTheServerIsTheJudge", () => {
    const blocks = blocksOf([entry(WIZARD, 1, [S.unknown, S.bless])]);
    expect(classSpellErrors(blocks, null, {})).toEqual([]);
  });
});

describe("addProblem", () => {
  it("addProblemReasons", () => {
    const blocks = blocksOf([
      entry(WIZARD, 1, [S.fireBolt, S.light, S.mageHand]),
      entry(CLERIC, 1, [S.guidance, S.bless]),
    ]);
    const [wizard, cleric] = blocks;
    const reason = (block: SpellBlock, id: number, elsewhere: Record<number, string> = {}) =>
      addProblem(block, spell(id), blocks, SPELLS, elsewhere);

    expect(reason(wizard, S.prestidigitation)).toBe("Class is full");
    expect(reason(wizard, S.bless)).toBe("Chosen through Cleric");
    expect(reason(cleric, S.spark)).toBe("Not on the Cleric list");
    expect(reason(wizard, S.fireball)).toBe("Level too high");
    expect(reason(wizard, S.shield)).toBeNull();
    expect(reason(wizard, S.shield, { [S.shield]: "" })).toBe("Chosen without a class");
    expect(reason(wizard, S.shield, { [S.shield]: "Artificer (PDF)" })).toBe("Chosen through Artificer (PDF)");
    expect(reason(wizard, S.fireBolt)).toBe("Already chosen");
    // The checks come in the server's order: chosen elsewhere before the list.
    expect(reason(cleric, S.fireBolt)).toBe("Chosen through Wizard");

    const [paladin] = blocksOf([entry(PALADIN, 2)]);
    expect(addProblem(paladin, spell(S.spark), [paladin], SPELLS, {})).toBe("No cantrips");
    // A subclass caster names the list it chooses from.
    const [knight] = blocksOf([entry(FIGHTER, 3, undefined, ELDRITCH_KNIGHT)]);
    expect(addProblem(knight, spell(S.bless), [knight], SPELLS, {})).toBe("Not on the Wizard list");
  });

  it("aStoredSpellCanBePutBack", () => {
    // Removed in this session: stored, so no rule but the count applies --
    // and the count only blocks when something new is among the cantrips.
    const stored = [S.fireBolt, S.light, S.mageHand, S.guidance];
    const ctx = context({ baseline: { [WIZARD]: stored } });
    const [kept] = blocksOf([entry(WIZARD, 1, [S.fireBolt, S.light, S.mageHand])], ctx);
    expect(addProblem(kept, spell(S.guidance), [kept], SPELLS, {})).toBeNull();
    const [swapped] = blocksOf([entry(WIZARD, 1, [S.fireBolt, S.light, S.rayOfFrost])], ctx);
    expect(addProblem(swapped, spell(S.guidance), [swapped], SPELLS, {})).toBe("Class is full");
  });
});

describe("storedWarning", () => {
  it("namesTheRuleAStoredSpellBreaks", () => {
    const [wizard] = blocksOf([entry(WIZARD, 3)]);
    expect(storedWarning(wizard, spell(S.bless))).toBe("Not on the Wizard list");
    expect(storedWarning(wizard, spell(S.fireball))).toBe("Level too high");
    expect(storedWarning(wizard, spell(S.shield))).toBeNull();
    expect(storedWarning(wizard, spell(S.fireBolt))).toBeNull();
    const [knight] = blocksOf([entry(FIGHTER, 3, undefined, ELDRITCH_KNIGHT)]);
    expect(storedWarning(knight, spell(S.guidance))).toBe("Not on the Wizard list");
  });
});

describe("trimClassSpells", () => {
  function trim(classes: ClassEntryDraft[], ctx: SpellContext = NO_SPELL_CONTEXT, spells: typeof SPELLS | null = SPELLS) {
    const draft: CharacterDraft = buildValidDraft({ classes });
    const result = trimClassSpells(draft, spellBlocks(draft, catalog(), ctx, SCORES), spells, ctx.baseline, catalog());
    return { draft, result, lists: result.draft.classes.map((c) => c.spellIds) };
  }

  it("trimRemovesOnlyNewSpells", () => {
    // The Wizard was level 5 with Counterspell; Fireball was added, then the level lowered.
    const ctx = context({ baseline: { [WIZARD]: [S.counterspell, S.bless] } });
    const { result, lists } = trim([entry(WIZARD, 3, [S.counterspell, S.bless, S.fireball, S.shield])], ctx);
    expect(lists).toEqual([[S.counterspell, S.bless, S.shield]]);
    expect(result.notices).toEqual(["Removed Fireball from Wizard: no longer allowed."]);
  });

  it("trimRemovesNewSpellsOffTheList", () => {
    // The subclass changed away from Eldritch Knight: the block is gone.
    const { result, lists } = trim([entry(FIGHTER, 3, [S.shield, S.fireBolt], CHAMPION)]);
    expect(lists).toEqual([[]]);
    expect(result.notices).toEqual([
      "Removed Shield, Fire Bolt from Fighter: the class can no longer choose spells.",
    ]);
    // A new cantrip on a class without cantrips, and a spell of another list.
    const paladin = trim([entry(PALADIN, 2, [S.spark, S.bless, S.shield])]);
    expect(paladin.lists).toEqual([[S.bless]]);
    expect(paladin.result.notices).toEqual(["Removed Spark, Shield from Paladin: no longer allowed."]);
  });

  it("overTheNumberIsNeverTrimmed", () => {
    // A formula class whose score was lowered: a Wizard 1 with Int 16 prepares
    // 4 spells, with Int 1 (a "17" half typed) only 1.
    const four = [S.magicMissile, S.shield, S.detectMagic, S.sleep];
    const draft: CharacterDraft = buildValidDraft({ classes: [entry(WIZARD, 1, four)] });
    const blocks = spellBlocks(draft, catalog(), NO_SPELL_CONTEXT, { ...SCORES, INT: 1 });
    expect(blocks[0].maxSpells).toBe(1);
    const lowered = trimClassSpells(draft, blocks, SPELLS, {}, catalog());
    expect(lowered.draft).toBe(draft);
    expect(lowered.notices).toEqual([]);
    // Finish is what stops it (check 6).
    expect(classSpellErrors(blocks, SPELLS, {}).map((e) => e.message)).toEqual(["Too many spells: 4 of 1."]);

    // A table class whose level was lowered: a Sorcerer 1 knows 2 spells.
    const sorcerer = trim([entry(SORCERER, 1, [S.magicMissile, S.shield, S.fireBolt, S.sleep])]);
    expect(sorcerer.result.draft).toBe(sorcerer.draft);
    expect(sorcerer.result.notices).toEqual([]);
    expect(errorsOf(sorcerer.draft.classes).map((e) => e.message)).toEqual(["Too many spells: 3 of 2."]);

    // Cantrips, with a stored one among them: a Wizard has 3.
    const ctx = context({ baseline: { [WIZARD]: [S.fireBolt] } });
    const cantrips = [S.light, S.fireBolt, S.mageHand, S.prestidigitation, S.shield, S.rayOfFrost];
    const wizard = trim([entry(WIZARD, 1, cantrips)], ctx);
    expect(wizard.result.draft).toBe(wizard.draft);
    expect(wizard.result.notices).toEqual([]);
    expect(errorsOf(wizard.draft.classes, ctx).map((e) => e.message)).toEqual(["Too many cantrips: 5 of 3."]);
  });

  it("aSpellOffTheListStillGoesFromAnOverFullClass", () => {
    // List and level trimming is untouched: Bless is not a Wizard spell and
    // Fireball is too high. The four cantrips stay although a Wizard has 3.
    const { result, lists } = trim([entry(WIZARD, 1, [
      S.magicMissile, S.bless, S.shield, S.fireball, S.detectMagic, S.sleep, S.fireBolt, S.light, S.mageHand,
      S.prestidigitation,
    ])]);
    expect(lists).toEqual([[
      S.magicMissile, S.shield, S.detectMagic, S.sleep, S.fireBolt, S.light, S.mageHand, S.prestidigitation,
    ]]);
    expect(result.notices).toEqual(["Removed Bless, Fireball from Wizard: no longer allowed."]);
  });

  it("trimNeverRemovesStoredSpells", () => {
    // Over the number through stored spells, one of them off the list and too high.
    const stored = [S.fireBolt, S.light, S.mageHand, S.prestidigitation, S.fireball, S.bless, S.unknown];
    const ctx = context({ baseline: { [WIZARD]: stored } });
    const { draft, result } = trim([entry(WIZARD, 1, stored)], ctx);
    expect(result.draft).toBe(draft);
    expect(result.notices).toEqual([]);
    // Over through stored spells, one new on top: nothing goes for the
    // number; Finish reports it.
    const more = trim([entry(WIZARD, 1, [...stored, S.rayOfFrost])], ctx);
    expect(more.result.draft).toBe(more.draft);
    expect(more.result.notices).toEqual([]);
    expect(errorsOf(more.draft.classes, ctx).map((e) => e.message)).toEqual(["Too many cantrips: 5 of 3."]);
    // A stored spell of an entry that lost its block (the class no longer casts) stays.
    const kept = trim([entry(77, 1, [S.fireBolt, S.light])], context({ baseline: { 77: [S.fireBolt] } }));
    expect(kept.lists).toEqual([[S.fireBolt]]);
    // A class the catalogue does not know has no name to give.
    expect(kept.result.notices).toEqual(["Removed Light: the class can no longer choose spells."]);
  });

  it("trimLeavesAFittingDraftAlone", () => {
    const { draft, result } = trim([entry(WIZARD, 3, [S.fireBolt, S.shield]), entry(COMMONER, 1), entry(CLERIC, 1)]);
    expect(result.draft).toBe(draft);
    expect(result.notices).toEqual([]);
  });

  it("trimWithoutTheSpellListDoesNothing", () => {
    const { draft, result } = trim([entry(WIZARD, 1, [S.fireball, S.bless, S.unknown])], NO_SPELL_CONTEXT, null);
    expect(result.draft).toBe(draft);
    expect(result.notices).toEqual([]);
  });
});

describe("unfinishedSpellItems", () => {
  it("unfinishedItems", () => {
    const blocks = blocksOf([
      // 2 of 3 cantrips, 4 of 6 spells.
      entry(WIZARD, 3, [S.fireBolt, S.light, S.magicMissile, S.shield, S.sleep, S.detectMagic]),
      // Unknown numbers: nothing to finish.
      entry(HEXER, 3, []),
      // At the number (cantrips 4) and over it (spells 2).
      entry(SORCERER, 1, [S.fireBolt, S.light, S.mageHand, S.guidance, S.magicMissile, S.shield, S.sleep]),
      // No cantrips at all: only the spells are open.
      entry(PALADIN, 2, []),
    ]);
    expect(unfinishedSpellItems(blocks, SPELLS)).toEqual([
      { tab: "SPELLS", text: "Wizard: 2 of 3 cantrips" },
      { tab: "SPELLS", text: "Wizard: 4 of 6 spells" },
      { tab: "SPELLS", text: "Paladin: 0 of 4 spells" },
    ]);
    // Without the spell list nothing can be counted.
    expect(unfinishedSpellItems(blocks, null)).toEqual([]);
  });
});
