import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useSpeciesEntries } from "./useSpeciesEntries";
import * as speciesService from "@/services/speciesService";
import { loadAuthData } from "@/utils/storage";

vi.mock("@/services/speciesService");
vi.mock("@/utils/storage");

const ENTRY = {
  characterId: 3,
  characterName: "Pip",
  species: "Lightfoot Halfling",
  speciesId: null,
  linkedSpeciesName: null,
  speciesSpellcastingAbility: null,
};

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "dm", jwt: "token" });
});

describe("useSpeciesEntries", () => {
  it("loads the entries and replaces one after assigning", async () => {
    vi.mocked(speciesService.getSpeciesEntries).mockResolvedValue([ENTRY]);
    vi.mocked(speciesService.assignSpecies).mockResolvedValue({
      ...ENTRY, speciesId: 2, linkedSpeciesName: "Lightfoot (Nox)", speciesSpellcastingAbility: "CHA",
    });

    const { result } = renderHook(() => useSpeciesEntries(7));
    await waitFor(() => expect(result.current.loading).toBe(false));
    await act(() => result.current.assign(3, 2));

    expect(speciesService.assignSpecies).toHaveBeenCalledWith(7, 5, 3, 2);
    expect(result.current.entries[0].linkedSpeciesName).toBe("Lightfoot (Nox)");
  });
});
