import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import SpeciesFieldsEditor, { SpeciesFieldsValue } from "./SpeciesFieldsEditor";

const VALUE: SpeciesFieldsValue = { sizes: ["SMALL"], creatureType: "HUMANOID", spellcastingAbilities: [], description: "" };

describe("SpeciesFieldsEditor", () => {
  it("toggles sizes and abilities and picks a creature type", () => {
    const onChange = vi.fn();
    render(<SpeciesFieldsEditor value={VALUE} onChange={onChange} />);

    fireEvent.click(screen.getByRole("checkbox", { name: "MEDIUM" }));
    expect(onChange).toHaveBeenLastCalledWith({ ...VALUE, sizes: ["SMALL", "MEDIUM"] });

    fireEvent.click(screen.getByRole("checkbox", { name: "SMALL" }));
    expect(onChange).toHaveBeenLastCalledWith({ ...VALUE, sizes: [] });

    fireEvent.click(screen.getByRole("checkbox", { name: "CHA" }));
    expect(onChange).toHaveBeenLastCalledWith({ ...VALUE, spellcastingAbilities: ["CHA"] });

    fireEvent.change(screen.getByLabelText("Creature type"), { target: { value: "FEY" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...VALUE, creatureType: "FEY" });

    fireEvent.change(screen.getByLabelText("Creature type"), { target: { value: "" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...VALUE, creatureType: null });
  });
});
