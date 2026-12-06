import { describe, it, expect, vi, afterEach } from "vitest";
import { render, screen, fireEvent, within, waitFor } from "@testing-library/react";
import ItemDetailPane from "./ItemDetailPane";
import { ItemAbilityHandlers } from "@/hooks/useItemCatalog";
import { makeAction, makeItem, makePassive, makeWeaponItem } from "@/test/itemFixtures";
import { CatalogItemDTO } from "@/types/InventoryTypes";

vi.mock("@/services/characterSheetService", () => ({
  getProficiencyLabels: vi.fn().mockResolvedValue({
    armorProficiencies: { HEAVY_ARMOR: "Heavy Armor" },
    weaponProficiencies: {},
    toolProficiencies: {},
    languages: {},
  }),
}));

function handlers(): ItemAbilityHandlers {
  return {
    createAction: vi.fn().mockResolvedValue(undefined),
    updateAction: vi.fn().mockResolvedValue(undefined),
    deleteAction: vi.fn().mockResolvedValue(undefined),
    createPassive: vi.fn().mockResolvedValue(undefined),
    updatePassive: vi.fn().mockResolvedValue(undefined),
    deletePassive: vi.fn().mockResolvedValue(undefined),
    createEffect: vi.fn().mockResolvedValue(undefined),
    updateEffect: vi.fn().mockResolvedValue(undefined),
    deleteEffect: vi.fn().mockResolvedValue(undefined),
  };
}

function renderPane(item: CatalogItemDTO, overrides: Partial<React.ComponentProps<typeof ItemDetailPane>> = {}) {
  const props = {
    item,
    baseArmors: [],
    baseWeapons: [],
    skillDefinitions: [],
    spells: [],
    referenceError: null,
    onUpdateItem: vi.fn().mockResolvedValue(undefined),
    onDeleteItem: vi.fn().mockResolvedValue(undefined),
    handlers: handlers(),
    ...overrides,
  };
  render(<ItemDetailPane {...props} />);
  return props;
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe("ItemDetailPane", () => {
  it("shows global items read-only", () => {
    renderPane(makeItem({ campaignId: null, passives: [makePassive({ name: "Glow" })] }));
    expect(screen.getByText("Global item — read-only.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Edit item" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Delete item" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "+ Add Action" })).not.toBeInTheDocument();
    expect(screen.getByText("Glow")).toBeInTheDocument();
  });

  it("opens the edit form for campaign items", () => {
    renderPane(makeItem());
    fireEvent.click(screen.getByRole("button", { name: "Edit item" }));
    expect(screen.getByText("Edit Torch")).toBeInTheDocument();
  });

  it("deletes after confirmation and shows a 409 message", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const onDeleteItem = vi.fn().mockRejectedValue(
      new Error("this item is still used by an inventory, an ingredient holding or a recipe; remove it there first"),
    );
    renderPane(makeItem(), { onDeleteItem });
    fireEvent.click(screen.getByRole("button", { name: "Delete item" }));
    expect(onDeleteItem).toHaveBeenCalled();
    expect(await screen.findByRole("alert")).toHaveTextContent("still used by an inventory");
  });

  it("shows the weapon attack locked at the top of Always", () => {
    const item = makeWeaponItem({
      actions: [
        makeAction({ id: 5, name: "Ignite", description: "Ignite", actionType: "BONUS_ACTION" }),
        ...makeWeaponItem().actions,
      ],
    });
    renderPane(item);
    const always = screen.getByRole("region", { name: "Always" });
    const rows = within(always).getAllByText(/^(ACTION|BONUS_ACTION) — /);
    expect(rows[0]).toHaveTextContent("ACTION — Ember Longsword");
    expect(within(always).getByLabelText("Ember Longsword is read-only")).toBeInTheDocument();
    expect(within(always).queryByLabelText("Edit action Ember Longsword")).not.toBeInTheDocument();
    expect(within(always).getByText("Generated from the weapon's stats — edit the item to change it.")).toBeInTheDocument();
    expect(within(always).getByLabelText("Edit action Ignite")).toBeInTheDocument();
  });

  it("disables When attuned for non-attunable items", () => {
    renderPane(makeItem({ isAttunable: false }));
    const attuned = screen.getByRole("region", { name: "When attuned" });
    expect(within(attuned).getByText("Make the item attunable to add attunement-only actions and passives.")).toBeInTheDocument();
    expect(within(attuned).queryByRole("button", { name: "+ Add Action" })).not.toBeInTheDocument();
  });

  it("creates attunement-only actions from the When attuned section", async () => {
    const props = renderPane(makeItem({ isAttunable: true }));
    const attuned = screen.getByRole("region", { name: "When attuned" });
    fireEvent.click(within(attuned).getByRole("button", { name: "+ Add Action" }));
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Vanish" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Vanish" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    await waitFor(() =>
      expect(props.handlers.createAction).toHaveBeenCalledWith({
        actionType: "ACTION", isAttack: false, name: "Vanish", description: "Vanish", requiresAttunement: true,
      }),
    );
  });

  it("creates always-on passives with requiresAttunement false", async () => {
    const props = renderPane(makeItem({ isAttunable: true }));
    const always = screen.getByRole("region", { name: "Always" });
    fireEvent.click(within(always).getByRole("button", { name: "+ Add Passive" }));
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Glow" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Sheds light." } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    await waitFor(() =>
      expect(props.handlers.createPassive).toHaveBeenCalledWith({
        name: "Glow", description: "Sheds light.", requiresAttunement: false,
      }),
    );
  });

  it("deletes an action after confirmation and shows failures", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const h = handlers();
    vi.mocked(h.deleteAction).mockRejectedValue(new Error("nope"));
    renderPane(makeItem({ actions: [makeAction({ id: 5, name: "Ignite", description: "Set the blade alight." })] }), { handlers: h });
    fireEvent.click(screen.getByLabelText("Delete action Ignite"));
    expect(window.confirm).toHaveBeenCalledWith('Delete "Ignite"?');
    expect(h.deleteAction).toHaveBeenCalledWith(5);
    expect(await screen.findByRole("alert")).toHaveTextContent("nope");
  });

  it("does not offer PROFICIENCY effects on item passives (A10)", () => {
    renderPane(makeItem({ passives: [makePassive({ name: "Glow" })] }));
    fireEvent.click(screen.getByRole("button", { name: "+ Add Effect to Glow" }));
    const options = within(screen.getByLabelText("Effect type"))
      .getAllByRole("option")
      .map((o) => o.textContent);
    expect(options).toEqual(["MODIFICATION", "CONDITION", "SPELL"]);
  });
});
