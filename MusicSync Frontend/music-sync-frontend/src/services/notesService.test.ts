import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import {
  getNotesTree,
  createNotePage,
  updateNotePage,
  moveNotePage,
  setNotePageVisibility,
  deleteNotePage,
  uploadNotePageImage,
  getErrorMessage,
} from "./notesService";

vi.mock("@/services/authService", () => ({
  api: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
  },
}));

const mockedApi = vi.mocked(api, true);

beforeEach(() => {
  vi.clearAllMocks();
});

describe("notesService", () => {
  it("getNotesTree fetches the tree for a scope", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });
    const result = await getNotesTree(7, 5, "personal");
    expect(mockedApi.get).toHaveBeenCalledWith("/7/notes", {
      params: { userId: 5, scope: "personal" },
    });
    expect(result).toEqual([]);
  });

  it("createNotePage posts title and parent", async () => {
    const page = { id: 1 };
    mockedApi.post.mockResolvedValue({ data: page });
    const result = await createNotePage(7, 5, {
      title: "New Page",
      parentPageId: null,
    });
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/notes",
      { title: "New Page", parentPageId: null },
      { params: { userId: 5 } },
    );
    expect(result).toBe(page);
  });

  it("updateNotePage puts to the page's URL", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    await updateNotePage(7, 5, 20, { title: "Renamed", content: null });
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/notes/20",
      { title: "Renamed", content: null },
      { params: { userId: 5 } },
    );
  });

  it("moveNotePage puts to the move URL", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    await moveNotePage(7, 5, 20, { newParentPageId: 9, newPosition: 2 });
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/notes/20/move",
      { newParentPageId: 9, newPosition: 2 },
      { params: { userId: 5 } },
    );
  });

  it("setNotePageVisibility puts to the visibility URL", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    await setNotePageVisibility(7, 5, 20, { visibility: "PUBLIC" });
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/notes/20/visibility",
      { visibility: "PUBLIC" },
      { params: { userId: 5 } },
    );
  });

  it("deleteNotePage deletes the page's URL", async () => {
    mockedApi.delete.mockResolvedValue({ data: undefined });
    await deleteNotePage(7, 5, 20);
    expect(mockedApi.delete).toHaveBeenCalledWith("/7/notes/20", {
      params: { userId: 5 },
    });
  });

  it("uploadNotePageImage posts multipart form data to the page's images URL", async () => {
    const file = new File(["fake-bytes"], "screenshot.png", { type: "image/png" });
    mockedApi.post.mockResolvedValue({ data: { url: "https://cdn.test/notes-images/abc.png" } });

    const result = await uploadNotePageImage(7, 5, 20, file);

    expect(mockedApi.post).toHaveBeenCalledTimes(1);
    const [url, formData, config] = mockedApi.post.mock.calls[0];
    expect(url).toBe("/7/notes/20/images");
    expect(formData).toBeInstanceOf(FormData);
    expect((formData as FormData).get("file")).toBe(file);
    expect(config).toEqual({
      params: { userId: 5 },
      headers: { "Content-Type": undefined },
    });
    expect(result).toEqual({ url: "https://cdn.test/notes-images/abc.png" });
  });

  it("getErrorMessage extracts the BE message from a 409 response", () => {
    const err = {
      isAxiosError: true,
      response: { data: { message: "Parent must be public first." } },
    };
    expect(getErrorMessage(err, "fallback")).toBe(
      "Parent must be public first.",
    );
  });

  it("getErrorMessage falls back for a non-axios error", () => {
    expect(getErrorMessage(new Error("boom"), "fallback")).toBe("fallback");
  });
});
