import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useCharacterDraft } from "./useCharacterDraft";
import * as service from "@/services/characterSheetService";
import { loadAuthData } from "@/utils/storage";
import { emptyDraft } from "@/pages/CharacterEditor/validateDraft";
import {
  BACKGROUNDS, buildBackgroundCatalog, ITEMS, SKILLS,
  buildCastingCatalog, buildCatalog, buildEditorData, buildFeatCatalog, buildFeatContext, buildFeatDraft, buildImportedEditorData, buildPick,
  buildPickCatalog, buildSpellCatalog, buildSpellPick, buildSpells, buildValidDraft, FEAT_PARTS, FEATS, FEATURES,
  HIGH_ELF, PDF_FEATS, SPELL_CHOICES, SPELL_CLASSES, SPELLS,
} from "@/test/characterEditorFixtures";
import { buildCharacterDTO } from "@/test/characterSheetFixtures";
import type { CharacterEditorData, PickDraft } from "@/types/CharacterEditorTypes";
import type { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";

vi.mock("@/services/characterSheetService", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/services/characterSheetService")>();
  return {
    ...actual,
    getCharacterCatalog: vi.fn(),
    createCharacter: vi.fn(),
    getCharacterForEdit: vi.fn(),
    updateCharacter: vi.fn(),
    deleteImportAdjustment: vi.fn(),
    getProficiencyLabels: vi.fn(),
    getCatalogSpells: vi.fn(),
  };
});
vi.mock("@/utils/storage");

// What a save sends when the character has no background (C2 P1).
const NO_BACKGROUND = { backgroundId: null, replacements: [], equipmentItemIds: [] };

const labels: ProficiencyLabelsDTO = {
  armorProficiencies: {},
  weaponProficiencies: {},
  toolProficiencies: { SMITHS_TOOLS: "Smith's tools" },
  languages: {},
};

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "player", jwt: "token" });
  vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCatalog());
  vi.mocked(service.getProficiencyLabels).mockResolvedValue(labels);
  vi.mocked(service.getCatalogSpells).mockResolvedValue(buildSpells());
});

async function renderLoaded(characterId: number | null) {
  const hook = renderHook(() => useCharacterDraft(7, characterId));
  await waitFor(() => expect(hook.result.current.loading).toBe(false));
  return hook;
}

