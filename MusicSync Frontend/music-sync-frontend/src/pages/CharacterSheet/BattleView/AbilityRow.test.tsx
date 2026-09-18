import { describe, expect, it } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import { makeAction } from "@/test/itemFixtures";
import { ActionDTO } from "@/types/ClassesTypes";
import { CharacterActionDTO } from "@/types/InventoryTypes";
import AbilityRow from "./AbilityRow";
import { BattleActionNode } from "./battleViewUtils";

function featureRow(overrides: Partial<ActionDTO> = {}, rowOverrides: Partial<CharacterActionDTO> = {}): CharacterActionDTO {
  return {
    sourceType: "FEATURE",
    inventoryEntryId: null,
    catalogItemId: null,
    itemName: null,
    featureId: 5,
    featureName: "Rage",
    featureMaxUses: null,
    featureRegainAt: null,
    classEntryId: 9,
    className: "Barbarian",
    action: makeAction({ id: 1, name: "Rage", ...overrides }),
    ...rowOverrides,
  };
}

describe("AbilityRow", () => {
  it("renders an icon placeholder and the name", () => {
    const node: BattleActionNode = { row: featureRow(), children: [] };
    render(<AbilityRow node={node} />);

    expect(screen.getByTestId("ability-icon-placeholder")).toBeInTheDocument();
    expect(screen.getByText("Rage")).toBeInTheDocument();
  });

  it("an entry with sub-entries renders a chevron, no icon, and square corners", () => {
    const child = featureRow({ id: 2, name: "Reckless Attack", parentActionId: 1 });
    const node: BattleActionNode = { row: featureRow(), children: [child] };
    render(<AbilityRow node={node} />);

    const container = screen.getByTestId("ability-row-expandable");
    expect(within(container).getByTestId("ability-chevron")).toBeInTheDocument();
    expect(within(container).queryByTestId("ability-icon-placeholder")).not.toBeInTheDocument();
    expect(container.className).not.toContain("rounded");
  });

  it("an expandable entry reveals its sub-entries when opened, rendered as ordinary rows", () => {
    const child = featureRow({ id: 2, name: "Reckless Attack", parentActionId: 1 });
    const node: BattleActionNode = { row: featureRow(), children: [child] };
    render(<AbilityRow node={node} />);

    expect(screen.queryByText("Reckless Attack")).not.toBeInTheDocument();

    fireEvent.click(screen.getByText("Rage"));

    const childRow = screen.getByText("Reckless Attack").closest('[data-testid="ability-row"]');
    expect(childRow).not.toBeNull();
    expect(within(childRow as HTMLElement).getByTestId("ability-icon-placeholder")).toBeInTheDocument();
  });

  it("renders use-counters when the source has limited uses", () => {
    const node: BattleActionNode = {
      row: featureRow({}, { featureMaxUses: 2 }),
      children: [],
    };
    render(<AbilityRow node={node} />);

    expect(screen.getAllByTestId("use-hexagon")).toHaveLength(2);
  });

  it("renders no use-counters when the source has unlimited uses", () => {
    const node: BattleActionNode = { row: featureRow(), children: [] };
    render(<AbilityRow node={node} />);

    expect(screen.queryByTestId("use-hexagon")).not.toBeInTheDocument();
  });
});
