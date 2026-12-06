import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import SpeciesList from "./SpeciesList";
import { SpeciesDTO } from "@/types/SpeciesTypes";

function species(overrides: Partial<SpeciesDTO>): SpeciesDTO {
  return {
    id: 1, campaignId: 7, parentId: null, name: "x", description: null, sizes: [], creatureType: null,
    spellcastingAbilities: [], leaf: true, features: [], subspecies: [], ...overrides,
  };
}

describe("SpeciesList", () => {
  it("indents subspecies under their parent and badges globals", () => {
    const onSelect = vi.fn();
    render(
      <SpeciesList
        species={[species({ id: 1, campaignId: null, name: "Elf", leaf: false,
          subspecies: [species({ id: 5, parentId: 1, name: "Sea Elf (Nox)" })] })]}
        selectedId={null}
        onSelect={onSelect}
        onCreate={() => {}}
      />,
    );

    expect(screen.getByText("SRD")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Sea Elf (Nox)" }));
    expect(onSelect).toHaveBeenCalledWith(5);
  });
});
