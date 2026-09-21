import { describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import SpellFilters from "./SpellFilters";
import { EMPTY_SPELL_FILTERS } from "./spellsUtils";

describe("SpellFilters", () => {
  it("typing a name calls onChange with the new name", () => {
    const onChange = vi.fn();
    render(<SpellFilters value={EMPTY_SPELL_FILTERS} onChange={onChange} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Fire" } });

    expect(onChange).toHaveBeenCalledWith({ ...EMPTY_SPELL_FILTERS, name: "Fire" });
  });

  // R6 (Critical trap): Number("") is 0, and 0 is Cantrip. The empty option
  // must map to null explicitly, never fall through Number().
  it("choosing 'Cantrip' calls onChange with level: 0, not null", () => {
    const onChange = vi.fn();
    render(<SpellFilters value={EMPTY_SPELL_FILTERS} onChange={onChange} />);

    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "0" } });

    expect(onChange).toHaveBeenCalledWith({ ...EMPTY_SPELL_FILTERS, level: 0 });
    expect(onChange.mock.calls[0][0].level).not.toBeNull();
  });

  it("choosing level 3 calls onChange with level: 3 as a number, not a string", () => {
    const onChange = vi.fn();
    render(<SpellFilters value={EMPTY_SPELL_FILTERS} onChange={onChange} />);

    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "3" } });

    const call = onChange.mock.calls[0][0];
    expect(call.level).toBe(3);
    expect(typeof call.level).toBe("number");
  });

  it("clearing the level select after it was set calls onChange with level: null, not 0", () => {
    const onChange = vi.fn();
    render(<SpellFilters value={{ ...EMPTY_SPELL_FILTERS, level: 3 }} onChange={onChange} />);

    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "" } });

    expect(onChange).toHaveBeenCalledWith({ ...EMPTY_SPELL_FILTERS, level: null });
    expect(onChange.mock.calls[0][0].level).toBeNull();
  });

  it("clearing the casting-time select calls onChange with castingTime: null", () => {
    const onChange = vi.fn();
    render(<SpellFilters value={{ ...EMPTY_SPELL_FILTERS, castingTime: "ACTION" }} onChange={onChange} />);

    fireEvent.change(screen.getByLabelText("Casting Time"), { target: { value: "" } });

    expect(onChange).toHaveBeenCalledWith({ ...EMPTY_SPELL_FILTERS, castingTime: null });
  });

  it("choosing a casting time calls onChange with that value, not an empty string", () => {
    const onChange = vi.fn();
    render(<SpellFilters value={EMPTY_SPELL_FILTERS} onChange={onChange} />);

    fireEvent.change(screen.getByLabelText("Casting Time"), { target: { value: "BONUS_ACTION" } });

    expect(onChange).toHaveBeenCalledWith({ ...EMPTY_SPELL_FILTERS, castingTime: "BONUS_ACTION" });
  });

  it("clearing the school select calls onChange with school: null", () => {
    const onChange = vi.fn();
    render(<SpellFilters value={{ ...EMPTY_SPELL_FILTERS, school: "EVOCATION" }} onChange={onChange} />);

    fireEvent.change(screen.getByLabelText("School"), { target: { value: "" } });

    expect(onChange).toHaveBeenCalledWith({ ...EMPTY_SPELL_FILTERS, school: null });
  });

  it("choosing a school calls onChange with that value", () => {
    const onChange = vi.fn();
    render(<SpellFilters value={EMPTY_SPELL_FILTERS} onChange={onChange} />);

    fireEvent.change(screen.getByLabelText("School"), { target: { value: "ILLUSION" } });

    expect(onChange).toHaveBeenCalledWith({ ...EMPTY_SPELL_FILTERS, school: "ILLUSION" });
  });
});
