import { describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import { makeAction } from "@/test/itemFixtures";
import { ActionDTO } from "@/types/ClassesTypes";
import { CharacterActionDTO } from "@/types/InventoryTypes";
import AbilityRow, { UseCounterContext, UseCounterInfo } from "./AbilityRow";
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

// A test double for the counters context AbilityRow now takes. `infoByRow`
// maps a row's action id to its resolved info -- simpler than reproducing
// the real key-derivation logic in every test.
function useCounters(overrides: {
  infoByActionId?: Record<number, UseCounterInfo>;
  used?: Record<string, number>;
  spend?: (key: string, cost: number) => void;
  refund?: (key: string, cost: number) => void;
  pendingKey?: string | null;
  busy?: boolean;
} = {}): UseCounterContext {
  const infoByActionId = overrides.infoByActionId ?? {};
  const used = overrides.used ?? {};
  return {
    infoFor: (row: CharacterActionDTO) => infoByActionId[row.action.id],
    usedFor: (key: string) => used[key],
    spend: overrides.spend ?? vi.fn(),
    refund: overrides.refund ?? vi.fn(),
    pendingKey: overrides.pendingKey ?? null,
    busy: overrides.busy ?? false,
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

  it("without a useCounters context, renders no hexagons and no Use button", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1 }), children: [] };
    render(<AbilityRow node={node} />);

    expect(screen.queryByTestId("use-hexagon")).not.toBeInTheDocument();
    expect(screen.queryByTestId("use-button")).not.toBeInTheDocument();
  });

  it("renders use-counters when the row's resolved info says so", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1 }), children: [] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 2, showHexagons: true } },
      used: { "feature:5:": 0 },
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    expect(screen.getAllByTestId("use-hexagon")).toHaveLength(2);
  });

  it("renders no hexagons when the row's info has no showHexagons flag set", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1 }), children: [] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 2, showHexagons: false } },
      used: { "feature:5:": 0 },
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    expect(screen.queryByTestId("use-hexagon")).not.toBeInTheDocument();
  });

  it("renders no use-counters when the Feature has no uses concept (max undefined)", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1 }), children: [] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: undefined, showHexagons: true } },
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    expect(screen.queryByTestId("use-hexagon")).not.toBeInTheDocument();
    expect(screen.queryByTestId("use-infinity")).not.toBeInTheDocument();
    expect(screen.queryByTestId("use-button")).not.toBeInTheDocument();
  });

  // F1: max === 0 used to render a permanently-disabled hexagon row (its
  // refund "+") and Use button -- neither can ever do anything (there's
  // nothing to refund or spend), so both should be absent entirely, same as
  // the "no uses concept" (max undefined) case above.
  it("renders neither the hexagon row nor the Use button when max is 0", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1, useCost: 1 }), children: [] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 0, showHexagons: true } },
      used: { "feature:5:": 0 },
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    expect(screen.queryByTestId("use-hexagon")).not.toBeInTheDocument();
    expect(screen.queryByTestId("use-hexagons")).not.toBeInTheDocument();
    expect(screen.queryByTestId("use-refund")).not.toBeInTheDocument();
    expect(screen.queryByTestId("use-button")).not.toBeInTheDocument();
  });

  it("renders a Use button that spends the action's useCost on click", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1, useCost: 1 }), children: [] };
    const spend = vi.fn();
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 3, showHexagons: true } },
      used: { "feature:5:": 1 },
      spend,
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    fireEvent.click(screen.getByTestId("use-button"));

    expect(spend).toHaveBeenCalledWith("feature:5:", 1);
  });

  it("defaults useCost to 1 when the action doesn't carry one", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1, useCost: undefined }), children: [] };
    const spend = vi.fn();
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 3, showHexagons: true } },
      used: { "feature:5:": 0 },
      spend,
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    fireEvent.click(screen.getByTestId("use-button"));

    expect(spend).toHaveBeenCalledWith("feature:5:", 1);
  });

  it("disables the Use button with a needs-N-uses tooltip when remaining is below useCost", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1, useCost: 2 }), children: [] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 3, showHexagons: true } },
      used: { "feature:5:": 2 }, // remaining = 1, cost = 2
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    const button = screen.getByTestId("use-button");
    expect(button).toBeDisabled();
    expect(button).toHaveAttribute("title", "needs 2 uses");
  });

  it("enables the Use button when remaining meets useCost exactly", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1, useCost: 2 }), children: [] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 3, showHexagons: true } },
      used: { "feature:5:": 1 }, // remaining = 2, cost = 2
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    expect(screen.getByTestId("use-button")).not.toBeDisabled();
  });

  it("never disables the Use button when max is unlimited (null)", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1, useCost: 5 }), children: [] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: null, showHexagons: true } },
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    expect(screen.getByTestId("use-infinity")).toBeInTheDocument();
    expect(screen.getByTestId("use-button")).not.toBeDisabled();
  });

  it("renders a refund affordance next to the hexagons that calls refund(key, 1)", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1 }), children: [] };
    const refund = vi.fn();
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 2, showHexagons: true } },
      used: { "feature:5:": 1 },
      refund,
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    fireEvent.click(screen.getByTestId("use-refund"));

    expect(refund).toHaveBeenCalledWith("feature:5:", 1);
  });

  it("does not render the refund affordance on a row that isn't the designated counter row", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1 }), children: [] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 2, showHexagons: false } },
      used: { "feature:5:": 1 },
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    expect(screen.queryByTestId("use-refund")).not.toBeInTheDocument();
    // But the Use button still appears -- every row sharing the pool can spend.
    expect(screen.getByTestId("use-button")).toBeInTheDocument();
  });

  // An expandable entry's own header row can itself be the designated
  // counter row.
  it("shows hexagons in an expandable entry's header when it is the designated row", () => {
    const child = featureRow({ id: 2, name: "Reckless Attack", parentActionId: 1 });
    const node: BattleActionNode = { row: featureRow({ id: 1 }), children: [child] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 2, showHexagons: true } },
      used: { "feature:5:": 0 },
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    const header = screen.getByTestId("ability-row-expandable");
    expect(within(header).getAllByTestId("use-hexagon")).toHaveLength(2);
  });

  it("clicking Use inside an expandable header does not toggle expansion", () => {
    const child = featureRow({ id: 2, name: "Reckless Attack", parentActionId: 1 });
    const node: BattleActionNode = { row: featureRow({ id: 1, useCost: 1 }), children: [child] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 2, showHexagons: true } },
      used: { "feature:5:": 0 },
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    fireEvent.click(screen.getByTestId("use-button"));

    expect(screen.queryByText("Reckless Attack")).not.toBeInTheDocument();
  });

  // --- Review round 2 (Important 2): consume busy/pendingKey in the UI --------

  it("disables the Use button while the counters context is busy, even with uses remaining", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1, useCost: 1 }), children: [] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 3, showHexagons: true } },
      used: { "feature:5:": 0 },
      busy: true,
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    expect(screen.getByTestId("use-button")).toBeDisabled();
  });

  it("disables the refund affordance while the counters context is busy", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1 }), children: [] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 2, showHexagons: true } },
      used: { "feature:5:": 1 },
      busy: true,
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    expect(screen.getByTestId("use-refund")).toBeDisabled();
  });

  // Minor A: refunding at 0 used would be a no-op (the hook itself already
  // skips the PUT) -- the button reflects that by disabling too, rather
  // than inviting a click that does nothing.
  it("disables the refund affordance when used is already zero", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1 }), children: [] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 2, showHexagons: true } },
      used: { "feature:5:": 0 },
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    expect(screen.getByTestId("use-refund")).toBeDisabled();
  });

  it("enables the refund affordance when used is above zero and not busy", () => {
    const node: BattleActionNode = { row: featureRow({ id: 1 }), children: [] };
    const counters = useCounters({
      infoByActionId: { 1: { key: "feature:5:", max: 2, showHexagons: true } },
      used: { "feature:5:": 1 },
    });
    render(<AbilityRow node={node} useCounters={counters} />);

    expect(screen.getByTestId("use-refund")).not.toBeDisabled();
  });
});
