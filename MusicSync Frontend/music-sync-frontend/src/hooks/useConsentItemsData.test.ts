import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useConsentItemsData } from "./useConsentItemsData";
import * as consentSheetService from "@/services/consentSheetService";
import { loadAuthData } from "@/utils/storage";
import { ConsentItemDTO } from "@/types/ConsentSheetTypes";

// Partial mock: keep the real getErrorMessage (pure, no network) so the
// 409-message extraction is genuinely exercised; only the network calls are
// replaced with controllable mocks.
vi.mock("@/services/consentSheetService", async (importOriginal) => {
  const actual =
    await importOriginal<typeof import("@/services/consentSheetService")>();
  return {
    ...actual,
    getConsentItems: vi.fn(),
    createConsentItem: vi.fn(),
    renameConsentItem: vi.fn(),
    deleteConsentItem: vi.fn(),
  };
});
vi.mock("@/utils/storage");

function item(overrides: Partial<ConsentItemDTO>): ConsentItemDTO {
  return {
    id: 1,
    name: "Blood",
    description: "desc",
    ordering: 1,
    ...overrides,
  };
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({
    id: 9,
    username: "dm",
    jwt: "token",
  });
});

describe("useConsentItemsData", () => {
  it("loads the campaign blueprint on mount", async () => {
    vi.mocked(consentSheetService.getConsentItems).mockResolvedValue([
      item({ id: 10, name: "Blood" }),
      item({ id: 11, name: "Clowns", ordering: 2 }),
    ]);

    const { result } = renderHook(() => useConsentItemsData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(consentSheetService.getConsentItems).toHaveBeenCalledWith(7, 9);
    expect(result.current.items).toHaveLength(2);
    expect(result.current.error).toBeNull();
  });

  it("surfaces a load failure", async () => {
    vi.mocked(consentSheetService.getConsentItems).mockRejectedValue(
      new Error("nope"),
    );

    const { result } = renderHook(() => useConsentItemsData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.error).toBe("Failed to load consent topics.");
  });

  it("appends a created item and reports success", async () => {
    vi.mocked(consentSheetService.getConsentItems).mockResolvedValue([
      item({ id: 10, name: "Blood" }),
    ]);
    vi.mocked(consentSheetService.createConsentItem).mockResolvedValue(
      item({ id: 12, name: "Clowns", description: null, ordering: 2 }),
    );
    const { result } = renderHook(() => useConsentItemsData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    let outcome: boolean | undefined;
    await act(async () => {
      outcome = await result.current.addItem("  Clowns  ");
    });

    expect(outcome).toBe(true);
    expect(consentSheetService.createConsentItem).toHaveBeenCalledWith(7, 9, {
      name: "Clowns",
    });
    expect(result.current.items.map((i) => i.name)).toEqual([
      "Blood",
      "Clowns",
    ]);
    expect(result.current.actionError).toBeNull();
  });

  it("keeps the list untouched and reports the server message on a duplicate name", async () => {
    vi.mocked(consentSheetService.getConsentItems).mockResolvedValue([
      item({ id: 10, name: "Blood" }),
    ]);
    vi.mocked(consentSheetService.createConsentItem).mockRejectedValue({
      isAxiosError: true,
      response: {
        status: 409,
        data: { message: "a topic with that name already exists in this campaign" },
      },
    });
    const { result } = renderHook(() => useConsentItemsData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    let outcome: boolean | undefined;
    await act(async () => {
      outcome = await result.current.addItem("Blood");
    });

    expect(outcome).toBe(false);
    expect(result.current.items).toHaveLength(1);
    expect(result.current.actionError).toBe(
      "a topic with that name already exists in this campaign",
    );
  });

  it("refuses to send a blank name without calling the server", async () => {
    vi.mocked(consentSheetService.getConsentItems).mockResolvedValue([]);
    const { result } = renderHook(() => useConsentItemsData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    let outcome: boolean | undefined;
    await act(async () => {
      outcome = await result.current.addItem("   ");
    });

    expect(outcome).toBe(false);
    expect(consentSheetService.createConsentItem).not.toHaveBeenCalled();
    expect(result.current.actionError).toBe("A topic needs a name.");
  });

  it("replaces the renamed item in place, keeping its position", async () => {
    vi.mocked(consentSheetService.getConsentItems).mockResolvedValue([
      item({ id: 10, name: "Blood", ordering: 1 }),
      item({ id: 11, name: "Clowns", ordering: 2 }),
    ]);
    vi.mocked(consentSheetService.renameConsentItem).mockResolvedValue(
      item({ id: 10, name: "Gore", ordering: 1 }),
    );
    const { result } = renderHook(() => useConsentItemsData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => {
      await result.current.renameItem(10, "Gore");
    });

    expect(consentSheetService.renameConsentItem).toHaveBeenCalledWith(
      7,
      9,
      10,
      { name: "Gore", description: "desc" },
    );
    expect(result.current.items.map((i) => i.name)).toEqual(["Gore", "Clowns"]);
  });

  // The rename endpoint is a full PATCH of name+description: an omitted
  // description clears it. This story gives the DM no way to edit a
  // description, so a rename must echo the current one back or the seeded
  // explanatory text players read would be silently destroyed.
  it("preserves the existing description when renaming", async () => {
    vi.mocked(consentSheetService.getConsentItems).mockResolvedValue([
      item({
        id: 10,
        name: "Violence & Gore",
        description: "Graphic depictions of violence or bodily harm.",
      }),
    ]);
    vi.mocked(consentSheetService.renameConsentItem).mockResolvedValue(
      item({
        id: 10,
        name: "Gore",
        description: "Graphic depictions of violence or bodily harm.",
      }),
    );
    const { result } = renderHook(() => useConsentItemsData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => {
      await result.current.renameItem(10, "Gore");
    });

    expect(consentSheetService.renameConsentItem).toHaveBeenCalledWith(7, 9, 10, {
      name: "Gore",
      description: "Graphic depictions of violence or bodily harm.",
    });
  });

  it("sends a null description for an item that never had one", async () => {
    vi.mocked(consentSheetService.getConsentItems).mockResolvedValue([
      item({ id: 10, name: "Clowns", description: null }),
    ]);
    vi.mocked(consentSheetService.renameConsentItem).mockResolvedValue(
      item({ id: 10, name: "Mimes", description: null }),
    );
    const { result } = renderHook(() => useConsentItemsData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => {
      await result.current.renameItem(10, "Mimes");
    });

    expect(consentSheetService.renameConsentItem).toHaveBeenCalledWith(7, 9, 10, {
      name: "Mimes",
      description: null,
    });
  });

  it("does not call the server when renaming an item that is not in the list", async () => {
    vi.mocked(consentSheetService.getConsentItems).mockResolvedValue([
      item({ id: 10, name: "Blood" }),
    ]);
    const { result } = renderHook(() => useConsentItemsData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    let outcome: boolean | undefined;
    await act(async () => {
      outcome = await result.current.renameItem(999, "Gore");
    });

    expect(outcome).toBe(false);
    expect(consentSheetService.renameConsentItem).not.toHaveBeenCalled();
  });

  it("drops the deleted item from the list", async () => {
    vi.mocked(consentSheetService.getConsentItems).mockResolvedValue([
      item({ id: 10, name: "Blood" }),
      item({ id: 11, name: "Clowns", ordering: 2 }),
    ]);
    vi.mocked(consentSheetService.deleteConsentItem).mockResolvedValue(
      undefined,
    );
    const { result } = renderHook(() => useConsentItemsData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => {
      await result.current.removeItem(10);
    });

    expect(consentSheetService.deleteConsentItem).toHaveBeenCalledWith(7, 9, 10);
    expect(result.current.items.map((i) => i.id)).toEqual([11]);
  });

  it("keeps the item and reports the message when the delete fails", async () => {
    vi.mocked(consentSheetService.getConsentItems).mockResolvedValue([
      item({ id: 10, name: "Blood" }),
    ]);
    vi.mocked(consentSheetService.deleteConsentItem).mockRejectedValue(
      new Error("boom"),
    );
    const { result } = renderHook(() => useConsentItemsData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    let outcome: boolean | undefined;
    await act(async () => {
      outcome = await result.current.removeItem(10);
    });

    expect(outcome).toBe(false);
    expect(result.current.items).toHaveLength(1);
    expect(result.current.actionError).toBe("Failed to delete the topic.");
  });

  it("clearActionError resets the inline message", async () => {
    vi.mocked(consentSheetService.getConsentItems).mockResolvedValue([]);
    const { result } = renderHook(() => useConsentItemsData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));
    await act(async () => {
      await result.current.addItem("");
    });
    expect(result.current.actionError).not.toBeNull();

    act(() => result.current.clearActionError());

    expect(result.current.actionError).toBeNull();
  });
});
