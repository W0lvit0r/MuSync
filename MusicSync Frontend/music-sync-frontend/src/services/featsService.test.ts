import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import { createFeat, deleteFeat, getFeat, getFeats, updateFeat } from "./featsService";
import { FeatRequestDTO } from "@/types/FeatsTypes";

vi.mock("@/services/authService", () => ({
  api: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
}));

const mockedApi = vi.mocked(api, true);

beforeEach(() => {
  vi.clearAllMocks();
});

const REQUEST: FeatRequestDTO = {
  name: "Tough (Nox)",
  description: null,
  repeatable: false,
  prerequisites: [],
};

describe("featsService", () => {
  it("reads the list and one feat as the DM", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });
    await getFeats(7, 5);
    await getFeat(7, 5, 3);
    expect(mockedApi.get).toHaveBeenCalledWith("/7/feats", { params: { userId: 5 } });
    expect(mockedApi.get).toHaveBeenCalledWith("/7/feats/3", { params: { userId: 5 } });
  });

  it("creates, updates and deletes a feat", async () => {
    mockedApi.post.mockResolvedValue({ data: { id: 3 } });
    mockedApi.put.mockResolvedValue({ data: { id: 3 } });
    mockedApi.delete.mockResolvedValue({ data: undefined });
    await createFeat(7, 5, REQUEST);
    await updateFeat(7, 5, 3, REQUEST);
    await deleteFeat(7, 5, 3);
    expect(mockedApi.post).toHaveBeenCalledWith("/7/feats", REQUEST, { params: { userId: 5 } });
    expect(mockedApi.put).toHaveBeenCalledWith("/7/feats/3", REQUEST, { params: { userId: 5 } });
    expect(mockedApi.delete).toHaveBeenCalledWith("/7/feats/3", { params: { userId: 5 } });
  });
});
