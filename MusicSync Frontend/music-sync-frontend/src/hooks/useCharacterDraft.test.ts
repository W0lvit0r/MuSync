import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useCharacterDraft } from "./useCharacterDraft";
import * as service from "@/services/characterSheetService";
import { loadAuthData } from "@/utils/storage";
import { emptyDraft } from "@/pages/CharacterEditor/validateDraft";
import {
  buildCatalog, buildEditorData, buildFeatCatalog, buildFeatContext, buildFeatDraft, buildImportedEditorData, buildPick,
  buildPickCatalog, buildValidDraft, FEATS, FEATURES, PDF_FEATS,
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
  };
});
vi.mock("@/utils/storage");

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

    expect(service.createCharacter).toHaveBeenCalledWith(7, 5, buildValidDraft());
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

    expect(service.updateCharacter).toHaveBeenCalledWith(7, 9, 5, buildValidDraft());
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
    expect(service.updateCharacter).toHaveBeenCalledWith(7, 9, 5, { ...valid, abilities: { ...valid.abilities, STR: 24 } });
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
