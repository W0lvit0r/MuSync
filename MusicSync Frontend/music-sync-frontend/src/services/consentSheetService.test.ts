import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import {
  getConsentItems,
  createConsentItem,
  renameConsentItem,
  deleteConsentItem,
  getErrorMessage,
} from "./consentSheetService";

vi.mock("@/services/authService", () => ({
  api: {
    get: vi.fn(),
    post: vi.fn(),
    patch: vi.fn(),
    delete: vi.fn(),
  },
}));

const mockedApi = vi.mocked(api, true);

beforeEach(() => {
  vi.clearAllMocks();
});

describe("consentSheetService item endpoints", () => {
  it("getConsentItems fetches the campaign blueprint", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });

    const result = await getConsentItems(7, 9);

    expect(mockedApi.get).toHaveBeenCalledWith("/7/consent-items", {
      params: { userId: 9 },
    });
    expect(result).toEqual([]);
  });

  it("createConsentItem posts the name and description", async () => {
    const created = { id: 12, name: "Clowns", description: null, ordering: 9 };
    mockedApi.post.mockResolvedValue({ data: created });

    const result = await createConsentItem(7, 9, { name: "Clowns" });

    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/consent-items",
      { name: "Clowns" },
      { params: { userId: 9 } },
    );
    expect(result).toEqual(created);
  });

  it("renameConsentItem patches the single item", async () => {
    const renamed = { id: 12, name: "Gore", description: null, ordering: 9 };
    mockedApi.patch.mockResolvedValue({ data: renamed });

    const result = await renameConsentItem(7, 9, 12, { name: "Gore" });

    expect(mockedApi.patch).toHaveBeenCalledWith(
      "/7/consent-items/12",
      { name: "Gore" },
      { params: { userId: 9 } },
    );
    expect(result).toEqual(renamed);
  });

  it("deleteConsentItem deletes the single item", async () => {
    mockedApi.delete.mockResolvedValue({ data: undefined });

    await deleteConsentItem(7, 9, 12);

    expect(mockedApi.delete).toHaveBeenCalledWith("/7/consent-items/12", {
      params: { userId: 9 },
    });
  });
});

describe("getErrorMessage", () => {
  it("returns the server's message for an axios error that carries one", () => {
    const err = {
      isAxiosError: true,
      response: { status: 409, data: { message: "already exists" } },
    };

    expect(getErrorMessage(err, "fallback")).toBe("already exists");
  });

  it("returns the fallback for a non-axios error", () => {
    expect(getErrorMessage(new Error("boom"), "fallback")).toBe("fallback");
  });

  it("returns the fallback when the axios error has no message field", () => {
    const err = { isAxiosError: true, response: { status: 500, data: {} } };

    expect(getErrorMessage(err, "fallback")).toBe("fallback");
  });
});
