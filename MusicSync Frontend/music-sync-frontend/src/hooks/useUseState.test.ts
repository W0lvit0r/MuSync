import { renderHook, waitFor, act } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { featureCounterKey, spellEffectCounterKey, useUseState } from "./useUseState";
import * as service from "@/services/characterSheetService";
import { makeAction } from "@/test/itemFixtures";
import { CharacterActionDTO } from "@/types/InventoryTypes";

vi.mock("@/services/characterSheetService");

function featureRow(overrides: Partial<CharacterActionDTO> = {}): CharacterActionDTO {
  return {
    sourceType: "FEATURE",
    inventoryEntryId: null,
    catalogItemId: null,
    itemName: null,
    featureId: 5,
    featureName: "Rage",
    featureMaxUses: 2,
    featureRegainAt: "LONG_REST",
    classEntryId: 9,
    className: "Barbarian",
    characterFeatId: null,
    featureUsed: 0,
    action: makeAction({ id: 10, actionType: "ACTION" }),
    ...overrides,
  };
}

describe("featureCounterKey / spellEffectCounterKey", () => {
  it("prefixes by kind so a feature and a spell effect with the same numeric id never collide", () => {
    expect(featureCounterKey(5, null)).toBe("feature:5:");
    expect(spellEffectCounterKey(5, null)).toBe("spellEffect:5:");
    expect(featureCounterKey(5, null)).not.toBe(spellEffectCounterKey(5, null));
  });

  it("keeps two copies of a repeatable feat's Feature apart by characterFeatId", () => {
    expect(featureCounterKey(5, 1)).toBe("feature:5:1");
    expect(featureCounterKey(5, 2)).toBe("feature:5:2");
    expect(featureCounterKey(5, 1)).not.toBe(featureCounterKey(5, 2));
  });

  it("uses an empty suffix for a null/undefined characterFeatId", () => {
    expect(featureCounterKey(5, null)).toBe(featureCounterKey(5, undefined));
  });
});

