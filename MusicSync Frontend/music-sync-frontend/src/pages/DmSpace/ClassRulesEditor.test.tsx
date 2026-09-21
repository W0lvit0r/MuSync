import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, within } from "@testing-library/react";
import ClassRulesEditor from "./ClassRulesEditor";
import { ClassDTO } from "@/types/ClassesTypes";

function cls(overrides: Partial<ClassDTO> = {}): ClassDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Blood Hunter",
    casterProgression: null,
    hitDie: null,
    mainAbilities: [],
    replacesClassId: null,
    budgets: [],
    features: [],
    ...overrides,
  };
}

describe("ClassRulesEditor", () => {
  it("offers every hit die plus an empty option while the class has none", () => {
    render(<ClassRulesEditor cls={cls()} onSave={vi.fn()} />);
    const select = screen.getByLabelText(/hit die/i);
    expect(select).toHaveValue("");
    expect(within(select).getAllByRole("option").map((o) => o.textContent)).toEqual([
      "—", "D4", "D6", "D8", "D10", "D12", "D20",
    ]);
  });

  it("drops the empty hit-die option once the class has a hit die", () => {
    render(<ClassRulesEditor cls={cls({ hitDie: "D10" })} onSave={vi.fn()} />);
    const select = screen.getByLabelText(/hit die/i);
    expect(select).toHaveValue("D10");
    expect(within(select).queryByRole("option", { name: "—" })).toBeNull();
  });

  it("shows a checkbox per main ability, checked for the class's abilities", () => {
    render(<ClassRulesEditor cls={cls({ mainAbilities: ["STR", "WIS"] })} onSave={vi.fn()} />);
    for (const ability of ["STR", "DEX", "CON", "INT", "WIS", "CHA"]) {
      const box = screen.getByRole("checkbox", { name: ability });
      expect(box).toHaveProperty("checked", ability === "STR" || ability === "WIS");
    }
  });

  it("defaults a class with no progression to non-caster and labels every option", () => {
    render(<ClassRulesEditor cls={cls()} onSave={vi.fn()} />);
    const select = screen.getByLabelText(/caster progression/i);
    expect(select).toHaveValue("NONE");
    expect(within(select).getAllByRole("option").map((o) => o.textContent)).toEqual([
      "Non-caster",
      "Full caster (Bard, Cleric, Druid, Sorcerer, Wizard)",
      "Half caster (Paladin, Ranger)",
      "Half caster, rounded up (Artificer)",
      "Third caster (Eldritch Knight, Arcane Trickster)",
      "Pact Magic (Warlock)",
    ]);
  });

  it("sends only the name when saved untouched", () => {
    const onSave = vi.fn().mockResolvedValue(undefined);
    render(<ClassRulesEditor cls={cls({ casterProgression: "HALF" })} onSave={onSave} />);
    fireEvent.click(screen.getByRole("button", { name: "Save Rules" }));
    expect(onSave).toHaveBeenCalledWith({ name: "Blood Hunter" });
  });

  it("sends every rules field after a change", () => {
    const onSave = vi.fn().mockResolvedValue(undefined);
    render(<ClassRulesEditor cls={cls({ mainAbilities: ["STR"] })} onSave={onSave} />);
    fireEvent.change(screen.getByLabelText(/hit die/i), { target: { value: "D10" } });
    fireEvent.click(screen.getByRole("checkbox", { name: "WIS" }));
    fireEvent.click(screen.getByRole("checkbox", { name: "STR" }));
    fireEvent.change(screen.getByLabelText(/caster progression/i), {
      target: { value: "HALF" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Save Rules" }));
    expect(onSave).toHaveBeenCalledWith({
      name: "Blood Hunter",
      casterProgression: "HALF",
      hitDie: "D10",
      mainAbilities: ["WIS"],
    });
  });

  it("keeps main abilities in canonical order regardless of click order", () => {
    const onSave = vi.fn().mockResolvedValue(undefined);
    render(<ClassRulesEditor cls={cls()} onSave={onSave} />);
    fireEvent.click(screen.getByRole("checkbox", { name: "CHA" }));
    fireEvent.click(screen.getByRole("checkbox", { name: "DEX" }));
    fireEvent.click(screen.getByRole("button", { name: "Save Rules" }));
    expect(onSave).toHaveBeenCalledWith(
      expect.objectContaining({ mainAbilities: ["DEX", "CHA"] }),
    );
  });

  it("shows the error text when the save is rejected", async () => {
    const onSave = vi.fn().mockRejectedValue(new Error("Failed to save class rules."));
    render(<ClassRulesEditor cls={cls()} onSave={onSave} />);
    fireEvent.click(screen.getByRole("button", { name: "Save Rules" }));
    expect(await screen.findByText("Failed to save class rules.")).toBeInTheDocument();
  });
});
