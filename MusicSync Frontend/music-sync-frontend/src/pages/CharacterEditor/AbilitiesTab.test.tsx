import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import AbilitiesTab from "./AbilitiesTab";
import { emptyDraft } from "./validateDraft";
import type { ScorePreview } from "./scorePreview";
import type { Ability } from "@/types/CharacterSheetTypes";

const ABILITY_KEYS: Ability[] = ["STR", "DEX", "CON", "INT", "WIS", "CHA"];

// Previews without any increase: the total is the base.
function plainPreviews(abilities: Record<Ability, number | null>): Record<Ability, ScorePreview> {
  const result = {} as Record<Ability, ScorePreview>;
  for (const a of ABILITY_KEYS) result[a] = { base: abilities[a], parts: [], total: abilities[a], capped: false };
  return result;
}

const LABELS = ["Strength", "Dexterity", "Constitution", "Intelligence", "Wisdom", "Charisma"];

describe("AbilitiesTab", () => {
  it("shows six score inputs from 1 to 20 with their modifier", () => {
    const draft = { ...emptyDraft(), abilities: { ...emptyDraft().abilities, STR: 14, DEX: 8 } };
    render(<AbilitiesTab draft={draft} previews={plainPreviews(draft.abilities)} errors={[]} onChange={vi.fn()} />);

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
    render(<AbilitiesTab draft={draft} previews={plainPreviews(draft.abilities)} errors={[]} onChange={onChange} />);

    fireEvent.change(screen.getByLabelText("Wisdom"), { target: { value: "12" } });
    expect(onChange).toHaveBeenLastCalledWith({ abilities: { ...draft.abilities, WIS: 12 } });

    fireEvent.change(screen.getByLabelText("Strength"), { target: { value: "" } });
    expect(onChange).toHaveBeenLastCalledWith({ abilities: { ...draft.abilities, STR: null } });
  });

  it("shows an error per ability", () => {
    render(
      <AbilitiesTab
        draft={emptyDraft()}
        previews={plainPreviews(emptyDraft().abilities)}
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

  it("showsThePartsAndTheTotal", () => {
    const draft = { ...emptyDraft(), abilities: { ...emptyDraft().abilities, CON: 14 } };
    const previews = plainPreviews(draft.abilities);
    previews.CON = {
      base: 14,
      parts: [
        { label: "Hill Dwarf", amount: 2 },
        { label: "Fighter level 4", amount: 1 },
        { label: "Imported adjustment", amount: -2 },
      ],
      total: 15,
      capped: false,
    };
    render(<AbilitiesTab draft={draft} previews={previews} errors={[]} onChange={vi.fn()} />);

    expect(screen.getByLabelText("Constitution")).toHaveValue(14);
    expect(screen.getByText("Hill Dwarf +2")).toBeInTheDocument();
    expect(screen.getByText("Fighter level 4 +1")).toBeInTheDocument();
    expect(screen.getByText("Imported adjustment −2")).toBeInTheDocument();
    expect(screen.getByTestId("modifier-CON")).toHaveTextContent("15 (+2)");
    expect(screen.queryByText("capped at 20")).not.toBeInTheDocument();
  });

  it("showsCappedAtTwenty", () => {
    const draft = { ...emptyDraft(), abilities: { ...emptyDraft().abilities, CON: 19 } };
    const previews = plainPreviews(draft.abilities);
    previews.CON = {
      base: 19,
      parts: [{ label: "Hill Dwarf", amount: 2 }, { label: "Maximum 20", amount: -1 }],
      total: 20,
      capped: true,
    };
    render(<AbilitiesTab draft={draft} previews={previews} errors={[]} onChange={vi.fn()} />);

    expect(screen.getByText("Maximum 20 −1")).toBeInTheDocument();
    expect(screen.getByTestId("modifier-CON")).toHaveTextContent("20 (+5)");
    expect(screen.getByText("capped at 20")).toBeInTheDocument();
  });

  it("withoutPartsItLooksAsBefore", () => {
    const draft = { ...emptyDraft(), abilities: { ...emptyDraft().abilities, STR: 14 } };
    render(<AbilitiesTab draft={draft} previews={plainPreviews(draft.abilities)} errors={[]} onChange={vi.fn()} />);

    expect(screen.getByTestId("modifier-STR")).toHaveTextContent("14 (+2)");
    expect(screen.queryByTestId("parts-STR")).not.toBeInTheDocument();
    expect(screen.queryByText("capped at 20")).not.toBeInTheDocument();
  });
});
