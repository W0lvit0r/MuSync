import { describe, it, expect } from "vitest";
import { scorePreviews } from "./scorePreview";
import {
  BACKGROUNDS, buildBackgroundCatalog, buildCatalogBackground,
  buildFeatCatalog, buildFeatDraft, buildFeature, buildPick, buildPickCatalog, buildScoreBonuses, buildValidDraft,
  FEAT_PARTS, FEATS, FEATURES, HALF_ELF,
} from "@/test/characterEditorFixtures";
import type { ImportAdjustmentRow } from "@/types/CharacterEditorTypes";

const catalog = buildPickCatalog();
// Species 21 is the Hill Dwarf (CON +2, WIS +1); the Fighter is class 1.
const hillDwarf = (abilities = {}) =>
  buildValidDraft({ abilities: { STR: 10, DEX: 12, CON: 14, INT: 8, WIS: 13, CHA: 15, ...abilities } });

describe("scorePreviews", () => {
  it("speciesIncreaseIsAPart", () => {
    const previews = scorePreviews(hillDwarf(), catalog, [], []);

    expect(previews.CON).toEqual({
      base: 14, parts: [{ label: "Hill Dwarf", amount: 2 }], total: 16, capped: false,
    });
    expect(previews.WIS.parts).toEqual([{ label: "Hill Dwarf", amount: 1 }]);
    expect(previews.WIS.total).toBe(14);
    expect(previews.STR.parts).toEqual([]);
  });

  it("abilityPicksAreParts", () => {
    const draft = buildValidDraft({
      classes: [{ classId: 1, level: 4, subclassId: null }],
      speciesId: HALF_ELF,
      picks: [
        buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiScores] }),
        buildPick(FEATURES.asiScoresChoice, { abilities: ["STR", "STR"] }),
        buildPick(FEATURES.halfElfScores, { abilities: ["DEX", "WIS"] }),
      ],
    });
    const previews = scorePreviews(draft, catalog, [], []);

    expect(previews.STR.parts).toEqual([
      { label: "Fighter level 4", amount: 1 }, { label: "Fighter level 4", amount: 1 },
    ]);
    expect(previews.STR.total).toBe(12);
    expect(previews.DEX.parts).toEqual([{ label: "Half-Elf", amount: 1 }]);
  });

  it("featIncreasesAreParts", () => {
    const previews = scorePreviews(
      buildValidDraft({ speciesId: null }), catalog, [{ featName: "Resilient", ability: "CON", amount: 1 }], [],
    );

    expect(previews.CON.parts).toEqual([{ label: "Resilient", amount: 1 }]);
    expect(previews.CON.total).toBe(15);
  });

  // B2b: a flat score bonus of an active feat's part is an increase inside the cap.
  it("featFlatScoreEffectIsAnIncrease", () => {
    const featCatalog = buildFeatCatalog();
    featCatalog.feats.push({
      id: 351, name: "Strong", homebrew: true, description: "", repeatable: false, prerequisites: [],
      features: [buildFeature({ id: 952, name: "Might", passives: [buildScoreBonuses(8, { STRENGTH: 2 })] })],
    });
    const draft = buildValidDraft({
      classes: [{ classId: 1, level: 4, subclassId: null }],
      speciesId: null,
      abilities: { STR: 19, DEX: 12, CON: 14, INT: 8, WIS: 13, CHA: 15 },
      picks: [buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiFeat] })],
      feats: [buildFeatDraft(351, FEATURES.asiFeatChoice)],
    });

    expect(scorePreviews(draft, featCatalog, [], []).STR).toEqual({
      base: 19,
      parts: [{ label: "Strong", amount: 2 }, { label: "Maximum 20", amount: -1 }],
      total: 20,
      capped: true,
    });
  });

  // B2b: the "+1" of a draft feat on an open choice; inactive feats add nothing.
  it("featIncreaseComesFromTheDraft", () => {
    const resilient = buildFeatDraft(FEATS.resilient, FEATURES.asiFeatChoice, [
      buildPick(FEAT_PARTS.resilientScore, { abilities: ["CON"] }),
    ]);
    const draftAt = (level: number) => buildValidDraft({
      classes: [{ classId: 1, level, subclassId: null }],
      speciesId: null,
      picks: [buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiFeat] })],
      feats: [resilient],
    });

    const previews = scorePreviews(draftAt(4), buildFeatCatalog(), [], []);
    expect(previews.CON.parts).toEqual([{ label: "Resilient", amount: 1 }]);
    expect(previews.CON.total).toBe(15);
    expect(scorePreviews(draftAt(3), buildFeatCatalog(), [], []).CON.parts).toEqual([]);
  });

  it("capAddsAMaximumLine", () => {
    const previews = scorePreviews(hillDwarf({ CON: 19 }), catalog, [], []);

    expect(previews.CON).toEqual({
      base: 19,
      parts: [{ label: "Hill Dwarf", amount: 2 }, { label: "Maximum 20", amount: -1 }],
      total: 20,
      capped: true,
    });
  });

  it("baseAtTwentyIgnoresIncreases", () => {
    const previews = scorePreviews(hillDwarf({ CON: 20 }), catalog, [], []);

    expect(previews.CON.total).toBe(20);
    expect(previews.CON.capped).toBe(true);
    expect(previews.CON.parts).toEqual([{ label: "Hill Dwarf", amount: 2 }, { label: "Maximum 20", amount: -2 }]);
  });

  const minusTwo: ImportAdjustmentRow = { kind: "VALUE", id: 1, target: "CONSTITUTION", value: -2 };

  it("adjustmentOffsetsAnIncrease", () => {
    const previews = scorePreviews(hillDwarf({ CON: 16 }), catalog, [], [minusTwo]);

    expect(previews.CON.total).toBe(16);
    expect(previews.CON.capped).toBe(false);
    expect(previews.CON.parts).toEqual([
      { label: "Hill Dwarf", amount: 2 }, { label: "Imported adjustment", amount: -2 },
    ]);
    // Right below 20 too: the whole increase is offset, nothing is cut.
    const high = scorePreviews(hillDwarf({ CON: 19 }), catalog, [], [minusTwo]);
    expect(high.CON.total).toBe(19);
    expect(high.CON.capped).toBe(false);
  });

  // The Hill Dwarf Fighter 4 with both Ability Score Improvement picks on CON.
  const withConPicks = (con: number) =>
    buildValidDraft({
      abilities: { STR: 10, DEX: 12, CON: con, INT: 8, WIS: 13, CHA: 15 },
      classes: [{ classId: 1, level: 4, subclassId: null }],
      picks: [
        buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiScores] }),
        buildPick(FEATURES.asiScoresChoice, { abilities: ["CON", "CON"] }),
      ],
    });

  it("adjustmentIsInsideTheCap", () => {
    const previews = scorePreviews(withConPicks(18), catalog, [], [minusTwo]);

    expect(previews.CON).toEqual({
      base: 18,
      parts: [
        { label: "Hill Dwarf", amount: 2 },
        { label: "Fighter level 4", amount: 1 },
        { label: "Fighter level 4", amount: 1 },
        { label: "Imported adjustment", amount: -2 },
      ],
      total: 20,
      capped: false,
    });
  });

  it("adjustmentPlusPicksAreCappedAtTwenty", () => {
    const previews = scorePreviews(withConPicks(19), catalog, [], [minusTwo]);

    expect(previews.CON).toEqual({
      base: 19,
      parts: [
        { label: "Hill Dwarf", amount: 2 },
        { label: "Fighter level 4", amount: 1 },
        { label: "Fighter level 4", amount: 1 },
        { label: "Imported adjustment", amount: -2 },
        { label: "Maximum 20", amount: -1 },
      ],
      total: 20,
      capped: true,
    });
  });

  it("negativeSumIsAppliedInFull", () => {
    const frail = buildPickCatalog();
    frail.species[1].features.push(buildFeature({
      id: 900, name: "Frail", passives: [buildScoreBonuses(3, { STRENGTH: -1 })],
    }));

    for (const base of [10, 20]) {
      const previews = scorePreviews(hillDwarf({ STR: base }), frail, [], []);

      expect(previews.STR).toEqual({
        base, parts: [{ label: "Hill Dwarf", amount: -1 }], total: base - 1, capped: false,
      });
    }
  });

  it("ignoresAdjustmentsOfOtherKindsAndSlots", () => {
    const rows: ImportAdjustmentRow[] = [
      { kind: "SKILL", id: 2, target: "CONSTITUTION", value: 3 },
      { kind: "VALUE", id: 3, target: "ARMOR_CLASS", value: 3 },
    ];

    expect(scorePreviews(hillDwarf(), catalog, [], rows).CON.total).toBe(16);
  });

  it("nullBaseHasNoTotal", () => {
    const draft = hillDwarf();
    draft.abilities.CON = null;
    const previews = scorePreviews(draft, catalog, [], []);

    expect(previews.CON).toEqual({ base: null, parts: [], total: null, capped: false });
  });

  // C2: the draft's background is a source like the species.
  it("abilityBreakdownSeesBackgroundGrants", () => {
    const withBackground = buildBackgroundCatalog();
    withBackground.backgrounds.push(buildCatalogBackground({
      id: BACKGROUNDS.sage,
      name: "Scout",
      features: [buildFeature({ id: 770, name: "Trail Hardened", passives: [buildScoreBonuses(7, { STRENGTH: 1 })] })],
    }));
    const draft = buildValidDraft({
      background: { backgroundId: BACKGROUNDS.sage, replacements: [], equipmentItemIds: [] },
    });

    expect(scorePreviews(draft, withBackground, [], []).STR).toEqual({
      base: 10, parts: [{ label: "Scout", amount: 1 }], total: 11, capped: false,
    });
    expect(scorePreviews(buildValidDraft(), withBackground, [], []).STR.parts).toEqual([]);
  });

  it("noIncreasesNoParts", () => {
    const previews = scorePreviews(buildValidDraft({ speciesId: null }), catalog, [], []);

    for (const preview of Object.values(previews)) {
      expect(preview.parts).toEqual([]);
      expect(preview.total).toBe(preview.base);
      expect(preview.capped).toBe(false);
    }
  });
});
