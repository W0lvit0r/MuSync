import { act, renderHook, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useSpellDetail } from "./useSpellDetail";
import * as service from "@/services/characterSheetService";
import { makeSpell } from "@/test/spellFixtures";

vi.mock("@/services/characterSheetService");

describe("useSpellDetail", () => {
  beforeEach(() => {
    vi.resetAllMocks();
  });

  it("knows nothing about a spell until it is loaded", () => {
    const { result } = renderHook(() => useSpellDetail(7, 5));

    expect(result.current.detail(501)).toBeUndefined();
    expect(service.getCatalogSpell).not.toHaveBeenCalled();
  });

  it("loads a spell once: loading, then the spell, and no second request", async () => {
    const spell = makeSpell({ id: 501, name: "Fire Bolt" });
    let resolve: (value: typeof spell) => void = () => {};
    vi.mocked(service.getCatalogSpell).mockReturnValue(new Promise((r) => { resolve = r; }));
    const { result } = renderHook(() => useSpellDetail(7, 5));

    act(() => {
      result.current.load(501);
      result.current.load(501);
    });
    expect(result.current.detail(501)).toBe("loading");
    await act(async () => resolve(spell));
    expect(result.current.detail(501)).toEqual(spell);

    act(() => result.current.load(501));
    expect(service.getCatalogSpell).toHaveBeenCalledTimes(1);
    expect(service.getCatalogSpell).toHaveBeenCalledWith(7, 5, 501);
  });

  it("says error for a failed request and loads again on the next call", async () => {
    const spell = makeSpell({ id: 501 });
    vi.mocked(service.getCatalogSpell).mockRejectedValueOnce(new Error("down")).mockResolvedValueOnce(spell);
    const { result } = renderHook(() => useSpellDetail(7, 5));

    act(() => result.current.load(501));
    await waitFor(() => expect(result.current.detail(501)).toBe("error"));

    act(() => result.current.load(501));
    await waitFor(() => expect(result.current.detail(501)).toEqual(spell));
    expect(service.getCatalogSpell).toHaveBeenCalledTimes(2);
  });

  it("says error without a user and sends no request", () => {
    const { result } = renderHook(() => useSpellDetail(7, null));

    act(() => result.current.load(501));

    expect(result.current.detail(501)).toBe("error");
    expect(service.getCatalogSpell).not.toHaveBeenCalled();
  });
});
