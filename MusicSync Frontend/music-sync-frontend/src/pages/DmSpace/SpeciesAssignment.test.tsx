import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import SpeciesAssignment from "./SpeciesAssignment";
import { SpeciesDTO, SpeciesEntryDTO } from "@/types/SpeciesTypes";

function species(overrides: Partial<SpeciesDTO>): SpeciesDTO {
  return {
    id: 1, campaignId: 7, parentId: null, name: "x", description: null, sizes: [], creatureType: null,
    spellcastingAbilities: [], leaf: true, features: [], subspecies: [], ...overrides,
  };
}

const TREE = [
  species({ id: 1, name: "Halfling (Nox)", leaf: false, subspecies: [species({ id: 2, parentId: 1, name: "Lightfoot (Nox)" })] }),
  species({ id: 3, name: "Goblin (Nox)" }),
];

function entry(overrides: Partial<SpeciesEntryDTO>): SpeciesEntryDTO {
  return {
    characterId: 9, characterName: "Pip", species: "Lightfoot Halfling", speciesId: null,
    linkedSpeciesName: null, speciesSpellcastingAbility: null, ...overrides,
  };
}

describe("SpeciesAssignment", () => {
  it("offers leaves only, labelled with their parent, and links on change", async () => {
    const onAssign = vi.fn().mockResolvedValue(undefined);
    render(<SpeciesAssignment entries={[entry({})]} species={TREE} onAssign={onAssign} />);

    const select = screen.getByLabelText("Species for Pip");
    expect(screen.queryByRole("option", { name: "Halfling (Nox)" })).toBeNull();
    expect(screen.getByRole("option", { name: "Halfling (Nox) › Lightfoot (Nox)" })).toBeInTheDocument();

    fireEvent.change(select, { target: { value: "2" } });
    await waitFor(() => expect(onAssign).toHaveBeenCalledWith(9, 2));
  });

  it("shows the imported text while unlinked and the chosen ability once linked", () => {
    const { rerender } = render(<SpeciesAssignment entries={[entry({})]} species={TREE} onAssign={vi.fn()} />);
    expect(screen.getByText("Imported: Lightfoot Halfling")).toBeInTheDocument();

    rerender(
      <SpeciesAssignment
        entries={[entry({ speciesId: 2, linkedSpeciesName: "Lightfoot (Nox)", speciesSpellcastingAbility: "CHA" })]}
        species={TREE}
        onAssign={vi.fn()}
      />,
    );
    expect(screen.queryByText("Imported: Lightfoot Halfling")).toBeNull();
    expect(screen.getByText("Spellcasting: CHA")).toBeInTheDocument();
  });

  it("clears the link and shows server errors", async () => {
    const onAssign = vi.fn().mockRejectedValue(new Error("Halfling (Nox) is a parent species"));
    render(<SpeciesAssignment entries={[entry({ speciesId: 2, linkedSpeciesName: "Lightfoot (Nox)" })]} species={TREE} onAssign={onAssign} />);

    fireEvent.change(screen.getByLabelText("Species for Pip"), { target: { value: "" } });

    await waitFor(() => expect(onAssign).toHaveBeenCalledWith(9, null));
    expect(await screen.findByText("Halfling (Nox) is a parent species")).toBeInTheDocument();
  });

  it("shows the entries loading state instead of the empty-state text", () => {
    render(<SpeciesAssignment entries={[]} species={TREE} onAssign={vi.fn()} loading />);

    expect(screen.getByText("Loading...")).toBeInTheDocument();
    expect(screen.queryByText("No characters in this campaign yet.")).toBeNull();
  });

  it("shows the entries load error instead of the empty-state text", () => {
    render(
      <SpeciesAssignment entries={[]} species={TREE} onAssign={vi.fn()} error="Failed to load characters." />,
    );

    expect(screen.getByText("Failed to load characters.")).toBeInTheDocument();
    expect(screen.queryByText("No characters in this campaign yet.")).toBeNull();
  });
});
