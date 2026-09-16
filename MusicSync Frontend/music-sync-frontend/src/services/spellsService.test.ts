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
  it("getSpells fetches global + campaign homebrew spells for a member", async () => {
    const spells = [{ id: 42, campaignId: null, name: "Fireball", level: 3 }];
    mockedApi.get.mockResolvedValue({ data: spells });
    const result = await getSpells(7, 5);
    expect(mockedApi.get).toHaveBeenCalledWith("/7/spells", {
      params: { userId: 5 },
    });
    expect(result).toBe(spells);
  });

  it("getSpells passes the optional name filter", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });
    await getSpells(7, 5, "fire");
    expect(mockedApi.get).toHaveBeenCalledWith("/7/spells", {
      params: { userId: 5, name: "fire" },
    });
  });
});
