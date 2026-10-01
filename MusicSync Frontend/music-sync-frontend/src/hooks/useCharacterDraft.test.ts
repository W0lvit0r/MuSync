import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useCharacterDraft } from "./useCharacterDraft";
import * as service from "@/services/characterSheetService";
import { loadAuthData } from "@/utils/storage";
import { emptyDraft } from "@/pages/CharacterEditor/validateDraft";
import { buildCatalog, buildEditorData, buildValidDraft } from "@/test/characterEditorFixtures";
import { buildCharacterDTO } from "@/test/characterSheetFixtures";
import type { CharacterEditorData } from "@/types/CharacterEditorTypes";

vi.mock("@/services/characterSheetService", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/services/characterSheetService")>();
  return {
    ...actual,
    getCharacterCatalog: vi.fn(),
    createCharacter: vi.fn(),
    getCharacterForEdit: vi.fn(),
    updateCharacter: vi.fn(),
    deleteImportAdjustment: vi.fn(),
  };
});
vi.mock("@/utils/storage");

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "player", jwt: "token" });
  vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCatalog());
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
