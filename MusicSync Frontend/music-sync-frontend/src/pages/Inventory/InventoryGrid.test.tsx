import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, within, waitFor } from "@testing-library/react";
import InventoryGrid from "./InventoryGrid";
import EntryQuantityControl from "./EntryQuantityControl";
import { makeArmorItem, makeEntry, makeItem, makeWeaponItem } from "@/test/itemFixtures";

const torch = makeEntry({ id: 30, quantity: 9, catalogItem: makeItem({ name: "Torch" }) });
const swordA = makeEntry({ id: 31, catalogItem: makeWeaponItem(), attuned: true });
const swordB = makeEntry({ id: 32, catalogItem: makeWeaponItem() });
const armor = makeEntry({ id: 33, catalogItem: makeArmorItem() });

function renderGrid(props: Partial<React.ComponentProps<typeof InventoryGrid>> = {}) {
  return render(
    <InventoryGrid
      entries={[torch, swordA, swordB, armor]}
      emptyMessage="Empty."
      onOpenDetails={vi.fn()}
      {...props}
    />,
  );
}

describe("InventoryGrid", () => {
  it("shows attunable copies as separate cards and stacks with a quantity", () => {
    renderGrid();
    expect(screen.getAllByRole("article", { name: "Ember Longsword" })).toHaveLength(2);
    const torchCard = screen.getByRole("article", { name: "Torch" });
    expect(within(torchCard).getByText("Qty:")).toHaveTextContent("Qty: 9");
    expect(within(screen.getAllByRole("article", { name: "Ember Longsword" })[0]).queryByText("Qty:")).not.toBeInTheDocument();
  });

  it("shows stats, rarity and the attunement badge", () => {
    renderGrid();
    const sword = screen.getAllByRole("article", { name: "Ember Longsword" })[0];
    expect(within(sword).getByText("Rare")).toBeInTheDocument();
    expect(within(sword).getByText("Requires attunement")).toBeInTheDocument();
    expect(within(sword).getByText("1d8 + 1 slashing + 1d6 fire · Versatile (1d10)")).toBeInTheDocument();
    expect(within(sword).getByText("15 gp · 3 lb")).toBeInTheDocument();
  });

  it("shows the attuned count and toggles only for attunable entries", async () => {
    const onToggle = vi.fn().mockResolvedValue(undefined);
    renderGrid({ attunement: { count: 1, onToggle } });
    expect(screen.getByText("1/3 attuned")).toBeInTheDocument();
    expect(screen.getAllByRole("button", { name: /Attune/ })).toHaveLength(2);
    fireEvent.click(screen.getByRole("button", { name: "Attune" }));
    await waitFor(() => expect(onToggle).toHaveBeenCalledWith(32, true));
    fireEvent.click(screen.getByRole("button", { name: "Attuned" }));
    await waitFor(() => expect(onToggle).toHaveBeenCalledWith(31, false));
  });

  it("disables attuning a fourth item but still allows unattuning", () => {
    renderGrid({ attunement: { count: 3, onToggle: vi.fn() } });
    expect(screen.getByRole("button", { name: "Attune" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Attune" })).toHaveAttribute("title", "Already attuned to 3 items");
    expect(screen.getByRole("button", { name: "Attuned" })).toBeEnabled();
  });

  it("has no attunement controls without the attunement prop", () => {
    renderGrid();
    expect(screen.queryByText(/attuned$/)).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Attune/ })).not.toBeInTheDocument();
  });

  it("shows the mutation error", () => {
    renderGrid({ error: "A character can be attuned to at most 3 items." });
    expect(screen.getByRole("alert")).toHaveTextContent("A character can be attuned to at most 3 items.");
  });

  it("filters by category and shows the empty message", () => {
    renderGrid();
    fireEvent.click(screen.getByRole("button", { name: "Armor" }));
    expect(screen.getAllByRole("article")).toHaveLength(1);
    fireEvent.change(screen.getByLabelText("Search items"), { target: { value: "zzz" } });
    expect(screen.getByText("Empty.")).toBeInTheDocument();
  });

  it("opens details and renders row actions", () => {
    const onOpenDetails = vi.fn();
    renderGrid({ onOpenDetails, renderRowAction: (entry) => <span>action {entry.id}</span> });
    fireEvent.click(screen.getByRole("button", { name: "Torch" }));
    expect(onOpenDetails).toHaveBeenCalledWith(torch);
    expect(screen.getByText("action 30")).toBeInTheDocument();
  });
});

describe("EntryQuantityControl", () => {
  it("sends the chosen quantity for stacks", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<EntryQuantityControl entry={torch} label="Remove" tone="danger" onSubmit={onSubmit} />);
    fireEvent.change(screen.getByLabelText("Remove quantity"), { target: { value: "20" } });
    fireEvent.click(screen.getByRole("button", { name: "Remove" }));
    await waitFor(() => expect(onSubmit).toHaveBeenCalledWith(30, 9));
  });

  it("always sends 1 for copies and hides the quantity", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<EntryQuantityControl entry={swordA} label="Move to Party" tone="accent" onSubmit={onSubmit} />);
    expect(screen.queryByLabelText("Move to Party quantity")).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Move to Party" }));
    await waitFor(() => expect(onSubmit).toHaveBeenCalledWith(31, 1));
  });

  it("swallows rejections (the grid shows them)", async () => {
    const onSubmit = vi.fn().mockRejectedValue(new Error("insufficient quantity held"));
    render(<EntryQuantityControl entry={torch} label="Remove" tone="danger" onSubmit={onSubmit} />);
    fireEvent.click(screen.getByRole("button", { name: "Remove" }));
    await waitFor(() => expect(screen.getByRole("button", { name: "Remove" })).toBeEnabled());
  });
});