describe("useUseState", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(service.getErrorMessage).mockImplementation((_err, fallback) => fallback);
  });

  it("seeds used counts from featureUsed per (featureId, characterFeatId)", () => {
    const rows = [featureRow({ featureUsed: 1 })];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1);
  });

  it("spend PUTs the absolute new used value and reflects it locally before the request resolves", async () => {
    let resolveWrite: (v: { used: number }) => void = () => {};
    vi.mocked(service.putUseState).mockReturnValue(
      new Promise((r) => {
        resolveWrite = r;
      }),
    );
    const rows = [featureRow({ featureUsed: 0 })];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    act(() => {
      void result.current.spend(featureCounterKey(5, null), 1);
    });

    await waitFor(() => expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1));
    expect(service.putUseState).toHaveBeenCalledWith(1, 7, 3, {
      featureId: 5,
      characterFeatId: null,
      used: 1,
    });
    act(() => resolveWrite({ used: 1 }));
  });

  it("spend accumulates across multiple calls, sending the running total each time", async () => {
    vi.mocked(service.putUseState).mockResolvedValue({ used: 0 });
    const rows = [featureRow({ featureUsed: 0 })];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    await act(async () => {
      await result.current.spend(featureCounterKey(5, null), 1);
    });
    await act(async () => {
      await result.current.spend(featureCounterKey(5, null), 1);
    });

    expect(service.putUseState).toHaveBeenNthCalledWith(2, 1, 7, 3, {
      featureId: 5,
      characterFeatId: null,
      used: 2,
    });
    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(2);
  });

  it("rolls a spend back when the request fails", async () => {
    vi.mocked(service.putUseState).mockRejectedValue(new Error("nope"));
    const rows = [featureRow({ featureUsed: 0 })];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    await act(async () => {
      await result.current.spend(featureCounterKey(5, null), 1);
    });

    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(0);
    expect(result.current.error).toBeTruthy();
  });

  it("refund PUTs the decremented value and never goes below zero", async () => {
    vi.mocked(service.putUseState).mockResolvedValue({ used: 0 });
    const rows = [featureRow({ featureUsed: 0 })];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    await act(async () => {
      await result.current.refund(featureCounterKey(5, null), 1);
    });

    expect(service.putUseState).toHaveBeenCalledWith(1, 7, 3, {
      featureId: 5,
      characterFeatId: null,
      used: 0,
    });
    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(0);
  });

  it("rolls a refund back when the request fails", async () => {
    vi.mocked(service.putUseState).mockRejectedValue(new Error("nope"));
    const rows = [featureRow({ featureUsed: 1 })];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    await act(async () => {
      await result.current.refund(featureCounterKey(5, null), 1);
    });

    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1);
    expect(result.current.error).toBeTruthy();
  });

  it("ignores a second spend while one is already in flight", async () => {
    let resolveWrite: (v: { used: number }) => void = () => {};
    vi.mocked(service.putUseState).mockReturnValue(
      new Promise((r) => {
        resolveWrite = r;
      }),
    );
    const rows = [featureRow({ featureUsed: 0 })];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    act(() => {
      void result.current.spend(featureCounterKey(5, null), 1);
    });
    act(() => {
      void result.current.spend(featureCounterKey(5, null), 1);
    });

    expect(service.putUseState).toHaveBeenCalledTimes(1);
    await act(async () => resolveWrite({ used: 1 }));
  });

  it("rest(LONG_REST) POSTs and locally clears SHORT_REST and LONG_REST counters but not DAWN or NEVER", async () => {
    vi.mocked(service.postRest).mockResolvedValue({ cleared: 2 });
    const rows = [
      featureRow({ featureId: 5, featureUsed: 2, featureRegainAt: "SHORT_REST" }),
      featureRow({ featureId: 6, featureName: "Channel Divinity", featureUsed: 1, featureRegainAt: "LONG_REST" }),
      featureRow({ featureId: 7, featureName: "Divine Sense", featureUsed: 1, featureRegainAt: "DAWN" }),
      featureRow({ featureId: 8, featureName: "Relentless Endurance", featureUsed: 1, featureRegainAt: "NEVER" }),
    ];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    await act(async () => {
      await result.current.rest("LONG_REST");
    });

    expect(service.postRest).toHaveBeenCalledWith(1, 7, 3, "LONG_REST");
    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(0);
    expect(result.current.usedFor(featureCounterKey(6, null))).toBe(0);
    expect(result.current.usedFor(featureCounterKey(7, null))).toBe(1);
    expect(result.current.usedFor(featureCounterKey(8, null))).toBe(1);
  });

  it("rest(SHORT_REST) clears only SHORT_REST counters", async () => {
    vi.mocked(service.postRest).mockResolvedValue({ cleared: 1 });
    const rows = [
      featureRow({ featureId: 5, featureUsed: 2, featureRegainAt: "SHORT_REST" }),
      featureRow({ featureId: 6, featureName: "Channel Divinity", featureUsed: 1, featureRegainAt: "LONG_REST" }),
    ];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    await act(async () => {
      await result.current.rest("SHORT_REST");
    });

    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(0);
    expect(result.current.usedFor(featureCounterKey(6, null))).toBe(1);
  });

  it("rolls a rest back when the request fails", async () => {
    vi.mocked(service.postRest).mockRejectedValue(new Error("down"));
    const rows = [featureRow({ featureId: 5, featureUsed: 2, featureRegainAt: "LONG_REST" })];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    await act(async () => {
      await result.current.rest("LONG_REST");
    });

    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(2);
    expect(result.current.error).toBeTruthy();
  });

  it("calls onRestCompleted with the cleared restType after a successful rest", async () => {
    vi.mocked(service.postRest).mockResolvedValue({ cleared: 1 });
    const onRestCompleted = vi.fn();
    const rows = [featureRow({ featureId: 5, featureUsed: 2, featureRegainAt: "LONG_REST" })];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows, onRestCompleted));

    await act(async () => {
      await result.current.rest("LONG_REST");
    });

    expect(onRestCompleted).toHaveBeenCalledWith("LONG_REST");
  });

  it("does not call onRestCompleted when the rest request fails", async () => {
    vi.mocked(service.postRest).mockRejectedValue(new Error("down"));
    const onRestCompleted = vi.fn();
    const rows = [featureRow({ featureId: 5, featureUsed: 2, featureRegainAt: "LONG_REST" })];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows, onRestCompleted));

    await act(async () => {
      await result.current.rest("LONG_REST");
    });

    expect(onRestCompleted).not.toHaveBeenCalled();
  });

  // feats F1 / the amendment's per-copy key scheme: two copies of the same
  // repeatable feat's Feature must spend and rest independently.
  it("keeps two copies of a repeatable feat's Feature independent", async () => {
    vi.mocked(service.putUseState).mockResolvedValue({ used: 1 });
    const rows = [
      featureRow({ featureId: 20, characterFeatId: 1, featureUsed: 0, featureName: "Tough" }),
      featureRow({ featureId: 20, characterFeatId: 2, featureUsed: 0, featureName: "Tough" }),
    ];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    await act(async () => {
      await result.current.spend(featureCounterKey(20, 1), 1);
    });

    expect(result.current.usedFor(featureCounterKey(20, 1))).toBe(1);
    expect(result.current.usedFor(featureCounterKey(20, 2))).toBe(0);
    expect(service.putUseState).toHaveBeenCalledWith(1, 7, 3, {
      featureId: 20,
      characterFeatId: 1,
      used: 1,
    });
  });

  it("usedFor returns undefined for a key that was never seeded", () => {
    // A stable reference, not an inline `[]` literal -- the hook reseeds
    // whenever the rows ARRAY REFERENCE changes (so a real caller's fresh
    // fetch reseeds it), and a literal recreated on every render would
    // reseed -- and re-render -- forever.
    const noRows: CharacterActionDTO[] = [];
    const { result } = renderHook(() => useUseState(1, 7, 3, noRows));
    expect(result.current.usedFor(featureCounterKey(999, null))).toBeUndefined();
  });
});
