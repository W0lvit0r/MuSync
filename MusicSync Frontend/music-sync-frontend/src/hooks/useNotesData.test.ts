import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useNotesData } from "./useNotesData";
import * as notesService from "@/services/notesService";
import { loadAuthData } from "@/utils/storage";
import { NotePageDTO } from "@/types/NotesTypes";

// Partial mock: keep the real getErrorMessage (pure, no network) so
// 409-message extraction is genuinely exercised; only the network calls
// are replaced with controllable mocks.
vi.mock("@/services/notesService", async (importOriginal) => {
  const actual =
    await importOriginal<typeof import("@/services/notesService")>();
  return {
    ...actual,
    getNotesTree: vi.fn(),
    createNotePage: vi.fn(),
    updateNotePage: vi.fn(),
    moveNotePage: vi.fn(),
    setNotePageVisibility: vi.fn(),
    deleteNotePage: vi.fn(),
    uploadNotePageImage: vi.fn(),
  };
});
vi.mock("@/utils/storage");

function page(overrides: Partial<NotePageDTO>): NotePageDTO {
  return {
    id: 1,
    ownerId: 5,
    title: "Untitled",
    content: "",
    parentPageId: null,
    position: 0,
    visibility: "PRIVATE",
    children: [],
    ...overrides,
  };
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({
    id: 5,
    username: "dm",
    jwt: "token",
  });
});

describe("useNotesData", () => {
  it("loads the personal tree for the current user on mount", async () => {
    vi.mocked(notesService.getNotesTree).mockResolvedValue([page({ id: 1 })]);
    const { result } = renderHook(() => useNotesData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(notesService.getNotesTree).toHaveBeenCalledWith(7, 5, "personal");
    expect(result.current.tree).toHaveLength(1);
    expect(result.current.currentUserId).toBe(5);
  });

  it("re-fetches when the scope changes and clears the selection", async () => {
    vi.mocked(notesService.getNotesTree).mockResolvedValue([page({ id: 1 })]);
    const { result } = renderHook(() => useNotesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    act(() => result.current.selectPage(1));
    expect(result.current.selectedPageId).toBe(1);

    act(() => result.current.setScope("party"));
    await waitFor(() =>
      expect(notesService.getNotesTree).toHaveBeenLastCalledWith(
        7,
        5,
        "party",
      ),
    );
    expect(result.current.selectedPageId).toBeNull();
  });

  it("createPage appends a new top-level page and selects it", async () => {
    vi.mocked(notesService.getNotesTree).mockResolvedValue([]);
    const created = page({ id: 9, title: "New Page" });
    vi.mocked(notesService.createNotePage).mockResolvedValue(created);
    const { result } = renderHook(() => useNotesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.createPage());

    expect(notesService.createNotePage).toHaveBeenCalledWith(7, 5, {
      title: "New Page",
      parentPageId: null,
    });
    expect(result.current.tree).toHaveLength(1);
    expect(result.current.selectedPageId).toBe(9);
  });

  it("updatePage patches title/content in place without a re-fetch", async () => {
    vi.mocked(notesService.getNotesTree).mockResolvedValue([page({ id: 1 })]);
    vi.mocked(notesService.updateNotePage).mockResolvedValue(
      page({ id: 1, title: "Renamed" }),
    );
    const { result } = renderHook(() => useNotesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () =>
      result.current.updatePage(1, { title: "Renamed", content: null }),
    );

    expect(result.current.tree[0].title).toBe("Renamed");
    expect(notesService.getNotesTree).toHaveBeenCalledTimes(1);
  });

  it("movePage re-fetches the whole tree on success", async () => {
    vi.mocked(notesService.getNotesTree)
      .mockResolvedValueOnce([page({ id: 1 }), page({ id: 2, position: 1 })])
      .mockResolvedValueOnce([page({ id: 2, position: 0 }), page({ id: 1, position: 1 })]);
    vi.mocked(notesService.moveNotePage).mockResolvedValue(
      page({ id: 1, position: 1 }),
    );
    const { result } = renderHook(() => useNotesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () =>
      result.current.movePage(1, { newParentPageId: null, newPosition: 1 }),
    );

    expect(notesService.getNotesTree).toHaveBeenCalledTimes(2);
    expect(result.current.tree.map((n) => n.id)).toEqual([2, 1]);
  });

  it("movePage throws the BE's message on a 409 and leaves the tree untouched", async () => {
    const original = [page({ id: 1 })];
    vi.mocked(notesService.getNotesTree).mockResolvedValue(original);
    vi.mocked(notesService.moveNotePage).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "Make the parent public first." } },
    });
    const { result } = renderHook(() => useNotesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(
      act(async () =>
        result.current.movePage(1, { newParentPageId: 2, newPosition: 0 }),
      ),
    ).rejects.toThrow("Make the parent public first.");
    expect(notesService.getNotesTree).toHaveBeenCalledTimes(1);
  });

  it("deletePage removes the node from the tree", async () => {
    vi.mocked(notesService.getNotesTree).mockResolvedValue([page({ id: 1 })]);
    vi.mocked(notesService.deleteNotePage).mockResolvedValue(undefined);
    const { result } = renderHook(() => useNotesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.deletePage(1));

    expect(result.current.tree).toHaveLength(0);
  });

  it("uploadImage uploads a file for the given page and returns its URL", async () => {
    vi.mocked(notesService.getNotesTree).mockResolvedValue([page({ id: 1 })]);
    vi.mocked(notesService.uploadNotePageImage).mockResolvedValue({
      url: "https://cdn.test/notes-images/abc.png",
    });
    const { result } = renderHook(() => useNotesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    const file = new File(["fake-bytes"], "screenshot.png", { type: "image/png" });
    let url: string | undefined;
    await act(async () => {
      url = await result.current.uploadImage(1, file);
    });

    expect(notesService.uploadNotePageImage).toHaveBeenCalledWith(7, 5, 1, file);
    expect(url).toBe("https://cdn.test/notes-images/abc.png");
  });

  it("uploadImage throws the BE's message on failure", async () => {
    vi.mocked(notesService.getNotesTree).mockResolvedValue([page({ id: 1 })]);
    vi.mocked(notesService.uploadNotePageImage).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "Image too large." } },
    });
    const { result } = renderHook(() => useNotesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    const file = new File(["fake-bytes"], "screenshot.png", { type: "image/png" });
    await expect(
      act(async () => result.current.uploadImage(1, file)),
    ).rejects.toThrow("Image too large.");
  });

  it("setVisibility patches visibility in place", async () => {
    vi.mocked(notesService.getNotesTree).mockResolvedValue([page({ id: 1 })]);
    vi.mocked(notesService.setNotePageVisibility).mockResolvedValue(
      page({ id: 1, visibility: "PUBLIC" }),
    );
    const { result } = renderHook(() => useNotesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.setVisibility(1, "PUBLIC"));

    expect(result.current.tree[0].visibility).toBe("PUBLIC");
  });
});