describe("useCharacterDraft", () => {
  it("create mode starts empty and loads the catalogue", async () => {
    const { result } = await renderLoaded(null);

    expect(service.getCharacterCatalog).toHaveBeenCalledWith(7, 5);
    expect(service.getCharacterForEdit).not.toHaveBeenCalled();
    expect(result.current.catalog).toEqual(buildCatalog());
    expect(result.current.draft).toEqual(emptyDraft());
    expect(result.current.dirty).toBe(false);
    expect(result.current.loadError).toBeNull();
    expect(result.current.proficientSkillIds).toEqual([]);
    expect(result.current.proficiencyLabels).toEqual(labels);
    expect(result.current.loadNotices).toEqual([]);
    expect(result.current.imported).toBe(false);
    expect(result.current.featScoreIncreases).toEqual([]);
  });

  it("a failed label load leaves the labels null and the editor usable", async () => {
    const logged = vi.spyOn(console, "error").mockImplementation(() => {});
    vi.mocked(service.getProficiencyLabels).mockRejectedValue(new Error("down"));
    const { result } = await renderLoaded(null);

    expect(result.current.proficiencyLabels).toBeNull();
    expect(result.current.loadError).toBeNull();
    expect(result.current.catalog).toEqual(buildCatalog());
    expect(logged).toHaveBeenCalledTimes(1);
    logged.mockRestore();
  });

  it("edit mode loads the picks and the proficiency baseline", async () => {
    const picks = [buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] })];
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({ picks, proficientSkillIds: [3, 5] }));
    const { result } = await renderLoaded(9);

    expect(result.current.draft.picks).toEqual(picks);
    expect(result.current.proficientSkillIds).toEqual([3, 5]);
    expect(result.current.loadNotices).toEqual([]);
  });

  it("edit mode defaults missing picks and baseline to empty", async () => {
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
      picks: undefined as unknown as PickDraft[],
      proficientSkillIds: undefined as unknown as number[],
    }));
    const { result } = await renderLoaded(9);

    expect(result.current.draft.picks).toEqual([]);
    expect(result.current.proficientSkillIds).toEqual([]);
  });

  it("edit mode exposes the imported flag and the feat score increases", async () => {
    const featScoreIncreases = [{ featName: "Resilient", ability: "CON" as const, amount: 1 }];
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({ imported: true, featScoreIncreases }));
    const { result } = await renderLoaded(9);

    expect(result.current.imported).toBe(true);
    expect(result.current.featScoreIncreases).toEqual(featScoreIncreases);
    expect(result.current.dirty).toBe(false);
  });

  it("edit mode defaults a missing imported flag and feat score increases", async () => {
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
      imported: undefined as unknown as boolean,
      featScoreIncreases: undefined as unknown as CharacterEditorData["featScoreIncreases"],
    }));
    const { result } = await renderLoaded(9);

    expect(result.current.imported).toBe(false);
    expect(result.current.featScoreIncreases).toEqual([]);
  });

  it("edit mode loads ability picks and defaults a pick without them", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildPickCatalog());
    const withoutAbilities = { featureId: FEATURES.abilityScoreImprovement, optionIds: [FEATURES.asiScores], values: [], skillIds: [] };
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
      classes: [{ classId: 1, level: 4, subclassId: 11 }],
      picks: [
        withoutAbilities as unknown as PickDraft,
        buildPick(FEATURES.asiScoresChoice, { abilities: ["STR", "STR"] }),
      ],
    }));
    const { result } = await renderLoaded(9);

    expect(result.current.draft.picks).toEqual([
      buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiScores] }),
      buildPick(FEATURES.asiScoresChoice, { abilities: ["STR", "STR"] }),
    ]);
    expect(result.current.loadNotices).toEqual([]);
  });

  it("edit mode drops stored picks that no longer fit, without becoming dirty", async () => {
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
      classes: [{ classId: 1, level: 2, subclassId: null }],
      picks: [
        buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] }),
        buildPick(FEATURES.maneuvers, { optionIds: [FEATURES.parry] }),
      ],
    }));
    const { result } = await renderLoaded(9);

    expect(result.current.draft.picks).toEqual([buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] })]);
    expect(result.current.loadNotices).toEqual([
      "Removed the picks of Maneuvers: the choice is no longer available.",
    ]);
    expect(result.current.dirty).toBe(false);
  });

  it("save checks an Expertise pick against the stored proficiencies", async () => {
    const catalog = buildCatalog();
    catalog.classes[0].features.push({
      ...catalog.classes[0].features[2],
      id: 500,
      name: "Expertise",
      classScope: null,
      allowedSkillIds: [],
      proficiencyLevel: "EXPERTISE",
      requiresProficiency: true,
    });
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(catalog);
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
      picks: [buildPick(500, { skillIds: [2] })],
      proficientSkillIds: [2],
    }));
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);

    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome).toEqual({ ok: true, characterId: 9 });
  });

  it("edit mode prefills the draft from the editor data", async () => {
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(
      buildEditorData({
        age: null as unknown as string,
        abilities: { STR: 10 } as CharacterEditorData["abilities"],
        adjustments: [{ kind: "VALUE", id: 3, target: "ARMOR_CLASS", value: 11 }],
        unlinkedClassNames: ["Artificer"],
      }),
    );
    const { result } = await renderLoaded(9);

    expect(service.getCharacterForEdit).toHaveBeenCalledWith(7, 9, 5);
    expect(result.current.draft).toEqual({
      ...buildValidDraft(),
      age: "",
      abilities: { STR: 10, DEX: null, CON: null, INT: null, WIS: null, CHA: null },
    });
    expect(result.current.adjustments).toEqual([{ kind: "VALUE", id: 3, target: "ARMOR_CLASS", value: 11 }]);
    expect(result.current.unlinkedClassNames).toEqual(["Artificer"]);
    expect(result.current.dirty).toBe(false);
  });

  it("reports a load failure", async () => {
    vi.mocked(service.getCharacterCatalog).mockRejectedValue(new Error("down"));
    const { result } = await renderLoaded(null);

    expect(result.current.loadError).toBe("Failed to load the character editor.");
  });

  it("becomes dirty on a patch or an updater", async () => {
    const { result } = await renderLoaded(null);

    act(() => result.current.setDraft({ name: "Ivy" }));
    expect(result.current.draft.name).toBe("Ivy");
    expect(result.current.dirty).toBe(true);

    act(() => result.current.setDraft((d) => ({ ...d, age: d.name + "?" })));
    expect(result.current.draft.age).toBe("Ivy?");
  });

  it("save returns client errors without calling the API", async () => {
    const { result } = await renderLoaded(null);

    let outcome: Awaited<ReturnType<typeof result.current.save>> | undefined;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome?.ok).toBe(false);
    expect(outcome && !outcome.ok && outcome.errors[0]).toEqual({
      tab: "GENERAL", field: "name", message: "Name is required.",
    });
    expect(service.createCharacter).not.toHaveBeenCalled();
  });

  it("save creates the character and returns its id", async () => {
    vi.mocked(service.createCharacter).mockResolvedValue(buildCharacterDTO({ id: 42 }));
    const { result } = await renderLoaded(null);
    act(() => result.current.setDraft(buildValidDraft()));

    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });

    // spellPicks: the server then replaces the stored spell picks with the sent ones.
    expect(service.createCharacter).toHaveBeenCalledWith(7, 5, {
      ...buildValidDraft(), background: NO_BACKGROUND, spellPicks: true,
    });
    expect(outcome).toEqual({ ok: true, characterId: 42 });
    expect(result.current.dirty).toBe(false);
    expect(result.current.saving).toBe(false);
  });

  it("save updates in edit mode", async () => {
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData());
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);

    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(service.updateCharacter).toHaveBeenCalledWith(7, 9, 5, {
      ...buildValidDraft(), background: NO_BACKGROUND, spellPicks: true,
    });
    expect(outcome).toEqual({ ok: true, characterId: 9 });
  });

  // C2 P1: a save always sends the background object, never leaves it out.
  it("noBackgroundSendsNullIdNotAbsent", async () => {
    vi.mocked(service.createCharacter).mockResolvedValue(buildCharacterDTO({ id: 42 }));
    const { result } = await renderLoaded(null);
    act(() => result.current.setDraft(buildValidDraft({ background: null })));

    await act(async () => {
      await result.current.save();
    });

    const body = vi.mocked(service.createCharacter).mock.calls[0][2];
    expect(body.background).toEqual({ backgroundId: null, replacements: [], equipmentItemIds: [] });
  });

  it("saveSendsTheBackgroundObject", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildBackgroundCatalog());
    vi.mocked(service.createCharacter).mockResolvedValue(buildCharacterDTO({ id: 42 }));
    const { result } = await renderLoaded(null);
    const background = {
      backgroundId: BACKGROUNDS.guide,
      replacements: [{ replacedSkillId: SKILLS.perception, replacedTool: null, replacementSkillId: SKILLS.arcana, replacementTool: null }],
      equipmentItemIds: [ITEMS.pouch, ITEMS.saw],
    };
    act(() => result.current.setDraft(buildValidDraft({ background })));

    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome).toEqual({ ok: true, characterId: 42 });
    expect(vi.mocked(service.createCharacter).mock.calls[0][2].background).toEqual(background);
  });

  it("aBackgroundErrorStopsTheSave", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildBackgroundCatalog());
    const { result } = await renderLoaded(null);
    act(() => result.current.setDraft(buildValidDraft({
      background: { backgroundId: BACKGROUNDS.guide, replacements: [], equipmentItemIds: [ITEMS.pouch, 999] },
    })));

    let outcome: Awaited<ReturnType<typeof result.current.save>> | undefined;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome).toEqual({
      ok: false,
      errors: [{ tab: "BACKGROUND", field: "background.equipment[1]", message: "Not an allowed item." }],
      message: null,
    });
    expect(service.createCharacter).not.toHaveBeenCalled();
  });

  it("loadedDraftSavesUnchanged", async () => {
    const replacements = [
      { replacedSkillId: SKILLS.perception, replacedTool: null, replacementSkillId: SKILLS.arcana, replacementTool: null },
    ];
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildBackgroundCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
      background: { backgroundId: BACKGROUNDS.guide, replacements, equipmentItemIds: [] },
    }));
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);

    expect(result.current.originalBackgroundId).toBe(BACKGROUNDS.guide);
    expect(result.current.loadNotices).toEqual([]);
    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });

    // Unchanged background: the server reads no items, so none need choosing.
    expect(outcome).toEqual({ ok: true, characterId: 9 });
    const sent = vi.mocked(service.updateCharacter).mock.calls[0][3].background;
    expect(sent?.backgroundId).toBe(BACKGROUNDS.guide);
    expect(sent?.replacements).toEqual(replacements);
  });

  it("aPdfOnlyBackgroundLoadsAsNoBackground", async () => {
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData());
    const { result } = await renderLoaded(9);

    expect(result.current.draft.background).toBeNull();
    expect(result.current.originalBackgroundId).toBeNull();
  });

  it("carriesTheStoredBackgroundText", async () => {
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({ backgroundText: "Sailor" }));
    const { result } = await renderLoaded(9);

    expect(result.current.backgroundText).toBe("Sailor");
  });

  it("aLoadedReplacementWhoseDuplicateIsGoneIsTrimmedWithANotice", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildBackgroundCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
      speciesId: 22,
      size: "MEDIUM",
      background: {
        backgroundId: BACKGROUNDS.guide,
        replacements: [{ replacedSkillId: SKILLS.perception, replacedTool: null, replacementSkillId: SKILLS.arcana, replacementTool: null }],
        equipmentItemIds: [],
      },
    }));
    const { result } = await renderLoaded(9);

    expect(result.current.draft.background?.replacements).toEqual([]);
    expect(result.current.loadNotices).toHaveLength(1);
    expect(result.current.loadNotices[0]).toContain("Perception");
  });

  it("anImportedCharacterNeverNeedsItsEquipmentChosen", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildBackgroundCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({ imported: true }));
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);
    act(() => result.current.setDraft((d) => ({
      ...d, background: { backgroundId: BACKGROUNDS.guide, replacements: [], equipmentItemIds: [] },
    })));

    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome).toEqual({ ok: true, characterId: 9 });
  });

  it("edit mode saves an unchanged imported score above 20", async () => {
    const valid = buildValidDraft();
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(
      buildEditorData({ abilities: { ...valid.abilities, STR: 24 } }),
    );
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);

    expect(result.current.originalAbilities).toEqual({ ...valid.abilities, STR: 24 });
    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome).toEqual({ ok: true, characterId: 9 });
    expect(service.updateCharacter).toHaveBeenCalledWith(7, 9, 5, {
      ...valid, abilities: { ...valid.abilities, STR: 24 }, background: NO_BACKGROUND, spellPicks: true,
    });
  });

  it("edit mode rejects changing an imported score above 20", async () => {
    const valid = buildValidDraft();
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(
      buildEditorData({ abilities: { ...valid.abilities, STR: 24 } }),
    );
    const { result } = await renderLoaded(9);
    act(() => result.current.setDraft((d) => ({ ...d, abilities: { ...d.abilities, STR: 25 } })));

    let outcome: Awaited<ReturnType<typeof result.current.save>> | undefined;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome && !outcome.ok && outcome.errors).toEqual([
      { tab: "ABILITIES", field: "abilities.STR", message: "Enter a score from 1 to 20." },
    ]);
    expect(service.updateCharacter).not.toHaveBeenCalled();
  });

  it("create mode has no stored scores, so above 20 is rejected", async () => {
    const valid = buildValidDraft();
    const { result } = await renderLoaded(null);
    expect(result.current.originalAbilities).toBeNull();
    act(() => result.current.setDraft({ ...valid, abilities: { ...valid.abilities, STR: 24 } }));

    let outcome: Awaited<ReturnType<typeof result.current.save>> | undefined;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome?.ok).toBe(false);
    expect(service.createCharacter).not.toHaveBeenCalled();
  });

  it("save returns the server's field errors", async () => {
    const fieldErrors = [{ tab: "CLASS", field: "classes[0].classId", message: "Unknown class." }];
    vi.mocked(service.createCharacter).mockRejectedValue({
      isAxiosError: true,
      response: { status: 400, data: { message: "The character has 1 problem(s).", fieldErrors } },
    });
    const { result } = await renderLoaded(null);
    act(() => result.current.setDraft(buildValidDraft()));

    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome).toEqual({ ok: false, errors: fieldErrors, message: null });
    expect(result.current.dirty).toBe(true);
  });

  it("save returns the message of any other failure", async () => {
    vi.mocked(service.createCharacter).mockRejectedValue({
      isAxiosError: true,
      response: { status: 403, data: { message: "Not allowed." } },
    });
    const { result } = await renderLoaded(null);
    act(() => result.current.setDraft(buildValidDraft()));

    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome).toEqual({ ok: false, errors: [], message: "Not allowed." });
  });

  it("create mode has the feat context of a new native character", async () => {
    const { result } = await renderLoaded(null);

    expect(result.current.draft.feats).toEqual([]);
    expect(result.current.featContext).toEqual(buildFeatContext());
  });

  it("edit mode maps the feats and builds the feat context", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildFeatCatalog());
    const adjustments = [{ kind: "VALUE" as const, id: 3, target: "STRENGTH", value: -1 }];
    const data = buildImportedEditorData({
      storedProficiencies: { armor: ["MEDIUM_ARMOR"], weapons: ["SIMPLE"], tools: [] },
      importedSpellcasting: true,
      adjustments,
      unlinkedClassLevels: 3,
      manualScoreBonuses: { STR: 2 },
    });
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(data);
    const { result } = await renderLoaded(9);

    expect(result.current.draft.feats).toEqual([
      buildFeatDraft(FEATS.alert, null, [], PDF_FEATS.alert),
      buildFeatDraft(null, null, [], PDF_FEATS.unlinked),
    ]);
    expect(result.current.featContext).toEqual({
      imported: true,
      storedFeats: data.feats,
      storedProficiencies: { armor: ["MEDIUM_ARMOR"], weapons: ["SIMPLE"], tools: [] },
      importedSpellcasting: true,
      adjustments,
      unlinkedClassLevels: 3,
      manualScoreBonuses: { STR: 2 },
    });
    expect(result.current.loadNotices).toEqual([]);
  });

  it("edit mode defaults missing feat fields", async () => {
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
      feats: undefined as unknown as CharacterEditorData["feats"],
      storedProficiencies: undefined as unknown as CharacterEditorData["storedProficiencies"],
      importedSpellcasting: undefined as unknown as boolean,
      unlinkedClassLevels: undefined as unknown as number,
      manualScoreBonuses: undefined as unknown as CharacterEditorData["manualScoreBonuses"],
    }));
    const { result } = await renderLoaded(9);

    expect(result.current.draft.feats).toEqual([]);
    expect(result.current.featContext).toEqual(buildFeatContext());
  });

  it("edit mode trims the feats with the picks", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildFeatCatalog());
    const asiFeat = buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiFeat] });
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
      classes: [{ classId: 1, level: 3, subclassId: 11 }],
      picks: [asiFeat],
      feats: [{
        id: 80, featId: FEATS.alert, featName: "Alert", choiceFeatureId: FEATURES.asiFeatChoice, picks: [],
        unmetPrerequisites: [],
      }],
    }));
    const { result } = await renderLoaded(9);

    expect(result.current.draft.picks).toEqual([]);
    expect(result.current.draft.feats).toEqual([]);
    expect(result.current.loadNotices).toEqual([
      "Removed the picks of Ability Score Improvement: the choice is no longer available.",
      "Removed Alert: its choice is no longer available.",
    ]);
    expect(result.current.dirty).toBe(false);
  });

  it("save checks the feats with the feat context", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildFeatCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildImportedEditorData());
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);

    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });

    // Unattached PDF feats are valid on an imported character only.
    expect(outcome).toEqual({ ok: true, characterId: 9 });
  });

  // ---- B3a: the member spell list and spell picks ----

  // An imported Warlock 3 (High Elf) with spell picks on the class and the
  // species side, and an unattached Magic Initiate (Cleric) with its spell
  // picks.
  function spellEditorData(overrides: Partial<CharacterEditorData> = {}): CharacterEditorData {
    return buildEditorData({
      imported: true,
      classes: [{ classId: SPELL_CLASSES.warlock, level: 3, subclassId: null }],
      speciesId: HIGH_ELF,
      picks: [
        buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.detectMagic),
        buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.tome] }),
        buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.fireBolt, SPELLS.guidance),
        buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.fireBolt),
      ],
      feats: [{
        id: 80, featId: FEATS.magicInitiate, featName: "Magic Initiate", choiceFeatureId: null, unmetPrerequisites: [],
        picks: [
          buildPick(FEAT_PARTS.spellList, { optionIds: [FEAT_PARTS.clericList] }),
          buildSpellPick(FEAT_PARTS.clericCantrips, SPELLS.guidance, SPELLS.frostBolt),
          buildSpellPick(FEAT_PARTS.clericSpell, SPELLS.detectMagic),
        ],
      }],
      ...overrides,
    });
  }

  it("loads the member spell list with the catalogue", async () => {
    const { result } = await renderLoaded(null);

    expect(service.getCatalogSpells).toHaveBeenCalledWith(7, 5);
    expect(result.current.spells).toEqual(buildSpells());
  });

  it("a failed spell-list load leaves the spells null and the editor usable", async () => {
    const logged = vi.spyOn(console, "error").mockImplementation(() => {});
    vi.mocked(service.getCatalogSpells).mockRejectedValue(new Error("down"));
    const { result } = await renderLoaded(null);

    expect(result.current.spells).toBeNull();
    expect(result.current.loadError).toBeNull();
    expect(result.current.catalog).toEqual(buildCatalog());
    expect(logged).toHaveBeenCalledTimes(1);
    logged.mockRestore();
  });

  it("edit mode maps the spell picks of the character and of its feats", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildSpellCatalog());
    const data = spellEditorData();
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(data);
    const { result } = await renderLoaded(9);

    expect(result.current.draft.picks).toEqual(data.picks);
    expect(result.current.draft.feats).toEqual([buildFeatDraft(FEATS.magicInitiate, null, data.feats[0].picks, 80)]);
    expect(result.current.loadNotices).toEqual([]);
  });

  it("edit mode defaults a pick without spell ids", async () => {
    const withoutSpells = { featureId: FEATURES.fightingStyle, optionIds: [FEATURES.defense], values: [], skillIds: [], abilities: [] };
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
      picks: [withoutSpells as unknown as PickDraft],
    }));
    const { result } = await renderLoaded(9);

    expect(result.current.draft.picks).toEqual([buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] })]);
    expect(result.current.draft.picks[0].spellIds).toEqual([]);
  });

  // The server replaces the stored picks with the sent ones: an entry sent
  // without its spellIds would delete the stored spell picks.
  it("save sends the stored spell picks of choices the player did not touch", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildSpellCatalog());
    const data = spellEditorData();
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(data);
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);
    act(() => result.current.setDraft({ name: "Renamed" }));

    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome).toEqual({ ok: true, characterId: 9 });
    const sent = vi.mocked(service.updateCharacter).mock.calls[0][3];
    expect(sent.name).toBe("Renamed");
    expect(sent.picks).toEqual(data.picks);
    expect(sent.feats).toEqual([buildFeatDraft(FEATS.magicInitiate, null, data.feats[0].picks, 80)]);
    expect(sent.picks.map((pick) => pick.spellIds)).toEqual([
      [SPELLS.detectMagic], [], [SPELLS.fireBolt, SPELLS.guidance], [SPELLS.fireBolt],
    ]);
    expect(sent.feats[0].picks.map((pick) => pick.spellIds)).toEqual([
      [], [SPELLS.guidance, SPELLS.frostBolt], [SPELLS.detectMagic],
    ]);
  });

  // S15 / P7: the editor trims a stored spell pick that no longer fits its
  // choice (the import and the DM's edit guard don't check the two filters).
  it("edit mode trims stored spell picks that no longer fit, without becoming dirty", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildSpellCatalog());
    const data = spellEditorData();
    data.picks[0] = buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.magicMissile, SPELLS.detectMagic);
    data.feats[0].picks[2] = buildSpellPick(FEAT_PARTS.clericSpell, SPELLS.magicMissile);
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(data);
    const { result } = await renderLoaded(9);

    expect(result.current.draft.picks[0]).toEqual(buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.detectMagic));
    expect(result.current.draft.feats[0].picks).toEqual(data.feats[0].picks.slice(0, 2));
    expect(result.current.loadNotices).toEqual([
      "Removed Magic Missile from Book of Ancient Secrets: no longer allowed.",
      "Removed Magic Missile from Magic Initiate — 1st-level Spell: no longer allowed.",
    ]);
    expect(result.current.dirty).toBe(false);
  });

  it("without the spell list the stored spell picks are kept and sent as they are", async () => {
    const logged = vi.spyOn(console, "error").mockImplementation(() => {});
    vi.mocked(service.getCatalogSpells).mockRejectedValue(new Error("down"));
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildSpellCatalog());
    const data = spellEditorData();
    data.picks[0] = buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.magicMissile, SPELLS.detectMagic);
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(data);
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);

    expect(result.current.draft.picks).toEqual(data.picks);
    expect(result.current.loadNotices).toEqual([]);
    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome).toEqual({ ok: true, characterId: 9 });
    expect(vi.mocked(service.updateCharacter).mock.calls[0][3].picks).toEqual(data.picks);
    logged.mockRestore();
  });

  it("save checks the spell picks against the member spell list", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildSpellCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(spellEditorData());
    const { result } = await renderLoaded(9);
    act(() => result.current.setDraft((d) => ({
      ...d, picks: [...d.picks.slice(0, 3), buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.guidance)],
    })));

    let outcome: Awaited<ReturnType<typeof result.current.save>> | undefined;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome && !outcome.ok && outcome.errors).toEqual([
      { tab: "SPECIES", field: `picks[${SPELL_CHOICES.highElfCantrip}]`, message: "Not an allowed pick." },
    ]);
    expect(service.updateCharacter).not.toHaveBeenCalled();
  });

  // ---- class spells (character creation B3b) --------------------------------

  // A Fighter 3 (Champion, no spell block) / Wizard 1 whose stored Wizard
  // spells break every rule: Guidance is off the list, Eyebite too high, the
  // foreign spell is not in the campaign's list, and with Int 8 the Wizard
  // prepares one spell.
  const STORED_WIZARD_SPELLS = [SPELLS.fireBolt, SPELLS.guidance, SPELLS.magicMissile, SPELLS.eyebite, SPELLS.foreign];

  function casterEditorData(overrides: Partial<CharacterEditorData> = {}): CharacterEditorData {
    return buildEditorData({
      classes: [
        { classId: 1, level: 3, subclassId: 11, spellIds: [] },
        { classId: SPELL_CLASSES.wizard, level: 1, subclassId: null, spellIds: STORED_WIZARD_SPELLS },
      ],
      spellcastingAbilities: { [SPELL_CLASSES.wizard]: "CHA" },
      spellsChosenElsewhere: { [SPELLS.detectMagic]: "" },
      ...overrides,
    });
  }

  async function savedBody(result: { current: ReturnType<typeof useCharacterDraft> }) {
    let outcome: unknown;
    await act(async () => {
      outcome = await result.current.save();
    });
    expect(outcome).toEqual({ ok: true, characterId: 9 });
    return vi.mocked(service.updateCharacter).mock.calls[0][3];
  }

  it("loadsBaselineAndAbilities", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCastingCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(casterEditorData());
    const { result } = await renderLoaded(9);

    expect(result.current.spellContext).toEqual({
      baseline: { 1: [], [SPELL_CLASSES.wizard]: STORED_WIZARD_SPELLS },
      abilities: { [SPELL_CLASSES.wizard]: "CHA" },
      subclassIds: { 1: 11, [SPELL_CLASSES.wizard]: null },
      chosenElsewhere: { [SPELLS.detectMagic]: "" },
    });
    expect(result.current.draft.classes.map((c) => c.spellIds)).toEqual([[], STORED_WIZARD_SPELLS]);
    // Stored spells are never trimmed, whatever rule they break.
    expect(result.current.loadNotices).toEqual([]);
    expect(result.current.dirty).toBe(false);
  });

  it("create mode and older editor data have an empty spell context", async () => {
    const created = await renderLoaded(null);
    expect(created.result.current.spellContext).toEqual({
      baseline: {}, abilities: {}, subclassIds: {}, chosenElsewhere: {},
    });

    const old = buildEditorData() as Partial<CharacterEditorData>;
    delete old.spellcastingAbilities;
    delete old.spellsChosenElsewhere;
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(old as CharacterEditorData);
    const { result } = await renderLoaded(9);
    expect(result.current.spellContext).toEqual({
      baseline: { 1: [] }, abilities: {}, subclassIds: { 1: 11 }, chosenElsewhere: {},
    });
  });

  it("saveSendsSpellIdsForBlocksOnly", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCastingCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(casterEditorData());
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);
    // A second casting entry would need another class; the Commoner joins without spells.
    act(() => result.current.setDraft((d) => ({
      ...d, classes: [...d.classes, { classId: 3, level: 1, subclassId: null, spellIds: [SPELLS.fireBolt] }],
    })));

    const body = await savedBody(result);
    // The Fighter and the Commoner have no block: no key, so the server leaves them alone.
    expect(body.classes[0]).toEqual({ classId: 1, level: 3, subclassId: 11 });
    expect("spellIds" in body.classes[0]).toBe(false);
    expect("spellIds" in body.classes[2]).toBe(false);
    expect(body.classes[1]).toEqual({
      classId: SPELL_CLASSES.wizard, level: 1, subclassId: null, spellIds: STORED_WIZARD_SPELLS,
    });
    expect(body.spellPicks).toBe(true);
  });

  it("save sends an empty list for a new casting entry without spells", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCastingCatalog());
    vi.mocked(service.createCharacter).mockResolvedValue(buildCharacterDTO({ id: 42 }));
    const { result } = await renderLoaded(null);
    act(() => result.current.setDraft(buildValidDraft({
      classes: [{ classId: SPELL_CLASSES.wizard, level: 1, subclassId: null }],
    })));

    await act(async () => {
      await result.current.save();
    });

    expect(vi.mocked(service.createCharacter).mock.calls[0][2].classes).toEqual([
      { classId: SPELL_CLASSES.wizard, level: 1, subclassId: null, spellIds: [] },
    ]);
  });

  it("saveBodyKeepsStoredSpellsUntouched", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCastingCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(casterEditorData());
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);
    act(() => result.current.setDraft({ name: "Renamed" }));

    const body = await savedBody(result);
    expect(body.name).toBe("Renamed");
    expect(body.classes).toEqual([
      { classId: 1, level: 3, subclassId: 11 },
      { classId: SPELL_CLASSES.wizard, level: 1, subclassId: null, spellIds: STORED_WIZARD_SPELLS },
    ]);
  });

  it("a class removed and added again in one session keeps its stored spells", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCastingCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(casterEditorData());
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);
    act(() => result.current.setDraft((d) => ({
      ...d, classes: d.classes.filter((c) => c.classId !== SPELL_CLASSES.wizard),
    })));
    // The Class tab adds an entry without a spell list.
    act(() => result.current.setDraft((d) => ({
      ...d, classes: [...d.classes, { classId: SPELL_CLASSES.wizard, level: 1, subclassId: null }],
    })));
    expect(result.current.draft.classes[1].spellIds).toBeUndefined();

    const body = await savedBody(result);
    expect(body.classes[1]).toEqual({
      classId: SPELL_CLASSES.wizard, level: 1, subclassId: null, spellIds: STORED_WIZARD_SPELLS,
    });
  });

  it("the save's spell blocks count the player's own score bonuses", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCastingCatalog());
    // Int 8 prepares 1 spell at level 1; the manual +4 allows the second new one.
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(casterEditorData({
      classes: [{ classId: SPELL_CLASSES.wizard, level: 1, subclassId: null, spellIds: [] }],
      spellcastingAbilities: {},
      spellsChosenElsewhere: {},
      manualScoreBonuses: { INT: 4 },
    }));
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);
    act(() => result.current.setDraft((d) => ({
      ...d, classes: [{ ...d.classes[0], spellIds: [SPELLS.detectMagic, SPELLS.magicMissile] }],
    })));

    expect((await savedBody(result)).classes[0].spellIds).toEqual([SPELLS.detectMagic, SPELLS.magicMissile]);
  });

  it("without the spell list the stored class spells are sent as they are", async () => {
    const logged = vi.spyOn(console, "error").mockImplementation(() => {});
    vi.mocked(service.getCatalogSpells).mockRejectedValue(new Error("down"));
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCastingCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(casterEditorData());
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    const { result } = await renderLoaded(9);

    expect(result.current.spells).toBeNull();
    expect((await savedBody(result)).classes[1].spellIds).toEqual(STORED_WIZARD_SPELLS);
    logged.mockRestore();
  });

  it("save checks a new class spell with the spell context", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCastingCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(casterEditorData());
    const { result } = await renderLoaded(9);
    // Detect Magic is on the Wizard's list, but chosen without a class already.
    act(() => result.current.setDraft((d) => ({
      ...d,
      classes: d.classes.map((c) => (c.classId === SPELL_CLASSES.wizard
        ? { ...c, spellIds: [...(c.spellIds ?? []), SPELLS.detectMagic] }
        : c)),
    })));

    let outcome: Awaited<ReturnType<typeof result.current.save>> | undefined;
    await act(async () => {
      outcome = await result.current.save();
    });

    expect(outcome && !outcome.ok && outcome.errors).toEqual([{
      tab: "SPELLS", field: `classes[1].spells[${SPELLS.detectMagic}]`, message: "Already chosen without a class.",
    }]);
    expect(service.updateCharacter).not.toHaveBeenCalled();
  });

  it("removeAdjustment calls the service and replaces the list", async () => {
    const row = { kind: "VALUE" as const, id: 3, target: "ARMOR_CLASS", value: 11 };
    const other = { kind: "SKILL" as const, id: 3, target: "Stealth", value: 2 };
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({ adjustments: [row, other] }));
    vi.mocked(service.deleteImportAdjustment).mockResolvedValue(buildEditorData({ adjustments: [other] }));
    const { result } = await renderLoaded(9);

    await act(async () => {
      await result.current.removeAdjustment(row);
    });

    expect(service.deleteImportAdjustment).toHaveBeenCalledWith(7, 9, 5, "VALUE", 3);
    expect(result.current.adjustments).toEqual([other]);
    expect(result.current.dirty).toBe(false);
  });
});
