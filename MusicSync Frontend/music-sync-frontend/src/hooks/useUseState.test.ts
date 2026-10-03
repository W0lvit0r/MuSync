import { renderHook, waitFor, act } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { featureCounterKey, grantedCounterKey, spellEffectCounterKey, useUseState } from "./useUseState";
import * as service from "@/services/characterSheetService";
import { makeAction } from "@/test/itemFixtures";
import { CharacterActionDTO } from "@/types/InventoryTypes";
import { GrantedSpell } from "@/types/CharacterSheetTypes";

vi.mock("@/services/characterSheetService");

// A stable reference for tests that don't care about CharacterActionDTO rows
// at all -- same reasoning as the "usedFor returns undefined..." test far
// below: the hook reseeds whenever the ARRAY REFERENCE changes, so an inline
// `[]` recreated on every render (renderHook re-invokes its callback on each
// render) would reseed -- and re-render -- forever.
const NO_ROWS: CharacterActionDTO[] = [];

function grantedRow(overrides: Partial<GrantedSpell> = {}): GrantedSpell {
  return {
    spellEffectId: 50,
    characterPickId: null,
    characterFeatPickId: null,
    atWill: false,
    ability: null,
    saveDc: null,
    attackBonus: null,
    spellId: 100,
    spellName: "Misty Step",
    spellLevel: 2,
    accessType: "LIMITED",
    useCost: 1,
    maxUses: 1,
    regainAt: "LONG_REST",
    used: 0,
    featureName: null,
    sourceName: "Fey Ancestry",
    characterFeatId: null,
    featureId: null,
    ...overrides,
  };
}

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

  it("refund PUTs the decremented value and clamps below zero to zero", async () => {
    vi.mocked(service.putUseState).mockResolvedValue({ used: 0 });
    // Refunding 2 off a used count of 1 would go negative -- clamped to 0,
    // and since 0 !== the current used (1), this is a real change, not the
    // no-op case (see "refund is a no-op..." below).
    const rows = [featureRow({ featureUsed: 1 })];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    await act(async () => {
      await result.current.refund(featureCounterKey(5, null), 2);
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

  // --- Review round 2: rest()'s return value, `busy`, and interleavings ------

  describe("rest()'s return value", () => {
    it("resolves true when the rest actually runs and succeeds", async () => {
      vi.mocked(service.postRest).mockResolvedValue({ cleared: 1 });
      const rows = [featureRow({ featureId: 5, featureUsed: 2, featureRegainAt: "LONG_REST" })];
      const { result } = renderHook(() => useUseState(1, 7, 3, rows));

      let ran: boolean | undefined;
      await act(async () => {
        ran = await result.current.rest("LONG_REST");
      });

      expect(ran).toBe(true);
    });

    it("resolves false when the POST fails", async () => {
      vi.mocked(service.postRest).mockRejectedValue(new Error("down"));
      const rows = [featureRow({ featureId: 5, featureUsed: 2, featureRegainAt: "LONG_REST" })];
      const { result } = renderHook(() => useUseState(1, 7, 3, rows));

      let ran: boolean | undefined;
      await act(async () => {
        ran = await result.current.rest("LONG_REST");
      });

      expect(ran).toBe(false);
    });

    // Interleaving (a): a rest requested while a spend is still in flight
    // must be a complete no-op -- no POST, no local clear, and (by never
    // calling onRestCompleted) the caller never reloads off it either. Fix
    // for the "spend-loss" bug: the old code let handleRest reload()
    // unconditionally, so a GET racing the still-in-flight PUT could reseed
    // 0 over the optimistic 1 and silently lose the spend.
    it("resolves false and never POSTs when a spend is already in flight", async () => {
      let resolveWrite: (v: { used: number }) => void = () => {};
      vi.mocked(service.putUseState).mockReturnValue(
        new Promise((r) => {
          resolveWrite = r;
        }),
      );
      const onRestCompleted = vi.fn();
      const rows = [featureRow({ featureUsed: 0 })];
      const { result } = renderHook(() => useUseState(1, 7, 3, rows, onRestCompleted));

      act(() => {
        void result.current.spend(featureCounterKey(5, null), 1);
      });

      let ran: boolean | undefined;
      await act(async () => {
        ran = await result.current.rest("LONG_REST");
      });

      expect(ran).toBe(false);
      expect(service.postRest).not.toHaveBeenCalled();
      expect(onRestCompleted).not.toHaveBeenCalled();
      // The in-flight spend's own optimistic value survives untouched.
      expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1);

      await act(async () => resolveWrite({ used: 1 }));
      expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1);
    });
  });

  describe("busy", () => {
    it("is true while a spend is pending and false once it resolves", async () => {
      let resolveWrite: (v: { used: number }) => void = () => {};
      vi.mocked(service.putUseState).mockReturnValue(
        new Promise((r) => {
          resolveWrite = r;
        }),
      );
      const rows = [featureRow({ featureUsed: 0 })];
      const { result } = renderHook(() => useUseState(1, 7, 3, rows));

      expect(result.current.busy).toBe(false);
      act(() => {
        void result.current.spend(featureCounterKey(5, null), 1);
      });
      expect(result.current.busy).toBe(true);

      await act(async () => resolveWrite({ used: 1 }));
      expect(result.current.busy).toBe(false);
    });

    // Fix for the "post-rest reload window" spend-loss bug: `busy` must
    // stay true not just through the POST, but through whatever
    // onRestCompleted does too (BattleView wires it to await both the
    // actions and spellbook reloads) -- otherwise the UI re-enables
    // spend/refund before the reseed that follows the reload has landed.
    it("stays true through onRestCompleted, not just through the POST", async () => {
      vi.mocked(service.postRest).mockResolvedValue({ cleared: 1 });
      let resolveReload: () => void = () => {};
      const onRestCompleted = vi.fn(
        () =>
          new Promise<void>((r) => {
            resolveReload = r;
          }),
      );
      const rows = [featureRow({ featureId: 5, featureUsed: 2, featureRegainAt: "LONG_REST" })];
      const { result } = renderHook(() => useUseState(1, 7, 3, rows, onRestCompleted));

      act(() => {
        void result.current.rest("LONG_REST");
      });
      await waitFor(() => expect(service.postRest).toHaveBeenCalledTimes(1));
      expect(result.current.busy).toBe(true);

      await act(async () => resolveReload());
      expect(result.current.busy).toBe(false);
    });
  });

  // Interleaving (b): a fetch that started BEFORE a spend, but resolves
  // AFTER it, must not reseed the spend's key back to the stale
  // pre-spend value. Modeled with `rerender`: the second `rows` array
  // stands in for a GET's response that predates the optimistic spend.
  it("does not lose a spend to a reseed that lands while the spend is in flight", async () => {
    let resolveWrite: (v: { used: number }) => void = () => {};
    vi.mocked(service.putUseState).mockReturnValue(
      new Promise((r) => {
        resolveWrite = r;
      }),
    );
    const staleRows = [featureRow({ featureUsed: 0 })];
    const { result, rerender } = renderHook(({ rows }) => useUseState(1, 7, 3, rows), {
      initialProps: { rows: staleRows },
    });

    act(() => {
      void result.current.spend(featureCounterKey(5, null), 1);
    });
    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1);

    // A stale reseed lands while the spend's PUT is still in flight -- a
    // fresh array, still reporting the pre-spend used: 0.
    const staleReseed = [featureRow({ featureUsed: 0 })];
    rerender({ rows: staleReseed });

    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1);

    await act(async () => resolveWrite({ used: 1 }));
    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1);
    expect(service.putUseState).toHaveBeenCalledTimes(1);

    // Once the write has settled, a LATER reseed reflecting the truth
    // (used: 1) is trusted normally.
    const freshReseed = [featureRow({ featureUsed: 1 })];
    rerender({ rows: freshReseed });
    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1);
  });

  // A per-key rollback: a reseed for an UNRELATED key must survive a
  // different key's failed write rolling back -- rolling back the whole
  // map (the pre-Task-8-review-fix bug) would silently discard it.
  it("rolling back a failed write does not clobber a different key's freshly reseeded value", async () => {
    vi.mocked(service.putUseState).mockRejectedValue(new Error("nope"));
    const rows = [
      featureRow({ featureId: 5, featureUsed: 0 }),
      featureRow({ featureId: 6, featureName: "Second Wind", featureUsed: 0 }),
    ];
    const { result, rerender } = renderHook(({ rows }) => useUseState(1, 7, 3, rows), {
      initialProps: { rows },
    });

    act(() => {
      void result.current.spend(featureCounterKey(5, null), 1);
    });
    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1);

    // While that write is in flight, an unrelated key gets a legitimate
    // fresh reseed (e.g. a DM edit reflected in a background refetch).
    const reseeded = [
      featureRow({ featureId: 5, featureUsed: 0 }),
      featureRow({ featureId: 6, featureName: "Second Wind", featureUsed: 1 }),
    ];
    rerender({ rows: reseeded });
    expect(result.current.usedFor(featureCounterKey(6, null))).toBe(1);

    // The failed write's rollback must only touch key 5, not undo key 6's
    // legitimate update.
    await waitFor(() => expect(result.current.error).toBeTruthy());
    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(0);
    expect(result.current.usedFor(featureCounterKey(6, null))).toBe(1);
  });

  // MINOR A: refunding an already-empty counter is a no-op -- no pointless
  // upsert PUT, and the local value is untouched.
  it("refund is a no-op (no PUT) when the counter is already at zero", async () => {
    const rows = [featureRow({ featureUsed: 0 })];
    const { result } = renderHook(() => useUseState(1, 7, 3, rows));

    await act(async () => {
      await result.current.refund(featureCounterKey(5, null), 1);
    });

    expect(service.putUseState).not.toHaveBeenCalled();
    expect(result.current.usedFor(featureCounterKey(5, null))).toBe(0);
  });

  // --- Task 9: granted spell-effect counters, seeded into this SAME instance ---

  describe("granted spell-effect counters (Task 9)", () => {
    it("seeds used counts from a LIMITED granted row's `used`", () => {
      const granted = [grantedRow({ used: 1 })];
      const { result } = renderHook(() => useUseState(1, 7, 3, NO_ROWS, undefined, granted));

      expect(result.current.usedFor(spellEffectCounterKey(50, null))).toBe(1);
    });

    it("never seeds a counter for a non-LIMITED granted row", () => {
      const granted = [
        grantedRow({ accessType: "PERMANENT", used: null, maxUses: null, regainAt: null }),
        grantedRow({ spellEffectId: 51, accessType: "ALWAYS_PREPARED", used: null, maxUses: null, regainAt: null }),
        grantedRow({ spellEffectId: 52, accessType: "EXPANDED_LIST", used: null, maxUses: null, regainAt: null }),
      ];
      const { result } = renderHook(() => useUseState(1, 7, 3, NO_ROWS, undefined, granted));

      expect(result.current.usedFor(spellEffectCounterKey(50, null))).toBeUndefined();
      expect(result.current.usedFor(spellEffectCounterKey(51, null))).toBeUndefined();
      expect(result.current.usedFor(spellEffectCounterKey(52, null))).toBeUndefined();
    });

    it("seeds both Feature rows and granted rows into the same map", () => {
      const rows = [featureRow({ featureUsed: 1 })];
      const granted = [grantedRow({ used: 2 })];
      const { result } = renderHook(() => useUseState(1, 7, 3, rows, undefined, granted));

      expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1);
      expect(result.current.usedFor(spellEffectCounterKey(50, null))).toBe(2);
    });

    it("keeps two copies of a repeatable feat's granted spell effect apart by characterFeatId", () => {
      const granted = [
        grantedRow({ characterFeatId: 1, used: 0 }),
        grantedRow({ characterFeatId: 2, used: 1 }),
      ];
      const { result } = renderHook(() => useUseState(1, 7, 3, NO_ROWS, undefined, granted));

      expect(result.current.usedFor(spellEffectCounterKey(50, 1))).toBe(0);
      expect(result.current.usedFor(spellEffectCounterKey(50, 2))).toBe(1);
    });

    // The task brief's own wire body: {spellEffectId, characterFeatId, used}
    // -- the same bodyFor scheme Task 8 already wired for a Feature, exercised
    // here for its granted-spell counterpart.
    it("spends a granted row's counter with the spellEffect PUT body", async () => {
      vi.mocked(service.putUseState).mockResolvedValue({ used: 1 });
      const granted = [grantedRow({ used: 0 })];
      const { result } = renderHook(() => useUseState(1, 7, 3, NO_ROWS, undefined, granted));

      await act(async () => {
        await result.current.spend(spellEffectCounterKey(50, null), 1);
      });

      expect(service.putUseState).toHaveBeenCalledWith(1, 7, 3, {
        spellEffectId: 50,
        characterFeatId: null,
        used: 1,
      });
      expect(result.current.usedFor(spellEffectCounterKey(50, null))).toBe(1);
    });

    it("rolls a granted spend back when the request fails", async () => {
      vi.mocked(service.putUseState).mockRejectedValue(new Error("nope"));
      const granted = [grantedRow({ used: 0 })];
      const { result } = renderHook(() => useUseState(1, 7, 3, NO_ROWS, undefined, granted));

      await act(async () => {
        await result.current.spend(spellEffectCounterKey(50, null), 1);
      });

      expect(result.current.usedFor(spellEffectCounterKey(50, null))).toBe(0);
      expect(result.current.error).toBeTruthy();
    });

    it("reseeds when the granted rows array reference changes", () => {
      const { result, rerender } = renderHook(
        ({ granted }: { granted: GrantedSpell[] }) => useUseState(1, 7, 3, NO_ROWS, undefined, granted),
        { initialProps: { granted: [grantedRow({ used: 0 })] } },
      );
      expect(result.current.usedFor(spellEffectCounterKey(50, null))).toBe(0);

      rerender({ granted: [grantedRow({ used: 1 })] });
      expect(result.current.usedFor(spellEffectCounterKey(50, null))).toBe(1);
    });

    it("defaults to no granted counters when the argument is omitted", () => {
      const { result } = renderHook(() => useUseState(1, 7, 3, NO_ROWS));
      expect(result.current.usedFor(spellEffectCounterKey(50, null))).toBeUndefined();
    });
  });

  // --- C2: the reseed effect is split per source (feature:* off
  // initialRows, spellEffect:* off initialGrantedRows), so a fresh
  // reference from ONE source can no longer stomp a just-settled spend from
  // the OTHER. The original single effect rebuilt BOTH kinds of counter
  // whenever EITHER array's reference changed -- and useSpellbook hands
  // BattleView a fresh `granted` reference after every prepare/unprepare,
  // independent of whether `actions` changed. By the time that reload
  // landed, a settled feature spend's key was long gone from `dirtyKeys`
  // (the write had finished) and `initialRows` was still the same stale
  // array it always was, so the combined effect reseeded the feature
  // counter straight back to its pre-spend value off that stale array --
  // the next Use then re-sent the SAME absolute `used` the server already
  // had, silently losing the spend.
  describe("split reseed effects (C2)", () => {
    it("keeps a settled feature spend when the granted rows reference changes", async () => {
      vi.mocked(service.putUseState).mockResolvedValue({ used: 1 });
      const rows = [featureRow({ featureUsed: 0 })];
      const { result, rerender } = renderHook(
        ({ rows, granted }: { rows: CharacterActionDTO[]; granted: GrantedSpell[] }) =>
          useUseState(1, 7, 3, rows, undefined, granted),
        { initialProps: { rows, granted: [grantedRow({ used: 0 })] } },
      );

      await act(async () => {
        await result.current.spend(featureCounterKey(5, null), 1);
      });
      expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1);

      // A fresh `granted` array reference (e.g. useSpellbook's post-prepare
      // reload) -- `rows` keeps the SAME reference, still reporting the
      // stale pre-spend featureUsed: 0.
      rerender({ rows, granted: [grantedRow({ used: 0 })] });

      expect(result.current.usedFor(featureCounterKey(5, null))).toBe(1);
    });

    it("keeps a settled granted spend when the actions rows reference changes", async () => {
      vi.mocked(service.putUseState).mockResolvedValue({ used: 1 });
      const granted = [grantedRow({ used: 0 })];
      const { result, rerender } = renderHook(
        ({ rows, granted }: { rows: CharacterActionDTO[]; granted: GrantedSpell[] }) =>
          useUseState(1, 7, 3, rows, undefined, granted),
        { initialProps: { rows: [featureRow({ featureUsed: 0 })], granted } },
      );

      await act(async () => {
        await result.current.spend(spellEffectCounterKey(50, null), 1);
      });
      expect(result.current.usedFor(spellEffectCounterKey(50, null))).toBe(1);

      // A fresh `rows` array reference (e.g. a background actions refetch)
      // -- `granted` keeps the SAME reference, still reporting the stale
      // pre-spend used: 0.
      rerender({ rows: [featureRow({ featureUsed: 0 })], granted });

      expect(result.current.usedFor(spellEffectCounterKey(50, null))).toBe(1);
    });
  });

  // B3a Task 10: counters owned by a spell pick.
  describe("pick-owned counters", () => {
    const pickRow = (overrides: Partial<GrantedSpell> = {}) =>
      grantedRow({ spellEffectId: null, characterPickId: 5, used: 1, maxUses: 2, ...overrides });
    const featPickRow = (overrides: Partial<GrantedSpell> = {}) =>
      grantedRow({ spellEffectId: null, characterFeatPickId: 5, characterFeatId: 8, used: 0, maxUses: 2, ...overrides });

    it("keeps an effect 5 and a pick 5 and a feat pick 5 as three separate counters", () => {
      const granted = [
        grantedRow({ spellEffectId: 5, used: 0 }),
        pickRow({ used: 1 }),
        featPickRow({ used: 2 }),
      ];
      const { result } = renderHook(() => useUseState(1, 7, 3, NO_ROWS, undefined, granted));

      expect(result.current.usedFor(grantedCounterKey(granted[0]))).toBe(0);
      expect(result.current.usedFor(grantedCounterKey(granted[1]))).toBe(1);
      expect(result.current.usedFor(grantedCounterKey(granted[2]))).toBe(2);
      expect(new Set(granted.map(grantedCounterKey)).size).toBe(3);
    });

    it("sends characterPickId for a pick-owned spend", async () => {
      vi.mocked(service.putUseState).mockResolvedValue({ used: 2 });
      const granted = [pickRow()];
      const { result } = renderHook(() => useUseState(1, 7, 3, NO_ROWS, undefined, granted));

      await act(async () => {
        await result.current.spend(grantedCounterKey(granted[0]), 1);
      });

      expect(service.putUseState).toHaveBeenCalledWith(1, 7, 3, { characterPickId: 5, used: 2 });
    });

    it("sends characterFeatPickId for a feat-pick-owned spend", async () => {
      vi.mocked(service.putUseState).mockResolvedValue({ used: 1 });
      const granted = [featPickRow()];
      const { result } = renderHook(() => useUseState(1, 7, 3, NO_ROWS, undefined, granted));

      await act(async () => {
        await result.current.spend(grantedCounterKey(granted[0]), 1);
      });

      expect(service.putUseState).toHaveBeenCalledWith(1, 7, 3, { characterFeatPickId: 5, used: 1 });
    });

    it("a long rest clears a pick-owned counter by its regain type", async () => {
      vi.mocked(service.postRest).mockResolvedValue({ cleared: 1 });
      const granted = [pickRow({ regainAt: "SHORT_REST" }), featPickRow({ regainAt: "LONG_REST", used: 2 })];
      const { result } = renderHook(() => useUseState(1, 7, 3, NO_ROWS, undefined, granted));

      await act(async () => {
        await result.current.rest("SHORT_REST");
      });
      expect(result.current.usedFor(grantedCounterKey(granted[0]))).toBe(0);
      expect(result.current.usedFor(grantedCounterKey(granted[1]))).toBe(2);

      await act(async () => {
        await result.current.rest("LONG_REST");
      });
      expect(result.current.usedFor(grantedCounterKey(granted[1]))).toBe(0);
    });

    it("does not seed an at-will or always pick (no counter)", () => {
      const granted = [pickRow({ accessType: "PERMANENT", atWill: true, used: null, maxUses: null, regainAt: null })];
      const { result } = renderHook(() => useUseState(1, 7, 3, NO_ROWS, undefined, granted));
      expect(result.current.usedFor(grantedCounterKey(granted[0]))).toBeUndefined();
    });

    it("keeps a settled pick spend when the actions rows reference changes", async () => {
      vi.mocked(service.putUseState).mockResolvedValue({ used: 2 });
      const granted = [pickRow()];
      const { result, rerender } = renderHook(
        ({ rows }: { rows: CharacterActionDTO[] }) => useUseState(1, 7, 3, rows, undefined, granted),
        { initialProps: { rows: [featureRow()] } },
      );
      await act(async () => {
        await result.current.spend(grantedCounterKey(granted[0]), 1);
      });
      rerender({ rows: [featureRow()] });
      expect(result.current.usedFor(grantedCounterKey(granted[0]))).toBe(2);
    });
  });
});
