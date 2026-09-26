import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useClassEntries } from "./useClassEntries";
import * as classesService from "@/services/classesService";
import { loadAuthData } from "@/utils/storage";
import { ClassEntryDTO } from "@/types/ClassesTypes";

vi.mock("@/services/classesService", async (importOriginal) => {
  const actual =
    await importOriginal<typeof import("@/services/classesService")>();
  return {
    ...actual,
    getClassEntries: vi.fn(),
    assignClassEntry: vi.fn(),
    assignClassEntrySubclass: vi.fn(),
  };
});
vi.mock("@/utils/storage");

function entry(overrides: Partial<ClassEntryDTO>): ClassEntryDTO {
  return {
    entryId: 40,
    characterId: 8,
    characterName: "Tess",
    entryName: "Cleric",
    level: 3,
    classId: 3,
    className: "Cleric",
    subclassId: null,
    subclassName: null,
    linkedSubclassName: null,
    ...overrides,
  };
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "dm", jwt: "token" });
});

describe("useClassEntries", () => {
  it("loads the campaign's class entries for the current DM", async () => {
    vi.mocked(classesService.getClassEntries).mockResolvedValue([entry({})]);
    const { result } = renderHook(() => useClassEntries(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(classesService.getClassEntries).toHaveBeenCalledWith(7, 5);
    expect(result.current.entries).toEqual([entry({})]);
    expect(result.current.error).toBeNull();
  });

  it("surfaces a load failure", async () => {
    vi.mocked(classesService.getClassEntries).mockRejectedValue(new Error("boom"));
    const { result } = renderHook(() => useClassEntries(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(result.current.error).toBe("Failed to load class entries.");
  });

  it("assign replaces the entry with the returned DTO", async () => {
    vi.mocked(classesService.getClassEntries).mockResolvedValue([
      entry({}),
      entry({ entryId: 41, characterName: "Bo" }),
    ]);
    const assigned = entry({ classId: 9, className: "Cleric (Homebrew)" });
    vi.mocked(classesService.assignClassEntry).mockResolvedValue(assigned);
    const { result } = renderHook(() => useClassEntries(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.assign(40, 9));

    expect(classesService.assignClassEntry).toHaveBeenCalledWith(7, 5, 40, 9);
    expect(result.current.entries[0]).toEqual(assigned);
    expect(result.current.entries[1].characterName).toBe("Bo");
  });

  it("assign surfaces the backend's message", async () => {
    vi.mocked(classesService.getClassEntries).mockResolvedValue([entry({})]);
    vi.mocked(classesService.assignClassEntry).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "classId must be a global class or a class of this campaign" } },
    });
    const { result } = renderHook(() => useClassEntries(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(act(async () => result.current.assign(40, 99))).rejects.toThrow(
      "classId must be a global class or a class of this campaign",
    );
  });

  it("assign falls back to a generic message", async () => {
    vi.mocked(classesService.getClassEntries).mockResolvedValue([entry({})]);
    vi.mocked(classesService.assignClassEntry).mockRejectedValue(new Error("boom"));
    const { result } = renderHook(() => useClassEntries(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(act(async () => result.current.assign(40, 9))).rejects.toThrow(
      "Failed to assign class.",
    );
  });

  it("assignSubclass replaces the entry with the returned DTO", async () => {
    vi.mocked(classesService.getClassEntries).mockResolvedValue([
      entry({}),
      entry({ entryId: 41, characterName: "Bo" }),
    ]);
    const assigned = entry({ subclassId: 9, linkedSubclassName: "Life Domain" });
    vi.mocked(classesService.assignClassEntrySubclass).mockResolvedValue(assigned);
    const { result } = renderHook(() => useClassEntries(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.assignSubclass(40, 9));

    expect(classesService.assignClassEntrySubclass).toHaveBeenCalledWith(7, 5, 40, 9);
    expect(result.current.entries[0]).toEqual(assigned);
    expect(result.current.entries[1].characterName).toBe("Bo");
  });

  it("assignSubclass falls back to a generic message when there is no server message", async () => {
    vi.mocked(classesService.getClassEntries).mockResolvedValue([entry({})]);
    vi.mocked(classesService.assignClassEntrySubclass).mockRejectedValue(new Error("boom"));
    const { result } = renderHook(() => useClassEntries(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(act(async () => result.current.assignSubclass(40, 9))).rejects.toThrow(
      "Failed to assign subclass.",
    );
  });
});
