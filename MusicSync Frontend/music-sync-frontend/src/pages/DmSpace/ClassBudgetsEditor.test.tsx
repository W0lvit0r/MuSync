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
});
