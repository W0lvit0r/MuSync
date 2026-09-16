import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import { getSpells } from "./spellsService";

vi.mock("@/services/authService", () => ({
  api: {
    get: vi.fn(),
  },
}));

const mockedApi = vi.mocked(api, true);

beforeEach(() => {
  vi.clearAllMocks();
});

describe("spellsService", () => {
  it("getSpells fetches every global + campaign homebrew spell from the unpaged summary", async () => {
    const spells = [{ id: 42, campaignId: null, name: "Fireball", level: 3 }];
    mockedApi.get.mockResolvedValue({ data: spells });
    const result = await getSpells(7, 5);
    expect(mockedApi.get).toHaveBeenCalledWith("/7/spells/summary", {
      params: { userId: 5 },
    });
    expect(result).toBe(spells);
  });
});
