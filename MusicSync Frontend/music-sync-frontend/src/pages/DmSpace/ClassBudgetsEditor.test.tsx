import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import ClassBudgetsEditor from "./ClassBudgetsEditor";
import { ClassDTO } from "@/types/ClassesTypes";

function cls(overrides: Partial<ClassDTO> = {}): ClassDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Blood Hunter",
    casterProgression: "HALF",
    hitDie: "D10",
    mainAbilities: [],
    savingThrowProficiencies: [],
    spellcastingAbility: null,
    replacesClassId: null,
    budgets: [
      { classLevel: 1, cantripsKnown: 2, spellsKnown: null },
      { classLevel: 2, cantripsKnown: 2, spellsKnown: 3 },
    ],
    features: [],
    ...overrides,
  };
}

describe("ClassBudgetsEditor", () => {
  it("shows levels 1-20 with the class's rows filled in and blanks elsewhere", () => {
    render(<ClassBudgetsEditor cls={cls()} onSave={vi.fn()} />);
    for (let level = 1; level <= 20; level++) {
      expect(screen.getByLabelText(`Level ${level} cantrips`)).toBeInTheDocument();
      expect(screen.getByLabelText(`Level ${level} spells`)).toBeInTheDocument();
    }
    expect(screen.queryByLabelText("Level 21 cantrips")).toBeNull();
    expect(screen.getByLabelText("Level 1 cantrips")).toHaveValue(2);
    expect(screen.getByLabelText("Level 1 spells")).toHaveValue(null);
    expect(screen.getByLabelText("Level 2 spells")).toHaveValue(3);
    expect(screen.getByLabelText("Level 3 cantrips")).toHaveValue(null);
  });

  it("saves only the non-blank levels, with a blank cell sent as null", () => {
    const onSave = vi.fn().mockResolvedValue(undefined);
    render(<ClassBudgetsEditor cls={cls()} onSave={onSave} />);
    fireEvent.change(screen.getByLabelText("Level 5 spells"), { target: { value: "4" } });
    fireEvent.change(screen.getByLabelText("Level 2 cantrips"), { target: { value: "" } });
    fireEvent.click(screen.getByRole("button", { name: "Save Budgets" }));
    expect(onSave).toHaveBeenCalledWith([
      { classLevel: 1, cantripsKnown: 2, spellsKnown: null },
      { classLevel: 2, cantripsKnown: null, spellsKnown: 3 },
      { classLevel: 5, cantripsKnown: null, spellsKnown: 4 },
    ]);
  });

  it("omits a level the DM blanks out entirely", () => {
    const onSave = vi.fn().mockResolvedValue(undefined);
    render(<ClassBudgetsEditor cls={cls()} onSave={onSave} />);
    fireEvent.change(screen.getByLabelText("Level 1 cantrips"), { target: { value: "" } });
    fireEvent.click(screen.getByRole("button", { name: "Save Budgets" }));
    expect(onSave).toHaveBeenCalledWith([
      { classLevel: 2, cantripsKnown: 2, spellsKnown: 3 },
    ]);
  });

  it("shows the error text when the save is rejected", async () => {
    const onSave = vi.fn().mockRejectedValue(new Error("Failed to save budgets."));
    render(<ClassBudgetsEditor cls={cls()} onSave={onSave} />);
    fireEvent.click(screen.getByRole("button", { name: "Save Budgets" }));
    expect(await screen.findByText("Failed to save budgets.")).toBeInTheDocument();
  });

  // The number inputs' own min/step only discourage bad input in a browser
  // UI -- they don't stop a value like "1.5" or "-1" from reaching state
  // (fireEvent.change bypasses the browser's own input validation entirely,
  // the same way a user pasting text would), so this pins the app-level
  // guard that actually rejects it.
  it("rejects a fractional value on save instead of calling onSave", () => {
    const onSave = vi.fn();
    render(<ClassBudgetsEditor cls={cls()} onSave={onSave} />);
    fireEvent.change(screen.getByLabelText("Level 5 cantrips"), { target: { value: "1.5" } });
    fireEvent.click(screen.getByRole("button", { name: "Save Budgets" }));
    expect(screen.getByText("Budgets must be whole numbers of 0 or more.")).toBeInTheDocument();
    expect(onSave).not.toHaveBeenCalled();
  });

  it("rejects a negative value on save instead of calling onSave", () => {
    const onSave = vi.fn();
    render(<ClassBudgetsEditor cls={cls()} onSave={onSave} />);
    fireEvent.change(screen.getByLabelText("Level 5 spells"), { target: { value: "-1" } });
    fireEvent.click(screen.getByRole("button", { name: "Save Budgets" }));
    expect(screen.getByText("Budgets must be whole numbers of 0 or more.")).toBeInTheDocument();
    expect(onSave).not.toHaveBeenCalled();
  });

  // A caller (SubclassDetail) that hasn't yet loaded a subclass's real rows
  // must be able to gate the Save action so a click can't PUT a blank []
  // and wipe rows that exist server-side but haven't arrived in props yet.
  it("disables Save when the disabled prop is set, without touching the inputs", () => {
    const onSave = vi.fn();
    render(<ClassBudgetsEditor cls={cls()} onSave={onSave} disabled />);
    expect(screen.getByRole("button", { name: "Save Budgets" })).toBeDisabled();
    expect(screen.getByLabelText("Level 1 cantrips")).not.toBeDisabled();
    fireEvent.click(screen.getByRole("button", { name: "Save Budgets" }));
    expect(onSave).not.toHaveBeenCalled();
  });

  it("defaults to enabled when the disabled prop is omitted", () => {
    render(<ClassBudgetsEditor cls={cls()} onSave={vi.fn()} />);
    expect(screen.getByRole("button", { name: "Save Budgets" })).not.toBeDisabled();
  });
});
