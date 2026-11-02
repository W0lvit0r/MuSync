import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import {
  createBackground,
  deleteBackground,
  getBackground,
  getBackgrounds,
  updateBackground,
} from "./backgroundsService";
import { BackgroundRequestDTO } from "@/types/BackgroundsTypes";

vi.mock("@/services/authService", () => ({
  api: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
}));

const mockedApi = vi.mocked(api, true);

beforeEach(() => {
  vi.clearAllMocks();
});

const REQUEST: BackgroundRequestDTO = {
  name: "Soldier (Nox)",
  description: null,
  gold: 10,
  equipment: [{ quantity: 1, label: null, itemIds: [8] }],
};

describe("backgroundsService", () => {
  it("reads the list and one background as the DM", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });
    await getBackgrounds(7, 5);
    await getBackground(7, 5, 3);
    expect(mockedApi.get).toHaveBeenCalledWith("/7/backgrounds", { params: { userId: 5 } });
    expect(mockedApi.get).toHaveBeenCalledWith("/7/backgrounds/3", { params: { userId: 5 } });
  });

  it("creates, updates and deletes a background", async () => {
    mockedApi.post.mockResolvedValue({ data: { id: 3 } });
    mockedApi.put.mockResolvedValue({ data: { id: 3 } });
    mockedApi.delete.mockResolvedValue({ data: undefined });
    await createBackground(7, 5, REQUEST);
    await updateBackground(7, 5, 3, REQUEST);
    await deleteBackground(7, 5, 3);
    expect(mockedApi.post).toHaveBeenCalledWith("/7/backgrounds", REQUEST, { params: { userId: 5 } });
    expect(mockedApi.put).toHaveBeenCalledWith("/7/backgrounds/3", REQUEST, { params: { userId: 5 } });
    expect(mockedApi.delete).toHaveBeenCalledWith("/7/backgrounds/3", { params: { userId: 5 } });
  });
});
