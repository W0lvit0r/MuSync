import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import SpeciesDetail from "./SpeciesDetail";
import { SpeciesDTO } from "@/types/SpeciesTypes";
import type { SpeciesTreeApi } from "@/hooks/useSpeciesData";

function species(overrides: Partial<SpeciesDTO>): SpeciesDTO {
  return {
    id: 2, campaignId: 7, parentId: null, name: "Goblin (Nox)", description: null, sizes: ["SMALL"],
    creatureType: "HUMANOID", spellcastingAbilities: ["INT"], leaf: true, features: [], subspecies: [],
    ...overrides,
  };
}

const api = { createFeature: vi.fn() } as unknown as SpeciesTreeApi;

function renderDetail(s: SpeciesDTO, extra: Partial<Parameters<typeof SpeciesDetail>[0]> = {}) {
  const props = {
    species: s, parentName: null, onSave: vi.fn().mockResolvedValue(undefined),
    onDelete: vi.fn().mockResolvedValue(undefined), onSelectSubspecies: vi.fn(), api,
    skillDefinitions: [], spells: [], referenceError: null, ...extra,
  };
  render(<SpeciesDetail {...props} />);
  return props;
}

describe("SpeciesDetail", () => {
  it("saves a full replace with both lists", async () => {
    const props = renderDetail(species({}));

    fireEvent.change(screen.getByLabelText("Species name"), { target: { value: "Goblin (Nox 2)" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    await waitFor(() =>
      expect(props.onSave).toHaveBeenCalledWith({
        name: "Goblin (Nox 2)", parentId: null, description: null, sizes: ["SMALL"],
        creatureType: "HUMANOID", spellcastingAbilities: ["INT"],
      }),
    );
  });

  it("a leaf shows its features and an Add Feature button labelled by character level", () => {
    renderDetail(species({}));
    fireEvent.click(screen.getByRole("button", { name: "+ Add Feature" }));
    expect(screen.getByText("Character level")).toBeInTheDocument();
  });

  it("a parent shows its subspecies instead of features", () => {
    const props = renderDetail(species({
      leaf: false, subspecies: [species({ id: 3, parentId: 2, name: "Deep (Nox)" })],
    }));

    expect(screen.queryByRole("button", { name: "+ Add Feature" })).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "Deep (Nox)" }));
    expect(props.onSelectSubspecies).toHaveBeenCalledWith(3);
  });

  it("a global species is read-only", () => {
    renderDetail(species({ campaignId: null }));
    expect(screen.queryByRole("button", { name: "Save" })).toBeNull();
    expect(screen.queryByRole("button", { name: "Delete species" })).toBeNull();
    expect(screen.getByText("SRD species (read-only)")).toBeInTheDocument();
  });

  it("keeps an unsaved name edit when a feature-tree mutation replaces the species object", () => {
    const original = species({});
    const props = {
      species: original, parentName: null, onSave: vi.fn().mockResolvedValue(undefined),
      onDelete: vi.fn().mockResolvedValue(undefined), onSelectSubspecies: vi.fn(), api,
      skillDefinitions: [], spells: [], referenceError: null,
    };
    const { rerender } = render(<SpeciesDetail {...props} />);

    fireEvent.change(screen.getByLabelText("Species name"), { target: { value: "Draft name" } });

    // Same field values, but a NEW object identity (as a feature-tree mutation, e.g.
    // replaceInTree, would produce).
    const replacedSameFields: SpeciesDTO = {
      ...original,
      features: [{ id: 99, name: "New Feature" } as SpeciesDTO["features"][number]],
    };
    rerender(<SpeciesDetail {...props} species={replacedSameFields} />);

    expect(screen.getByLabelText("Species name")).toHaveValue("Draft name");
  });

  it("resets the draft when the server name actually changes", () => {
    const original = species({});
    const props = {
      species: original, parentName: null, onSave: vi.fn().mockResolvedValue(undefined),
      onDelete: vi.fn().mockResolvedValue(undefined), onSelectSubspecies: vi.fn(), api,
      skillDefinitions: [], spells: [], referenceError: null,
    };
    const { rerender } = render(<SpeciesDetail {...props} />);

    fireEvent.change(screen.getByLabelText("Species name"), { target: { value: "Draft name" } });

    const renamed: SpeciesDTO = { ...original, name: "Renamed (Nox)" };
    rerender(<SpeciesDetail {...props} species={renamed} />);

    expect(screen.getByLabelText("Species name")).toHaveValue("Renamed (Nox)");
  });

  it("shows the delete conflict message", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    renderDetail(species({}), { onDelete: vi.fn().mockRejectedValue(new Error("1 character is linked to Goblin (Nox)")) });

    fireEvent.click(screen.getByRole("button", { name: "Delete species" }));

    expect(await screen.findByText("1 character is linked to Goblin (Nox)")).toBeInTheDocument();
  });
});
