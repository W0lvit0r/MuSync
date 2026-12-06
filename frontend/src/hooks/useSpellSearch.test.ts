import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { act, renderHook, waitFor } from "@testing-library/react";
import { NAME_DEBOUNCE_MS, useSpellSearch } from "./useSpellSearch";
import * as spellsService from "@/services/spellsService";
import { loadAuthData } from "@/utils/storage";
import { PageDTO, SpellDTO, SpellRequestDTO } from "@/types/SpellsTypes";

vi.mock("@/services/spellsService");
vi.mock("@/utils/storage");

const searchSpells = vi.mocked(spellsService.searchSpells);
const NO_FILTERS = { name: "", level: null, school: null };

function page(names: string[]): PageDTO<SpellDTO> {
  return {
    content: names.map((name, i) => ({ id: i + 1, campaignId: null, name }) as SpellDTO),
    page: 0,
    size: 20,
    totalElements: names.length,
    totalPages: 1,
  };
}

async function renderLoaded() {
  const hook = renderHook(() => useSpellSearch(7));
  await waitFor(() => expect(hook.result.current.loading).toBe(false));
  return hook;
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "dm", jwt: "token" });
  searchSpells.mockResolvedValue(page(["Fireball"]));
});

afterEach(() => {
  vi.useRealTimers();
});

describe("useSpellSearch", () => {
  it("loads page 0 without filters on mount", async () => {
    const { result } = await renderLoaded();

    expect(searchSpells).toHaveBeenCalledWith(7, 5, NO_FILTERS, 0);
    expect(result.current.result?.content[0].name).toBe("Fireball");
    expect(result.current.error).toBeNull();
  });

  it("debounces the name filter", async () => {
    const { result } = await renderLoaded();
    searchSpells.mockClear();
    vi.useFakeTimers();

    act(() => {
      result.current.setFilters({ name: "fire" });
    });
    expect(result.current.filters.name).toBe("fire");
    act(() => {
      vi.advanceTimersByTime(NAME_DEBOUNCE_MS - 1);
    });
    expect(searchSpells).not.toHaveBeenCalled();
    act(() => {
      vi.advanceTimersByTime(1);
    });
    vi.useRealTimers();

    await waitFor(() => expect(searchSpells).toHaveBeenCalledTimes(1));
    expect(searchSpells).toHaveBeenCalledWith(7, 5, { ...NO_FILTERS, name: "fire" }, 0);
  });

  it("fetches level/school changes immediately and resets to page 0", async () => {
    const { result } = await renderLoaded();

    act(() => {
      result.current.setPage(2);
    });
    await waitFor(() => expect(searchSpells).toHaveBeenLastCalledWith(7, 5, NO_FILTERS, 2));

    act(() => {
      result.current.setFilters({ level: 3 });
    });
    expect(result.current.page).toBe(0);
    await waitFor(() =>
      expect(searchSpells).toHaveBeenLastCalledWith(7, 5, { ...NO_FILTERS, level: 3 }, 0),
    );
  });

  it("resets to page 0 when the debounced name changes", async () => {
    const { result } = await renderLoaded();
    act(() => {
      result.current.setPage(2);
    });
    await waitFor(() => expect(searchSpells).toHaveBeenLastCalledWith(7, 5, NO_FILTERS, 2));
    vi.useFakeTimers();

    act(() => {
      result.current.setFilters({ name: "fire" });
    });
    expect(result.current.page).toBe(2);
    act(() => {
      vi.advanceTimersByTime(NAME_DEBOUNCE_MS);
    });
    expect(result.current.page).toBe(0);
    vi.useRealTimers();

    await waitFor(() =>
      expect(searchSpells).toHaveBeenLastCalledWith(7, 5, { ...NO_FILTERS, name: "fire" }, 0),
    );
  });

  it("ignores a response that arrives after a newer one", async () => {
    let resolveFirst!: (value: PageDTO<SpellDTO>) => void;
    searchSpells
      .mockImplementationOnce(
        () =>
          new Promise<PageDTO<SpellDTO>>((resolve) => {
            resolveFirst = resolve;
          }),
      )
      .mockResolvedValueOnce(page(["Shield"]));
    const { result } = renderHook(() => useSpellSearch(7));
    await waitFor(() => expect(searchSpells).toHaveBeenCalledTimes(1));

    act(() => {
      result.current.setFilters({ school: "ABJURATION" });
    });
    await waitFor(() => expect(result.current.result?.content[0].name).toBe("Shield"));

    await act(async () => {
      resolveFirst(page(["Fireball"]));
    });
    expect(result.current.result?.content[0].name).toBe("Shield");
    expect(result.current.loading).toBe(false);
  });

  it("refresh re-runs the current query", async () => {
    const { result } = await renderLoaded();
    searchSpells.mockClear();

    act(() => {
      result.current.refresh();
    });

    await waitFor(() => expect(searchSpells).toHaveBeenCalledTimes(1));
    expect(searchSpells).toHaveBeenCalledWith(7, 5, NO_FILTERS, 0);
  });

  it("exposes an error message when the search fails", async () => {
    searchSpells.mockRejectedValue(new Error("boom"));
    const { result } = await renderLoaded();

    expect(result.current.error).toBe("Failed to load spells.");
  });

  it("createSpell saves, refreshes and returns the saved spell", async () => {
    const saved = { id: 9, campaignId: 7, name: "Zap" } as SpellDTO;
    vi.mocked(spellsService.createSpell).mockResolvedValue(saved);
    const { result } = await renderLoaded();
    searchSpells.mockClear();
    const dto = { name: "Zap" } as SpellRequestDTO;

    let returned: SpellDTO | undefined;
    await act(async () => {
      returned = await result.current.createSpell(dto);
    });

    expect(spellsService.createSpell).toHaveBeenCalledWith(7, 5, dto);
    expect(returned).toBe(saved);
    await waitFor(() => expect(searchSpells).toHaveBeenCalledTimes(1));
  });

  it("updateSpell rethrows the backend message", async () => {
    vi.mocked(spellsService.updateSpell).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "a spell named 'Zap' already exists in this campaign" } },
    });
    const { result } = await renderLoaded();

    await expect(
      result.current.updateSpell(9, { name: "Zap" } as SpellRequestDTO),
    ).rejects.toThrow("a spell named 'Zap' already exists in this campaign");
    expect(spellsService.updateSpell).toHaveBeenCalledWith(7, 5, 9, { name: "Zap" });
  });
});
