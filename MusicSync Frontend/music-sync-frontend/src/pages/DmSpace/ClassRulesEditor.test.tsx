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
    savingThrowProficiencies: [],
    spellcastingAbility: null,
    replacesClassId: null,
    budgets: [],
    features: [],
    ...overrides,
  };
}

const main = () => within(screen.getByRole("group", { name: "Main abilities" }));
const saves = () => within(screen.getByRole("group", { name: "Saving throws (max 2)" }));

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
      const box = main().getByRole("checkbox", { name: ability });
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
    fireEvent.click(main().getByRole("checkbox", { name: "WIS" }));
    fireEvent.click(main().getByRole("checkbox", { name: "STR" }));
    fireEvent.change(screen.getByLabelText(/caster progression/i), {
      target: { value: "HALF" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Save Rules" }));
    expect(onSave).toHaveBeenCalledWith({
      name: "Blood Hunter",
      casterProgression: "HALF",
      hitDie: "D10",
      mainAbilities: ["WIS"],
      savingThrowProficiencies: [],
    });
  });

  it("keeps main abilities in canonical order regardless of click order", () => {
    const onSave = vi.fn().mockResolvedValue(undefined);
    render(<ClassRulesEditor cls={cls()} onSave={onSave} />);
    fireEvent.click(main().getByRole("checkbox", { name: "CHA" }));
    fireEvent.click(main().getByRole("checkbox", { name: "DEX" }));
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

  it("shows saving-throw checkboxes checked for the class's proficiencies", () => {
    render(
      <ClassRulesEditor cls={cls({ savingThrowProficiencies: ["WIS", "CHA"] })} onSave={vi.fn()} />,
    );
    for (const ability of ["STR", "DEX", "CON", "INT", "WIS", "CHA"]) {
      expect(saves().getByRole("checkbox", { name: ability })).toHaveProperty(
        "checked",
        ability === "WIS" || ability === "CHA",
      );
    }
  });

  it("disables the remaining saving-throw checkboxes while two are checked", () => {
    render(<ClassRulesEditor cls={cls()} onSave={vi.fn()} />);
    fireEvent.click(saves().getByRole("checkbox", { name: "WIS" }));
    expect(saves().getByRole("checkbox", { name: "CHA" })).not.toBeDisabled();
    fireEvent.click(saves().getByRole("checkbox", { name: "CHA" }));
    expect(saves().getByRole("checkbox", { name: "STR" })).toBeDisabled();
    // The checked ones stay enabled so one can be unchecked.
    expect(saves().getByRole("checkbox", { name: "WIS" })).not.toBeDisabled();
    fireEvent.click(saves().getByRole("checkbox", { name: "WIS" }));
    expect(saves().getByRole("checkbox", { name: "STR" })).not.toBeDisabled();
  });

  it("offers a spellcasting ability select with an empty option and six abilities", () => {
    render(<ClassRulesEditor cls={cls()} onSave={vi.fn()} />);
    const select = screen.getByLabelText(/spellcasting ability/i);
    expect(select).toHaveValue("");
    expect(within(select).getAllByRole("option").map((o) => o.textContent)).toEqual([
      "—", "STR", "DEX", "CON", "INT", "WIS", "CHA",
    ]);
  });

  it("saves saving throws and spellcasting ability", () => {
    const onSave = vi.fn().mockResolvedValue(undefined);
    render(<ClassRulesEditor cls={cls()} onSave={onSave} />);
    fireEvent.click(saves().getByRole("checkbox", { name: "CHA" }));
    fireEvent.click(saves().getByRole("checkbox", { name: "WIS" }));
    fireEvent.change(screen.getByLabelText(/spellcasting ability/i), { target: { value: "WIS" } });
    fireEvent.click(screen.getByRole("button", { name: "Save Rules" }));
    expect(onSave).toHaveBeenCalledWith(
      expect.objectContaining({
        savingThrowProficiencies: ["WIS", "CHA"],
        spellcastingAbility: "WIS",
      }),
    );
  });
});
