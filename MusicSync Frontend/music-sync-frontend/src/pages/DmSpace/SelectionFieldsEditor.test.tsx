import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import SelectionFieldsEditor from "./SelectionFieldsEditor";
import { SelectionFieldsValue, defaultSelectionFields } from "./selectionFields";

const CLASSES = [{ id: 4, name: "Wizard" }];

function renderEditor(value: SelectionFieldsValue, typeLocked = false, featMode = true) {
  const onChange = vi.fn();
  render(
    <SelectionFieldsEditor
      value={value}
      onChange={onChange}
      typeLocked={typeLocked}
      classes={CLASSES}
      featMode={featMode}
    />,
  );
  return onChange;
}

describe("SelectionFieldsEditor", () => {
  it("switches the type", () => {
    const v = defaultSelectionFields();
    const onChange = renderEditor(v);
    fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "ABILITY" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, selectionType: "ABILITY" });
  });

  it("edits the ability chips, purpose and repeat flag", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "ABILITY" };
    const onChange = renderEditor(v);

    fireEvent.click(screen.getByRole("button", { name: "CON" }));
    expect(onChange).toHaveBeenLastCalledWith({ ...v, abilities: ["CON"] });
    fireEvent.change(screen.getByLabelText("Purpose"), { target: { value: "SPELLCASTING" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, abilityPurpose: "SPELLCASTING" });
    fireEvent.click(screen.getByLabelText("Allow the same ability twice"));
    expect(onChange).toHaveBeenLastCalledWith({ ...v, allowRepeat: true });
  });

  it("edits the spell filter in feat mode", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "SPELLS" };
    const onChange = renderEditor(v, false, true);

    fireEvent.change(screen.getByLabelText("Spell level"), { target: { value: "1" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, spellLevel: 1 });
    fireEvent.change(screen.getByLabelText("Spell class"), { target: { value: "4" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, spellClassId: 4 });
  });

  it("hides the class picker for a non-feat SPELLS selection (E1 ruling)", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "SPELLS" };
    const onChange = renderEditor(v, false, false);

    expect(screen.queryByLabelText("Spell class")).toBeNull();
    fireEvent.change(screen.getByLabelText("Spell level"), { target: { value: "1" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, spellLevel: 1 });
  });

  it("edits a PROFICIENCY selection's category", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "PROFICIENCY" };
    const onChange = renderEditor(v);

    fireEvent.change(screen.getByLabelText("Category"), { target: { value: "SKILL" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, proficiencyCategory: "SKILL" });
  });

  it("shows a one-line hint for FEAT", () => {
    renderEditor({ ...defaultSelectionFields(), selectionType: "FEAT" });
    expect(screen.getByText("The player picks a feat.")).toBeInTheDocument();
  });

  it("shows a locked type as text (D7)", () => {
    renderEditor({ ...defaultSelectionFields(), selectionType: "ABILITY" }, true);
    expect(screen.queryByLabelText("Selection type")).toBeNull();
    expect(screen.getByText("Ability")).toBeInTheDocument();
  });
});
