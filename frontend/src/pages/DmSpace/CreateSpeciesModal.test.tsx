import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import CreateSpeciesModal, { validParents } from "./CreateSpeciesModal";
import { SpeciesDTO } from "@/types/SpeciesTypes";

function species(overrides: Partial<SpeciesDTO>): SpeciesDTO {
  return {
    id: 1, campaignId: 7, parentId: null, name: "Halfling (Nox)", description: null, sizes: ["SMALL"],
    creatureType: "HUMANOID", spellcastingAbilities: ["CHA"], leaf: true, features: [], subspecies: [],
    ...overrides,
  };
}

const TREE: SpeciesDTO[] = [
  species({ id: 1, campaignId: null, name: "Elf", leaf: false, subspecies: [species({ id: 5, parentId: 1, campaignId: null, name: "High Elf" })] }),
  species({ id: 2, campaignId: null, name: "Human", leaf: true }),
  species({ id: 3, campaignId: 7, name: "Halfling (Nox)", leaf: true }),
];

describe("CreateSpeciesModal", () => {
  it("offers a global parent, any homebrew top-level species, but never a global leaf (D4)", () => {
    expect(validParents(TREE).map((s) => s.name)).toEqual(["Elf", "Halfling (Nox)"]);
  });

  it("prefills from the parent and sends the prefilled values", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<CreateSpeciesModal species={TREE} initialParentId={null} onClose={() => {}} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Parent"), { target: { value: "3" } });
    expect(screen.getByRole("checkbox", { name: "SMALL" })).toBeChecked();
    expect(screen.getByRole("checkbox", { name: "CHA" })).toBeChecked();

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Lightfoot (Nox)" } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    await waitFor(() =>
      expect(onSubmit).toHaveBeenCalledWith({
        name: "Lightfoot (Nox)", parentId: 3, description: null, sizes: ["SMALL"],
        creatureType: "HUMANOID", spellcastingAbilities: ["CHA"],
      }),
    );
  });

  it("shows the server message inline", async () => {
    const onSubmit = vi.fn().mockRejectedValue(new Error("Elf is an SRD species"));
    render(<CreateSpeciesModal species={TREE} initialParentId={null} onClose={() => {}} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Elf" } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    expect(await screen.findByText("Elf is an SRD species")).toBeInTheDocument();
  });
});
