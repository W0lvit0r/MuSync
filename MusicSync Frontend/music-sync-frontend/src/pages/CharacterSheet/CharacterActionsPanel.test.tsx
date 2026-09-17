import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, within } from "@testing-library/react";
import CharacterActionsPanel from "./CharacterActionsPanel";
import * as characterActionsModule from "@/hooks/useCharacterActions";
import { makeAction, makeBaseWeapon, makeEntry, makeWeaponItem } from "@/test/itemFixtures";
import { CharacterActionDTO, InventoryItemDTO } from "@/types/InventoryTypes";

vi.mock("@/hooks/useCharacterActions");

const sword = makeWeaponItem();
const dagger = makeWeaponItem({
  id: 50,
  name: "Dagger",
  isAttunable: false,
  weapon: {
    ...sword.weapon!,
    baseWeaponId: makeBaseWeapon().id,
    weaponType: "DAGGER",
    martial: false,
    attackAbility: "DEX",
    attackModifier: 0,
    properties: ["FINESSE", "LIGHT", "THROWN"],
    normalRange: 20,
    longRange: 60,
    versatileDie: null,
    versatileAmount: null,
    damages: [{ die: "D4", amount: 1, baseDamage: null, damageType: "PIERCING" }],
  },
});
const entries = new Map<number, InventoryItemDTO>([
  [31, makeEntry({ id: 31, catalogItem: sword })],
  [32, makeEntry({ id: 32, catalogItem: dagger })],
]);

function row(entryId: number, itemName: string, action: CharacterActionDTO["action"]): CharacterActionDTO {
  return { sourceType: "ITEM", inventoryEntryId: entryId, catalogItemId: 1, itemName, action };
}

const actions: CharacterActionDTO[] = [
  row(31, "Ember Longsword", sword.actions[0]),
  row(31, "Ember Longsword", makeAction({ id: 901, actionType: "BONUS_ACTION", description: "Ignite the blade" })),
  row(31, "Ember Longsword", makeAction({ id: 902, description: "Flare", parentActionId: 901 })),
  row(32, "Dagger", makeAction({
    id: 950, isAttack: true, weaponAttack: true, description: "Dagger", mainAbility: "DEX",
    range: 5, attackModifier: 0,
    damages: [{ id: 1, die: "D4", amount: 1, baseDamage: null, damageType: "PIERCING" }],
  })),
];

function mockHook(overrides: Partial<ReturnType<typeof characterActionsModule.useCharacterActions>> = {}) {
  const value = {
    actions,
    entriesById: entries,
    loading: false,
    error: null,
    reload: vi.fn().mockResolvedValue(undefined),
    ...overrides,
  };
  vi.mocked(characterActionsModule.useCharacterActions).mockReturnValue(value);
  return value;
}

beforeEach(() => {
  vi.clearAllMocks();
});

describe("CharacterActionsPanel", () => {
  it("lists weapon attacks with ability, modifier, range, damage and versatile", () => {
    mockHook();
    render(<CharacterActionsPanel campaignId={1} characterId={7} />);
    expect(characterActionsModule.useCharacterActions).toHaveBeenCalledWith(1, 7);
    const table = screen.getByRole("table");
    const [, swordRow, daggerRow] = within(table).getAllByRole("row");
    expect(swordRow).toHaveTextContent("Ember Longsword");
    expect(swordRow).toHaveTextContent("STR");
    expect(within(swordRow).getByText("+1")).toHaveAttribute("title", "Stored only — not applied to rolls yet");
    expect(swordRow).toHaveTextContent("5 ft");
    expect(swordRow).toHaveTextContent("1d8 + 1 slashing + 1d6 fire");
    expect(swordRow).toHaveTextContent("Versatile 1d10");
    expect(daggerRow).toHaveTextContent("5 ft · thrown 20/60 ft");
    expect(daggerRow).toHaveTextContent("+0");
  });

  it("lists other actions with their source item and nests sub-actions", () => {
    mockHook();
    render(<CharacterActionsPanel campaignId={1} characterId={7} />);
    const others = screen.getByRole("region", { name: "Other Actions" });
    expect(within(others).getByText("Bonus action — Ignite the blade")).toBeInTheDocument();
    expect(within(others).getAllByText("from Ember Longsword")).toHaveLength(2);
    expect(within(others).getByText("Action — Flare").closest("div.pl-6")).not.toBeNull();
  });

  it("shows the empty state", () => {
    mockHook({ actions: [] });
    render(<CharacterActionsPanel campaignId={1} characterId={7} />);
    expect(screen.getByText("No actions from items yet.")).toBeInTheDocument();
  });

  it("shows errors and refreshes on demand", () => {
    const value = mockHook({ actions: [], error: "Failed to load actions." });
    render(<CharacterActionsPanel campaignId={1} characterId={7} />);
    expect(screen.getByText("Failed to load actions.")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Refresh actions" }));
    expect(value.reload).toHaveBeenCalled();
  });
});
