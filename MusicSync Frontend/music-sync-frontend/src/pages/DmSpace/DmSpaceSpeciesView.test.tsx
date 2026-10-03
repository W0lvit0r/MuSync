import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import DmSpaceSpeciesView from "./DmSpaceSpeciesView";
import { useSpeciesData, UseSpeciesDataResult, SpeciesTreeApi } from "@/hooks/useSpeciesData";
import { useSpeciesEntries } from "@/hooks/useSpeciesEntries";
import { SpeciesDTO } from "@/types/SpeciesTypes";

vi.mock("@/hooks/useSpeciesData", () => ({
  useSpeciesData: vi.fn(),
}));

vi.mock("@/hooks/useSpeciesEntries", () => ({
  useSpeciesEntries: vi.fn(),
}));

function species(overrides: Partial<SpeciesDTO>): SpeciesDTO {
  return {
    id: 1, campaignId: 7, parentId: null, name: "x", description: null, sizes: [], creatureType: null,
    spellcastingAbilities: [], leaf: true, features: [], subspecies: [], ...overrides,
  };
}

const TREE: SpeciesDTO[] = [
  species({
    id: 1, name: "Halfling (Nox)", leaf: false,
    subspecies: [species({ id: 2, parentId: 1, name: "Lightfoot (Nox)" })],
  }),
];

const BASE: UseSpeciesDataResult = {
  species: [],
  loading: false,
  error: null,
  reload: vi.fn(),
  createSpecies: vi.fn(),
  updateSpecies: vi.fn(),
  deleteSpecies: vi.fn(),
  treeApiFor: () => ({}) as SpeciesTreeApi,
  skillDefinitions: [],
  spells: [],
  spellClasses: [],
  referenceError: null,
};

function renderAt(url: string) {
  render(
    <MemoryRouter initialEntries={[url]}>
      <Routes>
        <Route path="/dm-space/:campaignId/:isOwner/species" element={<DmSpaceSpeciesView />} />
        <Route path="/dm-space/:campaignId/:isOwner" element={<div>DM-Space page</div>} />
        <Route path="/homepage/:campaignId/:isOwner" element={<div>Homepage</div>} />
      </Routes>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(useSpeciesData).mockReturnValue(BASE);
  vi.mocked(useSpeciesEntries).mockReturnValue({ entries: [], loading: false, error: null, assign: vi.fn() });
});

describe("DmSpaceSpeciesView", () => {
  it("redirects a non-owner to the Homepage", () => {
    renderAt("/dm-space/7/0/species");
    expect(screen.getByText("Homepage")).toBeInTheDocument();
  });

  it("selects a subspecies and saves it through the hook", async () => {
    const updateSpecies = vi.fn().mockResolvedValue(undefined);
    vi.mocked(useSpeciesData).mockReturnValue({ ...BASE, species: TREE, updateSpecies });
    vi.mocked(useSpeciesEntries).mockReturnValue({ entries: [], loading: false, error: null, assign: vi.fn() });
    renderAt("/dm-space/7/1/species");

    fireEvent.click(screen.getByRole("button", { name: "Lightfoot (Nox)" }));
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    await waitFor(() => expect(updateSpecies).toHaveBeenCalledWith(2, expect.objectContaining({ name: "Lightfoot (Nox)" })));
    expect(screen.getByText("Subspecies of Halfling (Nox)")).toBeInTheDocument();
  });

  it("renders the assignment panel with the entries", () => {
    vi.mocked(useSpeciesData).mockReturnValue({ ...BASE, species: TREE });
    vi.mocked(useSpeciesEntries).mockReturnValue({
      entries: [{ characterId: 9, characterName: "Pip", species: "Lightfoot Halfling", speciesId: null,
        linkedSpeciesName: null, speciesSpellcastingAbility: null }],
      loading: false, error: null, assign: vi.fn(),
    });
    renderAt("/dm-space/7/1/species");

    expect(screen.getByLabelText("Species for Pip")).toBeInTheDocument();
  });
});
