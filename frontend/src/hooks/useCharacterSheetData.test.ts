import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor } from "@testing-library/react";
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
  it("loads the character with the requested id", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([
      character({ id: 1 }),
      character({ id: 2, name: "Second" }),
    ]);
    const { result } = renderHook(() => useCharacterSheetData(7, 2));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(characterSheetService.getCharacters).toHaveBeenCalledWith(7, 5);
    expect(result.current.character?.id).toBe(2);
    expect(result.current.error).toBeNull();
  });

  it("reports Character not found. for an unknown id", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([
      character({ id: 1 }),
    ]);
    const { result } = renderHook(() => useCharacterSheetData(7, 99));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(result.current.character).toBeNull();
    expect(result.current.error).toBe("Character not found.");
  });

  it("sets an error when the fetch fails", async () => {
    vi.mocked(characterSheetService.getCharacters).mockRejectedValue(
      new Error("network down"),
    );
    const { result } = renderHook(() => useCharacterSheetData(7, 1));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(result.current.error).toBe("Failed to load character.");
  });

  it("exposes the authenticated user's id", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([]);
    const { result } = renderHook(() => useCharacterSheetData(7, 1));

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.userId).toBe(5);
  });
});
