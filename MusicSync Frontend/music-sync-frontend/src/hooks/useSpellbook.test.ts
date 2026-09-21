import { renderHook, waitFor, act } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useSpellbook } from "./useSpellbook";
import * as service from "@/services/characterSheetService";
import { Spellbook, SpellbookClass, SpellbookEntry } from "@/types/CharacterSheetTypes";
import { makeSpell } from "@/test/spellFixtures";

vi.mock("@/services/characterSheetService");

function wizardClass(overrides: Partial<SpellbookClass> = {}): SpellbookClass {
  return {
    classId: 1,
    className: "Wizard",
    spellcastingAbility: "INT",
    spellcasting: null,
    budget: null,
    preparedCantrips: 0,
    preparedSpells: 0,
    ...overrides,
  };
}

function entry(overrides: Partial<SpellbookEntry> = {}): SpellbookEntry {
  return {
    spell: makeSpell({ id: 7, name: "Shield", level: 1 }),
    classId: 1,
    className: "Wizard",
    prepared: false,
    castLevel: 1,
    resolved: null,
    unlisted: false,
    changedByNonOwner: false,
    changedByName: null,
    changedAt: null,
    ...overrides,
  };
}

function spellbook(overrides: Partial<Spellbook> = {}): Spellbook {
  return {
    slots: { slotsByLevel: [4, 3, 2, 0, 0, 0, 0, 0, 0], pactSlots: null, pactSlotLevel: null },
    classes: [wizardClass()],
    prepared: [],
    available: [],
    caster: true,
    ...overrides,
  };
}

