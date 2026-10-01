import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor, within } from "@testing-library/react";
import ClassReplacesPicker from "./ClassReplacesPicker";
import { ClassDTO } from "@/types/ClassesTypes";

function cls(overrides: Partial<ClassDTO>): ClassDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Cleric (Homebrew)",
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

const GLOBALS = [
  cls({ id: 2, campaignId: null, name: "Barbarian" }),
  cls({ id: 3, campaignId: null, name: "Cleric" }),
];

describe("ClassReplacesPicker", () => {
  it("offers None plus every global class, showing the current link", () => {
    render(
      <ClassReplacesPicker cls={cls({ replacesClassId: 3 })} globals={GLOBALS} onSave={vi.fn()} />,
    );
    const select = screen.getByLabelText("Replaces SRD class") as HTMLSelectElement;
    const options = within(select).getAllByRole("option").map((o) => o.textContent);
    expect(options).toEqual(["None", "Barbarian", "Cleric"]);
    expect(select.value).toBe("3");
  });

  it("saves the chosen global class on change", async () => {
    const onSave = vi.fn().mockResolvedValue(undefined);
    render(<ClassReplacesPicker cls={cls({})} globals={GLOBALS} onSave={onSave} />);
    fireEvent.change(screen.getByLabelText("Replaces SRD class"), { target: { value: "3" } });
    await waitFor(() => expect(onSave).toHaveBeenCalledWith(3));
  });

  it("clears the link when None is chosen", async () => {
    const onSave = vi.fn().mockResolvedValue(undefined);
    render(
      <ClassReplacesPicker cls={cls({ replacesClassId: 3 })} globals={GLOBALS} onSave={onSave} />,
    );
    fireEvent.change(screen.getByLabelText("Replaces SRD class"), { target: { value: "" } });
    await waitFor(() => expect(onSave).toHaveBeenCalledWith(null));
  });

  it("shows the backend's rejection inline", async () => {
    const onSave = vi
      .fn()
      .mockRejectedValue(new Error("'Priest' already replaces Cleric in this campaign"));
    render(<ClassReplacesPicker cls={cls({})} globals={GLOBALS} onSave={onSave} />);
    fireEvent.change(screen.getByLabelText("Replaces SRD class"), { target: { value: "3" } });
    expect(
      await screen.findByText("'Priest' already replaces Cleric in this campaign"),
    ).toBeInTheDocument();
  });
});
