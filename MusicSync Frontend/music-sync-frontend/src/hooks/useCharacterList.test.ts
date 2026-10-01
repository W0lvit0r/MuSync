import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useCharacterList } from "./useCharacterList";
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

describe("useCharacterList", () => {
  it("loads all of the current user's characters", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([
      character({ id: 1 }),
      character({ id: 2 }),
    ]);
    const { result } = renderHook(() => useCharacterList(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(characterSheetService.getCharacters).toHaveBeenCalledWith(7, 5);
    expect(result.current.characters.map((c) => c.id)).toEqual([1, 2]);
    expect(result.current.userId).toBe(5);
    expect(result.current.error).toBeNull();
  });

  it("sets an error when the fetch fails", async () => {
    vi.mocked(characterSheetService.getCharacters).mockRejectedValue(
      new Error("network down"),
    );
    const { result } = renderHook(() => useCharacterList(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(result.current.error).toBe("Failed to load characters.");
  });

  it("importCharacter appends the result and returns it", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([
      character({ id: 1 }),
    ]);
    const imported = character({ id: 9, name: "Ivy" });
    vi.mocked(characterSheetService.importCharacter).mockResolvedValue(
      imported,
    );
    const { result } = renderHook(() => useCharacterList(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    const file = new File(["x"], "ivy.pdf", { type: "application/pdf" });
    let returned: unknown;
    await act(async () => {
      returned = await result.current.importCharacter(file);
    });

    expect(characterSheetService.importCharacter).toHaveBeenCalledWith(
      7,
      5,
      file,
    );
    expect(returned).toBe(imported);
    expect(result.current.characters.map((c) => c.id)).toEqual([1, 9]);
    expect(result.current.importing).toBe(false);
    expect(result.current.importError).toBeNull();
  });

  it("importCharacter sets importError on failure and returns null", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([]);
    vi.mocked(characterSheetService.importCharacter).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "The PDF couldn't be read." } },
    });
    const { result } = renderHook(() => useCharacterList(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    const file = new File(["x"], "bad.pdf", { type: "application/pdf" });
    let returned: unknown = "unset";
    await act(async () => {
      returned = await result.current.importCharacter(file);
    });

    expect(returned).toBeNull();
    expect(result.current.importError).toBe("The PDF couldn't be read.");
    expect(result.current.characters).toEqual([]);
  });
});
