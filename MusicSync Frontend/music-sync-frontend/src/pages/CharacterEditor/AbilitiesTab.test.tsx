import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import AbilitiesTab from "./AbilitiesTab";
import { emptyDraft } from "./validateDraft";

const LABELS = ["Strength", "Dexterity", "Constitution", "Intelligence", "Wisdom", "Charisma"];

describe("AbilitiesTab", () => {
  it("shows six score inputs from 1 to 20 with their modifier", () => {
    const draft = { ...emptyDraft(), abilities: { ...emptyDraft().abilities, STR: 14, DEX: 8 } };
    render(<AbilitiesTab draft={draft} errors={[]} onChange={vi.fn()} />);

    for (const label of LABELS) {
      const input = screen.getByLabelText(label);
      expect(input).toHaveAttribute("type", "number");
      expect(input).toHaveAttribute("min", "1");
      expect(input).toHaveAttribute("max", "20");
    }
    expect(screen.getByLabelText("Strength")).toHaveValue(14);
    expect(screen.getByTestId("modifier-STR")).toHaveTextContent("14 (+2)");
    expect(screen.getByTestId("modifier-DEX")).toHaveTextContent("8 (-1)");
    expect(screen.getByTestId("modifier-CHA")).toHaveTextContent("—");
  });

  it("changes one score and clears it when emptied", () => {
    const onChange = vi.fn();
    const draft = { ...emptyDraft(), abilities: { ...emptyDraft().abilities, STR: 14 } };
    render(<AbilitiesTab draft={draft} errors={[]} onChange={onChange} />);

    fireEvent.change(screen.getByLabelText("Wisdom"), { target: { value: "12" } });
    expect(onChange).toHaveBeenLastCalledWith({ abilities: { ...draft.abilities, WIS: 12 } });

    fireEvent.change(screen.getByLabelText("Strength"), { target: { value: "" } });
    expect(onChange).toHaveBeenLastCalledWith({ abilities: { ...draft.abilities, STR: null } });
  });

  it("shows an error per ability", () => {
    render(
      <AbilitiesTab
        draft={emptyDraft()}
        errors={[
          { tab: "ABILITIES", field: "abilities.CON", message: "Enter a score from 1 to 20." },
        ]}
        onChange={vi.fn()}
      />,
    );

    expect(screen.getByLabelText("Constitution")).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByLabelText("Strength")).not.toHaveAttribute("aria-invalid");
    expect(screen.getAllByText("Enter a score from 1 to 20.")).toHaveLength(1);
  });
});
