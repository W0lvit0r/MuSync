import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import AddItemToInventoryModal from "./AddItemToInventoryModal";
import { makeItem, makeWeaponItem } from "@/test/itemFixtures";

const torch = makeItem({ id: 160, name: "Torch" });
const sword = makeWeaponItem();

describe("AddItemToInventoryModal", () => {
  it("adds the selected item with the quantity and closes", async () => {
    const onAdd = vi.fn().mockResolvedValue(undefined);
    const onClose = vi.fn();
    render(<AddItemToInventoryModal catalog={[torch, sword]} onClose={onClose} onAdd={onAdd} />);
    fireEvent.click(screen.getByRole("button", { name: /Torch/ }));
    fireEvent.change(screen.getByLabelText("Quantity"), { target: { value: "5" } });
    fireEvent.click(screen.getByRole("button", { name: "Add" }));
    await waitFor(() => expect(onAdd).toHaveBeenCalledWith(160, 5));
    expect(onClose).toHaveBeenCalled();
  });

  it("caps attunable items at 20 copies and explains why", () => {
    render(<AddItemToInventoryModal catalog={[sword]} onClose={vi.fn()} onAdd={vi.fn()} />);
    fireEvent.change(screen.getByLabelText("Quantity"), { target: { value: "50" } });
    fireEvent.click(screen.getByRole("button", { name: /Ember Longsword/ }));
    expect(screen.getByLabelText("Quantity")).toHaveValue(20);
    expect(screen.getByText("Attunable items are added as separate copies (max 20 at once).")).toBeInTheDocument();
  });

  it("filters by name", () => {
    render(<AddItemToInventoryModal catalog={[torch, sword]} onClose={vi.fn()} onAdd={vi.fn()} />);
    fireEvent.change(screen.getByLabelText("Search items"), { target: { value: "ember" } });
    expect(screen.queryByRole("button", { name: /Torch/ })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Ember Longsword/ })).toBeInTheDocument();
  });

  it("shows the server message and stays open on failure", async () => {
    const onAdd = vi.fn().mockRejectedValue(new Error("quantity must be at least 1"));
    const onClose = vi.fn();
    render(<AddItemToInventoryModal catalog={[torch]} onClose={onClose} onAdd={onAdd} />);
    fireEvent.click(screen.getByRole("button", { name: /Torch/ }));
    fireEvent.click(screen.getByRole("button", { name: "Add" }));
    expect(await screen.findByText("quantity must be at least 1")).toBeInTheDocument();
    expect(onClose).not.toHaveBeenCalled();
  });
});
