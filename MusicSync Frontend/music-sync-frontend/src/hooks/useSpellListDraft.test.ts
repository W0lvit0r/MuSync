import { describe, it, expect, vi } from "vitest";
import { act, renderHook } from "@testing-library/react";
import { useSpellListDraft } from "./useSpellListDraft";
import { SpellListDTO } from "@/types/SpellsTypes";

function list(overrides: Partial<SpellListDTO> = {}): SpellListDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Wizard List",
    globalClasses: [{ id: 3, name: "Wizard" }],
    homebrewClasses: [{ id: 12, name: "Runeblade" }],
    spells: [{ id: 42, name: "Fireball" }],
    ...overrides,
  };
}

function renderDraft(initial: SpellListDTO | null) {
  return renderHook(({ current }) => useSpellListDraft(current), {
    initialProps: { current: initial },
  });
}

describe("useSpellListDraft", () => {
  it("starts from the saved list and is not dirty", () => {
    const { result } = renderDraft(list());

    expect([...result.current.homebrewClassIds]).toEqual([12]);
    expect(result.current.spells).toEqual([{ id: 42, name: "Fireball" }]);
    expect(result.current.isDirty).toBe(false);
  });

  it("tracks class and spell edits separately", () => {
    const { result } = renderDraft(list());

    act(() => {
      result.current.toggleClass(13);
    });
    expect(result.current.classesDirty).toBe(true);
    expect(result.current.spellsDirty).toBe(false);

    act(() => {
      result.current.toggleClass(13);
      result.current.addSpell({ id: 43, name: "Shield" });
    });
    expect(result.current.classesDirty).toBe(false);
    expect(result.current.spellsDirty).toBe(true);
    expect(result.current.isDirty).toBe(true);
  });

  it("ignores adding a spell that is already in the draft", () => {
    const { result } = renderDraft(list());

    act(() => {
      result.current.addSpell({ id: 42, name: "Fireball" });
    });

    expect(result.current.spells).toHaveLength(1);
    expect(result.current.isDirty).toBe(false);
  });

  it("is order-insensitive when comparing spells", () => {
    const { result } = renderDraft(
      list({ spells: [{ id: 42, name: "Fireball" }, { id: 43, name: "Shield" }] }),
    );

    act(() => {
      result.current.removeSpell(42);
      result.current.addSpell({ id: 42, name: "Fireball" });
    });

    expect(result.current.isDirty).toBe(false);
  });

  it("resets when another list is selected", () => {
    const { result, rerender } = renderDraft(list());
    act(() => {
      result.current.removeSpell(42);
    });

    rerender({ current: list({ id: 2, homebrewClasses: [], spells: [{ id: 50, name: "Bless" }] }) });

    expect(result.current.spells).toEqual([{ id: 50, name: "Bless" }]);
    expect([...result.current.homebrewClassIds]).toEqual([]);
    expect(result.current.isDirty).toBe(false);
  });

  it("save sends only the changed parts and keeps global class ids", async () => {
    const { result } = renderDraft(list());
    const saveFn = vi.fn().mockResolvedValue(undefined);
    act(() => {
      result.current.toggleClass(13);
    });

    await act(async () => {
      await result.current.save(saveFn);
    });

    expect(saveFn).toHaveBeenCalledWith({
      classes: { globalClassIds: [3], homebrewClassIds: [12, 13] },
      spellIds: null,
    });
    expect(result.current.saving).toBe(false);
    expect(result.current.saveError).toBeNull();
  });

  it("save sends spell ids when only spells changed", async () => {
    const { result } = renderDraft(list());
    const saveFn = vi.fn().mockResolvedValue(undefined);
    act(() => {
      result.current.addSpell({ id: 43, name: "Shield" });
    });

    await act(async () => {
      await result.current.save(saveFn);
    });

    expect(saveFn).toHaveBeenCalledWith({ classes: null, spellIds: [42, 43] });
  });

  it("save does nothing when nothing changed", async () => {
    const { result } = renderDraft(list());
    const saveFn = vi.fn();

    await act(async () => {
      await result.current.save(saveFn);
    });

    expect(saveFn).not.toHaveBeenCalled();
  });

  it("keeps the draft and exposes the message when saving fails", async () => {
    const { result } = renderDraft(list());
    act(() => {
      result.current.addSpell({ id: 43, name: "Shield" });
    });

    await act(async () => {
      await result.current.save(() => Promise.reject(new Error("one or more ids are null")));
    });

    expect(result.current.saveError).toBe("one or more ids are null");
    expect(result.current.spells).toHaveLength(2);
    expect(result.current.isDirty).toBe(true);
  });

  it("becomes clean once the saved list matches the draft", () => {
    const { result, rerender } = renderDraft(list());
    act(() => {
      result.current.addSpell({ id: 43, name: "Shield" });
    });

    rerender({
      current: list({ spells: [{ id: 42, name: "Fireball" }, { id: 43, name: "Shield" }] }),
    });

    expect(result.current.isDirty).toBe(false);
  });

  it("keeps spell edits when only the saved classes changed", () => {
    const { result, rerender } = renderDraft(list());
    act(() => {
      result.current.toggleClass(13);
      result.current.addSpell({ id: 43, name: "Shield" });
    });

    // The classes PUT landed, the spells PUT failed.
    rerender({
      current: list({ homebrewClasses: [{ id: 12, name: "Runeblade" }, { id: 13, name: "Hexblade" }] }),
    });

    expect(result.current.classesDirty).toBe(false);
    expect(result.current.spellsDirty).toBe(true);
    expect(result.current.spells.map((s) => s.id)).toEqual([42, 43]);
  });

  it("discard restores the saved list", () => {
    const { result } = renderDraft(list());
    act(() => {
      result.current.toggleClass(12);
      result.current.removeSpell(42);
    });

    act(() => {
      result.current.discard();
    });

    expect([...result.current.homebrewClassIds]).toEqual([12]);
    expect(result.current.spells).toEqual([{ id: 42, name: "Fireball" }]);
    expect(result.current.isDirty).toBe(false);
  });

  it("is empty and clean without a list", () => {
    const { result } = renderDraft(null);

    expect(result.current.spells).toEqual([]);
    expect(result.current.isDirty).toBe(false);
  });
});
