import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, within } from "@testing-library/react";
import * as characterActionsModule from "@/hooks/useCharacterActions";
import { makeAction, makeEntry, makeWeaponItem } from "@/test/itemFixtures";
import { CharacterActionDTO, InventoryItemDTO } from "@/types/InventoryTypes";
import { ClassDTO } from "@/types/CharacterSheetTypes";
import BattleView from "./BattleView";

vi.mock("@/hooks/useCharacterActions");

function featureRow(overrides: Partial<CharacterActionDTO> = {}): CharacterActionDTO {
  return {
    sourceType: "FEATURE",
    inventoryEntryId: null,
    catalogItemId: null,
    itemName: null,
    featureId: 5,
    featureName: "Rage",
    featureMaxUses: 2,
    featureRegainAt: "LONG_REST",
    classEntryId: 9,
    className: "Barbarian",
    action: makeAction({ id: 10, actionType: "ACTION" }),
    ...overrides,
  };
}

function mockHook(overrides: Partial<ReturnType<typeof characterActionsModule.useCharacterActions>> = {}) {
  const value = {
    actions: [] as CharacterActionDTO[],
    entriesById: new Map<number, InventoryItemDTO>(),
    loading: false,
    error: null,
    reload: vi.fn().mockResolvedValue(undefined),
    ...overrides,
  };
  vi.mocked(characterActionsModule.useCharacterActions).mockReturnValue(value);
  return value;
}

function linkedClass(overrides: Partial<ClassDTO> = {}): ClassDTO {
  return {
    id: 4,
    classDefinitionId: 4,
    className: "Cleric",
    hitDie: "D8",
    level: 5,
    spellcasting: [],
    ...overrides,
  };
}

beforeEach(() => {
  vi.clearAllMocks();
});

describe("BattleView", () => {
  it("renders four segments, one per action type", () => {
    mockHook();
    render(<BattleView campaignId={1} characterId={7} classes={[linkedClass()]} />);
    expect(screen.getByTestId("action-segment-ACTION")).toBeInTheDocument();
    expect(screen.getByTestId("action-segment-BONUS_ACTION")).toBeInTheDocument();
    expect(screen.getByTestId("action-segment-REACTION")).toBeInTheDocument();
    expect(screen.getByTestId("action-segment-FREE_ACTION")).toBeInTheDocument();
  });

  it("expands Action on load and leaves the other three collapsed", () => {
    mockHook();
    render(<BattleView campaignId={1} characterId={7} classes={[linkedClass()]} />);

    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.getByText("Abilities")).toBeInTheDocument();

    for (const type of ["BONUS_ACTION", "REACTION", "FREE_ACTION"]) {
      const segment = within(screen.getByTestId(`action-segment-${type}`));
      expect(segment.queryByText("Abilities")).not.toBeInTheDocument();
    }
  });

  it("every segment still shows its header and Spells button when there are no actions at all", () => {
    mockHook({ actions: [] });
    render(<BattleView campaignId={1} characterId={7} classes={[linkedClass()]} />);

    for (const type of ["ACTION", "BONUS_ACTION", "REACTION", "FREE_ACTION"]) {
      const segment = within(screen.getByTestId(`action-segment-${type}`));
      expect(segment.getByRole("button", { name: "Spells" })).toBeInTheDocument();
    }
  });

  it("shows a loading state before any actions have loaded", () => {
    mockHook({ loading: true, actions: [] });
    render(<BattleView campaignId={1} characterId={7} classes={[linkedClass()]} />);
    expect(screen.getByText("Loading actions...")).toBeInTheDocument();
    expect(screen.queryByTestId("action-segment-ACTION")).not.toBeInTheDocument();
  });

  it("shows an error instead of the segments", () => {
    mockHook({ error: "Failed to load actions." });
    render(<BattleView campaignId={1} characterId={7} classes={[linkedClass()]} />);
    expect(screen.getByText("Failed to load actions.")).toBeInTheDocument();
    expect(screen.queryByTestId("action-segment-ACTION")).not.toBeInTheDocument();
  });

  it("shows the no-class-abilities hint when the character has class entries but none are linked", () => {
    mockHook({ actions: [] });
    render(
      <BattleView
        campaignId={1}
        characterId={7}
        classes={[linkedClass({ classDefinitionId: null })]}
      />,
    );
    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.getByTestId("abilities-hint")).toBeInTheDocument();
  });

  it("does not show the hint when a class entry is linked to a campaign class", () => {
    mockHook({ actions: [] });
    render(<BattleView campaignId={1} characterId={7} classes={[linkedClass()]} />);
    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.queryByTestId("abilities-hint")).not.toBeInTheDocument();
  });

  it("does not show the hint when the character has no class entries at all", () => {
    mockHook({ actions: [] });
    render(<BattleView campaignId={1} characterId={7} classes={[]} />);
    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.queryByTestId("abilities-hint")).not.toBeInTheDocument();
  });

  it("passes actions and inventory through to the rows, end to end", () => {
    const sword = makeWeaponItem();
    const entry = makeEntry({ id: 31, catalogItem: sword });
    const attack: CharacterActionDTO = {
      sourceType: "ITEM",
      inventoryEntryId: 31,
      catalogItemId: sword.id,
      itemName: sword.name,
      featureId: null,
      featureName: null,
      featureMaxUses: null,
      featureRegainAt: null,
      classEntryId: null,
      className: null,
      action: sword.actions[0],
    };
    mockHook({ actions: [attack], entriesById: new Map([[31, entry]]) });

    render(<BattleView campaignId={1} characterId={7} classes={[linkedClass()]} />);

    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.getByTestId("attack-name")).toHaveTextContent("Ember Longsword");
    expect(action.getByTestId("attack-mastery")).toHaveTextContent("Vex");
  });

  // The bug this task closes, exercised end to end through BattleView
  // rather than just the pure grouping utility: a Feature with two uses
  // that grants three actions must draw its counter once, as two
  // hexagons, not three times over.
  it("draws a Feature's use-counter once per Feature even when it grants several actions", () => {
    const rage = [
      featureRow({ action: makeAction({ id: 10, actionType: "ACTION" }) }),
      featureRow({ action: makeAction({ id: 11, actionType: "ACTION" }) }),
      featureRow({ action: makeAction({ id: 12, actionType: "ACTION" }) }),
    ];
    mockHook({ actions: rage });

    render(<BattleView campaignId={1} characterId={7} classes={[linkedClass()]} />);

    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.getAllByTestId("ability-row")).toHaveLength(3);
    expect(action.getAllByTestId("use-hexagon")).toHaveLength(2);
  });
});