describe("useSpellbook", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    // The bare `vi.mock(...)` above auto-mocks every export, including
    // getErrorMessage -- give it a real fallback-returning implementation
    // (matching characterSheetService.ts's own behavior for a non-axios
    // error) so `error` assertions below aren't just asserting `undefined`.
    vi.mocked(service.getErrorMessage).mockImplementation((_err, fallback) => fallback);
  });

  it("loads the spellbook on mount", async () => {
    vi.mocked(service.getSpellbook).mockResolvedValue(spellbook());

    const { result } = renderHook(() => useSpellbook(1, 2, 3));

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.spellbook?.caster).toBe(true);
    expect(service.getSpellbook).toHaveBeenCalledWith(1, 2, 3);
  });

  it("surfaces a load failure as an error message", async () => {
    vi.mocked(service.getSpellbook).mockRejectedValue(new Error("nope"));

    const { result } = renderHook(() => useSpellbook(1, 2, 3));

    await waitFor(() => expect(result.current.error).toBeTruthy());
    expect(result.current.spellbook).toBeNull();
  });

  // Optimistic: the row must move before the server answers. This is a
  // deliberate divergence from useCharacterConditions -- see the plan's
  // Global Constraints.
  //
  // Rewritten per Amendment A1 / rulings R3 (the brief's original version
  // asserted `available` shrinks to length 0, which is wrong: `available`
  // holds every selectable entry, prepared ones included, and never loses
  // one).
  it("moves a spell to prepared before the request resolves", async () => {
    vi.mocked(service.getSpellbook).mockResolvedValue(spellbook({ available: [entry()] }));
    let resolveWrite: () => void = () => {};
    vi.mocked(service.prepareSpell).mockReturnValue(
      new Promise<void>((r) => {
        resolveWrite = r;
      }),
    );

    const { result } = renderHook(() => useSpellbook(1, 2, 3));
    await waitFor(() => expect(result.current.loading).toBe(false));

    act(() => {
      void result.current.prepareSpell(7, 1);
    });

    await waitFor(() => expect(result.current.spellbook?.prepared).toHaveLength(1));
    expect(result.current.spellbook?.available).toHaveLength(1);
    expect(result.current.spellbook?.available[0].prepared).toBe(true);
    expect(result.current.spellbook?.prepared[0].prepared).toBe(true);
    act(() => resolveWrite());
  });

  // Rewritten per Amendment A1 / rulings R3, same reason as above: rollback
  // restores the snapshot, it doesn't leave `available` shrunk.
  it("rolls the move back when the request fails", async () => {
    vi.mocked(service.getSpellbook).mockResolvedValue(spellbook({ available: [entry()] }));
    vi.mocked(service.prepareSpell).mockRejectedValue(new Error("rejected"));

    const { result } = renderHook(() => useSpellbook(1, 2, 3));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => {
      await result.current.prepareSpell(7, 1);
    });

    expect(result.current.spellbook?.available).toHaveLength(1);
    expect(result.current.spellbook?.available[0].prepared).toBe(false);
    expect(result.current.spellbook?.prepared).toHaveLength(0);
    expect(result.current.error).toBeTruthy();
  });

  // R3: two entries for the same spell under different classes (the
  // Cleric/Wizard case) flip independently -- matching is by
  // (spell.id, classId), never spell.id alone.
  it("flips two entries for the same spell under different classes independently", async () => {
    const wizardEntry = entry({ classId: 1, className: "Wizard" });
    const clericEntry = entry({ classId: 2, className: "Cleric" });
    vi.mocked(service.getSpellbook).mockResolvedValue(
      spellbook({
        classes: [wizardClass(), wizardClass({ classId: 2, className: "Cleric", spellcastingAbility: "WIS" })],
        available: [wizardEntry, clericEntry],
      }),
    );
    // Never resolves: keeps the optimistic state observable without the
    // reconcile reload overwriting it mid-test.
    vi.mocked(service.prepareSpell).mockReturnValue(new Promise<void>(() => {}));

    const { result } = renderHook(() => useSpellbook(1, 2, 3));
    await waitFor(() => expect(result.current.loading).toBe(false));

    act(() => {
      void result.current.prepareSpell(7, 1);
    });

    await waitFor(() => expect(result.current.spellbook?.prepared).toHaveLength(1));
    const available = result.current.spellbook?.available ?? [];
    expect(available.find((e) => e.classId === 1)?.prepared).toBe(true);
    expect(available.find((e) => e.classId === 2)?.prepared).toBe(false);
  });

  // R3: a successful write must trigger a silent re-fetch (no `loading`
  // spinner) so the server stays authoritative -- e.g. for a legacy
  // class-less prepared row whose spell is also list-backed.
  it("silently re-fetches the spellbook after a successful write", async () => {
    vi.mocked(service.getSpellbook).mockResolvedValue(spellbook({ available: [entry()] }));
    vi.mocked(service.prepareSpell).mockResolvedValue(undefined);

    const { result } = renderHook(() => useSpellbook(1, 2, 3));
    await waitFor(() => expect(result.current.loading).toBe(false));
    vi.mocked(service.getSpellbook).mockClear();

    await act(async () => {
      await result.current.prepareSpell(7, 1);
    });

    expect(service.getSpellbook).toHaveBeenCalledTimes(1);
    // No flicker: loading never flips back to true for the reconcile.
    expect(result.current.loading).toBe(false);
  });

  // Rulings R4: the `inFlight` ref must stay set until the reconcile
  // re-fetch has finished, not just until the write returns -- otherwise a
  // second click can race the reload.
  it("drops a second click while the post-write reconcile re-fetch is still pending", async () => {
    vi.mocked(service.getSpellbook).mockResolvedValueOnce(spellbook({ available: [entry()] }));
    vi.mocked(service.prepareSpell).mockResolvedValue(undefined);
    let resolveReload: (sb: Spellbook) => void = () => {};
    vi.mocked(service.getSpellbook).mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          resolveReload = resolve;
        }),
    );

    const { result } = renderHook(() => useSpellbook(1, 2, 3));
    await waitFor(() => expect(result.current.loading).toBe(false));

    act(() => {
      void result.current.prepareSpell(7, 1);
    });
    await waitFor(() => expect(service.prepareSpell).toHaveBeenCalledTimes(1));

    // The write already resolved; the reconcile re-fetch is still pending.
    // A second click now must be dropped, not queued.
    act(() => {
      void result.current.prepareSpell(7, 1);
    });
    expect(service.prepareSpell).toHaveBeenCalledTimes(1);

    await act(async () => {
      resolveReload(spellbook({ available: [entry({ prepared: true })], prepared: [entry({ prepared: true })] }));
    });

    expect(service.prepareSpell).toHaveBeenCalledTimes(1);
    expect(result.current.pendingSpellId).toBeNull();
  });

  // Reviewer-flagged bug: applyOptimisticPrepared must be idempotent.
  // `inFlight` only stops *concurrent* clicks -- a second click on stale UI
  // after the first write (and its reconcile) has already finished must not
  // double-apply the transition: no duplicate `prepared` entry, no
  // double-counted budget.
  it("does not duplicate a prepared entry when preparing an already-prepared spell again", async () => {
    const preparedEntry = entry({ prepared: true });
    vi.mocked(service.getSpellbook).mockResolvedValue(
      spellbook({
        classes: [wizardClass({ preparedSpells: 1 })],
        available: [preparedEntry],
        prepared: [preparedEntry],
      }),
    );
    // Never resolves: keeps the optimistic (non-)update observable.
    vi.mocked(service.prepareSpell).mockReturnValue(new Promise<void>(() => {}));

    const { result } = renderHook(() => useSpellbook(1, 2, 3));
    await waitFor(() => expect(result.current.loading).toBe(false));

    act(() => {
      void result.current.prepareSpell(7, 1);
    });
    await waitFor(() => expect(service.prepareSpell).toHaveBeenCalledTimes(1));

    expect(result.current.spellbook?.prepared).toHaveLength(1);
    expect(result.current.spellbook?.classes[0].preparedSpells).toBe(1);
  });

  it("does not decrement the budget below zero when unpreparing a spell that isn't prepared", async () => {
    vi.mocked(service.getSpellbook).mockResolvedValue(
      spellbook({
        classes: [wizardClass({ preparedSpells: 0 })],
        available: [entry({ prepared: false })],
        prepared: [],
      }),
    );
    // Never resolves: keeps the optimistic (non-)update observable.
    vi.mocked(service.unprepareSpell).mockReturnValue(new Promise<void>(() => {}));

    const { result } = renderHook(() => useSpellbook(1, 2, 3));
    await waitFor(() => expect(result.current.loading).toBe(false));

    act(() => {
      void result.current.unprepareSpell(7, 1);
    });
    await waitFor(() => expect(service.unprepareSpell).toHaveBeenCalledTimes(1));

    expect(result.current.spellbook?.classes[0].preparedSpells).toBe(0);
    expect(result.current.spellbook?.prepared).toHaveLength(0);
  });

  it("does not set state after unmount", async () => {
    const errorSpy = vi.spyOn(console, "error").mockImplementation(() => {});
    vi.mocked(service.getSpellbook).mockImplementation(
      () => new Promise((resolve) => setTimeout(() => resolve(spellbook()), 20)),
    );

    const { unmount } = renderHook(() => useSpellbook(1, 2, 3));
    unmount();
    await new Promise((resolve) => setTimeout(resolve, 40));

    expect(errorSpy).not.toHaveBeenCalled();
    errorSpy.mockRestore();
  });
});
