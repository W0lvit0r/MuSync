import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useCharacterSheetData } from "./useCharacterSheetData";
import * as characterSheetService from "@/services/characterSheetService";
import { loadAuthData } from "@/utils/storage";
import { buildCharacterDTO as character } from "@/test/characterSheetFixtures";

vi.mock("@/services/characterSheetService", async (importOriginal) => {
  const actual =
    await importOriginal<typeof import("@/services/characterSheetService")>();
  return {
    ...actual,
    getCharacters: vi.fn(),
    importCharacter: vi.fn(),
  };
});
vi.mock("@/utils/storage");

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({
    id: 5,
    username: "player",
    jwt: "token",
  });
});

describe("useCharacterSheetData", () => {
  it("loads the current user's first character on mount", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([
      character({ id: 1 }),
    ]);
    const { result } = renderHook(() => useCharacterSheetData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(characterSheetService.getCharacters).toHaveBeenCalledWith(7, 5);
    expect(result.current.character?.id).toBe(1);
    expect(result.current.error).toBeNull();
  });

  it("sets character to null when the player has none yet", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([]);
    const { result } = renderHook(() => useCharacterSheetData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(result.current.character).toBeNull();
  });

  it("sets an error when the fetch fails", async () => {
    vi.mocked(characterSheetService.getCharacters).mockRejectedValue(
      new Error("network down"),
    );
    const { result } = renderHook(() => useCharacterSheetData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(result.current.error).toBe("Failed to load character.");
  });

  it("importCharacter sets character from the import response on success", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([]);
    const imported = character({ id: 9, name: "Ivy" });
    vi.mocked(characterSheetService.importCharacter).mockResolvedValue(
      imported,
    );
    const { result } = renderHook(() => useCharacterSheetData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    const file = new File(["fake-bytes"], "ivy.pdf", {
      type: "application/pdf",
    });
    await act(async () => result.current.importCharacter(file));

    expect(characterSheetService.importCharacter).toHaveBeenCalledWith(
      7,
      5,
      file,
    );
    expect(result.current.character?.id).toBe(9);
    expect(result.current.importing).toBe(false);
    expect(result.current.importError).toBeNull();
  });

  it("exposes the authenticated user's id", async () => {
    const { result } = renderHook(() => useCharacterSheetData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.userId).toBe(5);
  });

  it("importCharacter sets importError on failure and leaves character untouched", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([]);
    vi.mocked(characterSheetService.importCharacter).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "The PDF couldn't be read." } },
    });
    const { result } = renderHook(() => useCharacterSheetData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    const file = new File(["fake-bytes"], "bad.pdf", {
      type: "application/pdf",
    });
    await act(async () => result.current.importCharacter(file));

    expect(result.current.importError).toBe("The PDF couldn't be read.");
    expect(result.current.character).toBeNull();
    expect(result.current.importing).toBe(false);
  });
});
