import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import SpecialProficienciesModal from "./SpecialProficienciesModal";
import * as characterSheetService from "@/services/characterSheetService";
import { buildCharacterDTO } from "@/test/characterSheetFixtures";

vi.mock("@/services/characterSheetService", () => ({ getProficiencyLabels: vi.fn() }));

const labels = {
  armorProficiencies: {
    LIGHT_ARMOR: "Light Armor",
    MEDIUM_ARMOR: "Medium Armor",
    HEAVY_ARMOR: "Heavy Armor",
  },
  weaponProficiencies: {
    SIMPLE_WEAPONS: "Simple Weapons",
    MARTIAL_WEAPONS: "Martial Weapons",
    CROSSBOW_LIGHT: "Crossbow, Light",
    BATTLEAXE: "Battleaxe",
  },
  toolProficiencies: { THIEVES_TOOLS: "Thieves' Tools" },
  languages: { COMMON: "Common", ELVISH: "Elvish" },
};

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(characterSheetService.getProficiencyLabels).mockResolvedValue(labels);
});

function renderModal(overrides = {}) {
  const character = buildCharacterDTO(overrides);
  return render(<SpecialProficienciesModal character={character} onClose={vi.fn()} />);
}

// Reads the list under one of the four headings.
function sectionEntries(name: string): string[] {
  const section = screen.getByTestId(`proficiency-section-${name}`);
  return within(section)
    .getAllByRole("listitem")
    .map((item) => item.textContent ?? "");
}

describe("SpecialProficienciesModal", () => {
  it("shows all four category headings", async () => {
    renderModal();

    expect(await screen.findByText("Weapon Proficiencies")).toBeInTheDocument();
    expect(screen.getByText("Tool Proficiencies")).toBeInTheDocument();
    expect(screen.getByText("Armor Proficiencies")).toBeInTheDocument();
    expect(screen.getByText("Languages")).toBeInTheDocument();
  });

  it("renders each proficiency with its display name, not the enum constant", async () => {
    renderModal();

    await waitFor(() => expect(sectionEntries("armor")).toEqual(["Light Armor", "Medium Armor"]));
    expect(sectionEntries("tool")).toEqual(["Thieves' Tools"]);
    expect(sectionEntries("language")).toEqual(["Common", "Elvish"]);
    expect(screen.queryByText("LIGHT_ARMOR")).not.toBeInTheDocument();
  });

  // The backend ships Sets, so the wire order is arbitrary. MARTIAL_WEAPONS
  // arrives before BATTLEAXE here and must still render after it.
  it("sorts each category alphabetically by display name", async () => {
    renderModal({ weaponProficiencies: ["MARTIAL_WEAPONS", "BATTLEAXE", "SIMPLE_WEAPONS"] });

    await waitFor(() =>
      expect(sectionEntries("weapon")).toEqual(["Battleaxe", "Martial Weapons", "Simple Weapons"]),
    );
  });

  it("shows None for a category the character has nothing in", async () => {
    renderModal({ toolProficiencies: [] });

    const section = await screen.findByTestId("proficiency-section-tool");
    expect(within(section).getByText("None")).toBeInTheDocument();
    expect(within(section).queryAllByRole("listitem")).toHaveLength(0);
  });

  // A constant the labels response doesn't cover still has to read as
  // something -- the enums grow ahead of this client.
  it("falls back to a prettified constant for an unknown value", async () => {
    renderModal({ weaponProficiencies: ["WAR_PICK"] });

    await waitFor(() => expect(sectionEntries("weapon")).toEqual(["War Pick"]));
  });

  // If the labels request fails the window is still usable; it degrades to
  // prettified constants rather than showing an error or an empty panel.
  it("still lists proficiencies when the labels request fails", async () => {
    vi.mocked(characterSheetService.getProficiencyLabels).mockRejectedValue(new Error("boom"));
    renderModal({ armorProficiencies: ["HEAVY_ARMOR"] });

    await waitFor(() => expect(sectionEntries("armor")).toEqual(["Heavy Armor"]));
  });

  it("closes when the close control is used", async () => {
    const onClose = vi.fn();
    render(<SpecialProficienciesModal character={buildCharacterDTO()} onClose={onClose} />);

    await userEvent.click(await screen.findByRole("button", { name: /close/i }));

    expect(onClose).toHaveBeenCalled();
  });

  // Read-only for now (MUSYNC-251): the close control is the only button,
  // and nothing is editable.
  it("offers no way to edit, add or remove a proficiency", async () => {
    renderModal();
    await screen.findByText("Languages");

    expect(screen.getAllByRole("button")).toHaveLength(1);
    expect(screen.queryByRole("textbox")).not.toBeInTheDocument();
  });
});
