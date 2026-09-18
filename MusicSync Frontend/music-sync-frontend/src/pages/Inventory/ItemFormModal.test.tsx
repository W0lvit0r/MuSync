import { describe, it, expect, vi, afterEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import ItemFormModal from "./ItemFormModal";
import {
  makeAction,
  makeArmorItem,
  makeBaseArmor,
  makeBaseWeapon,
  makeItem,
  makeWeaponItem,
} from "@/test/itemFixtures";

const hide = makeBaseArmor();
const chainMail = makeBaseArmor({
  id: 10, armorType: "CHAIN_MAIL", name: "Chain Mail", classification: "HEAVY",
  baseAC: 16, ability: null, maxAbilityBonus: null, strRequirement: 13, weight: 55, value: 75,
});
const dagger = makeBaseWeapon();

function renderForm(props: Partial<React.ComponentProps<typeof ItemFormModal>> = {}) {
  const onSubmit = vi.fn().mockResolvedValue(undefined);
  const onClose = vi.fn();
  render(
    <ItemFormModal
      baseArmors={[hide, chainMail]}
      baseWeapons={[dagger]}
      onClose={onClose}
      onSubmit={onSubmit}
      {...props}
    />,
  );
  return { onSubmit, onClose };
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe("ItemFormModal — create", () => {
  it("creates a general item", async () => {
    const { onSubmit, onClose } = renderForm();
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Rope" } });
    fireEvent.change(screen.getByLabelText("Item type"), { target: { value: "MISC" } });
    fireEvent.change(screen.getByLabelText("Weight (lb)"), { target: { value: "10" } });
    fireEvent.click(screen.getByLabelText("Attunable"));
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    await waitFor(() =>
      expect(onSubmit).toHaveBeenCalledWith({
        name: "Rope", category: "GENERAL_ITEM", itemType: "MISC", rarity: "COMMON",
        isAttunable: true, weight: 10,
      }),
    );
    expect(onClose).toHaveBeenCalled();
  });

  it("shows base armors grouped without shields and fills the section on pick", () => {
    renderForm();
    fireEvent.change(screen.getByLabelText("Category"), { target: { value: "ARMOR" } });
    expect(screen.queryByLabelText("Item type")).not.toBeInTheDocument();
    expect(screen.queryByLabelText("Base AC")).not.toBeInTheDocument();
    const groups = Array.from(screen.getByLabelText("Base armor").querySelectorAll("optgroup")).map((g) => g.label);
    expect(groups).toEqual(["Medium", "Heavy"]);
    fireEvent.change(screen.getByLabelText("Base armor"), { target: { value: "10" } });
    expect(screen.getByLabelText("Base AC")).toHaveValue(16);
    expect(screen.getByLabelText("STR requirement")).toHaveValue(13);
    expect(screen.getByLabelText("Max ability bonus")).toBeDisabled();
    expect(screen.getByLabelText("Weight (lb)")).toHaveValue(55);
  });

  it("asks before replacing edited section values and keeps them on cancel", () => {
    const confirm = vi.spyOn(window, "confirm").mockReturnValue(false);
    renderForm();
    fireEvent.change(screen.getByLabelText("Category"), { target: { value: "ARMOR" } });
    fireEvent.change(screen.getByLabelText("Base armor"), { target: { value: "4" } });
    fireEvent.change(screen.getByLabelText("Flat bonus"), { target: { value: "2" } });
    fireEvent.change(screen.getByLabelText("Base armor"), { target: { value: "10" } });
    expect(confirm).toHaveBeenCalledWith("Replace your changes with the values of Chain Mail?");
    expect(screen.getByLabelText("Base armor")).toHaveValue("4");
    expect(screen.getByLabelText("Flat bonus")).toHaveValue(2);
  });

  it("does not ask when the section still has the base values", () => {
    const confirm = vi.spyOn(window, "confirm");
    renderForm();
    fireEvent.change(screen.getByLabelText("Category"), { target: { value: "ARMOR" } });
    fireEvent.change(screen.getByLabelText("Base armor"), { target: { value: "4" } });
    fireEvent.change(screen.getByLabelText("Base armor"), { target: { value: "10" } });
    expect(confirm).not.toHaveBeenCalled();
    expect(screen.getByLabelText("Base AC")).toHaveValue(16);
  });

  it("creates a weapon with base id, attack ability and changed damages", async () => {
    const { onSubmit } = renderForm();
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Fang" } });
    fireEvent.change(screen.getByLabelText("Category"), { target: { value: "WEAPON" } });
    fireEvent.change(screen.getByLabelText("Rarity"), { target: { value: "RARE" } });
    fireEvent.change(screen.getByLabelText("Base weapon"), { target: { value: "2" } });
    expect(screen.getByLabelText("Attack ability")).toHaveValue("DEX");
    fireEvent.click(screen.getByRole("button", { name: "+ Add Damage" }));
    fireEvent.change(screen.getByLabelText("Damage type 2"), { target: { value: "POISON" } });
    fireEvent.click(screen.getByLabelText("Reach"));
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    await waitFor(() =>
      expect(onSubmit).toHaveBeenCalledWith({
        name: "Fang", category: "WEAPON", rarity: "RARE", isAttunable: false,
        weapon: {
          baseWeaponId: 2,
          attackAbility: "DEX",
          properties: ["FINESSE", "LIGHT", "REACH", "THROWN"],
          damages: [
            { die: "D4", amount: 1, baseDamage: null, damageType: "PIERCING" },
            { die: "D6", amount: 1, baseDamage: null, damageType: "POISON" },
          ],
        },
      }),
    );
  });

  it("creates a weapon with a chosen mastery, and lets it be cleared", async () => {
    const { onSubmit } = renderForm();
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Fang" } });
    fireEvent.change(screen.getByLabelText("Category"), { target: { value: "WEAPON" } });
    fireEvent.change(screen.getByLabelText("Base weapon"), { target: { value: "2" } });
    // dagger's base mastery is "NICK".
    expect(screen.getByLabelText("Mastery")).toHaveValue("NICK");
    fireEvent.change(screen.getByLabelText("Mastery"), { target: { value: "" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    await waitFor(() =>
      expect(onSubmit).toHaveBeenCalledWith({
        name: "Fang", category: "WEAPON", rarity: "COMMON", isAttunable: false,
        weapon: { baseWeaponId: 2, attackAbility: "DEX", mastery: null },
      }),
    );
  });

  it("shows client validation errors without submitting", () => {
    const { onSubmit } = renderForm();
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Plate" } });
    fireEvent.change(screen.getByLabelText("Category"), { target: { value: "ARMOR" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(screen.getByText("Pick a base armor.")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("shows the server message and stays open", async () => {
    const onSubmit = vi.fn().mockRejectedValue(new Error("value can have at most 2 decimal places"));
    const onClose = vi.fn();
    render(<ItemFormModal baseArmors={[]} baseWeapons={[]} onClose={onClose} onSubmit={onSubmit} />);
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Rope" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(await screen.findByText("value can have at most 2 decimal places")).toBeInTheDocument();
    expect(onClose).not.toHaveBeenCalled();
  });
});

describe("ItemFormModal — edit", () => {
  it("shows the category as fixed text and sends only changes", async () => {
    const item = makeArmorItem();
    const { onSubmit } = renderForm({ item });
    expect(screen.queryByLabelText("Category")).not.toBeInTheDocument();
    // The fieldset legend is also "Armor", so scope to the fixed category text.
    expect(screen.getByText("Category").nextSibling).toHaveTextContent("Armor");
    fireEvent.change(screen.getByLabelText("Ability"), { target: { value: "" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    await waitFor(() => expect(onSubmit).toHaveBeenCalledWith({ armor: { ability: null } }));
  });

  it("edits a weapon's mastery", async () => {
    const item = makeWeaponItem();
    const { onSubmit } = renderForm({ item });
    expect(screen.getByLabelText("Mastery")).toHaveValue("VEX");
    fireEvent.change(screen.getByLabelText("Mastery"), { target: { value: "SAP" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    await waitFor(() => expect(onSubmit).toHaveBeenCalledWith({ weapon: { mastery: "SAP" } }));
  });

  it("closes without a request when nothing changed", () => {
    const { onSubmit, onClose } = renderForm({ item: makeWeaponItem() });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(onSubmit).not.toHaveBeenCalled();
    expect(onClose).toHaveBeenCalled();
  });

  it("locks Attunable while the item has attunement-only abilities", () => {
    const item = makeItem({
      isAttunable: true,
      actions: [makeAction({ requiresAttunement: true })],
    });
    renderForm({ item });
    expect(screen.getByLabelText("Attunable")).toBeDisabled();
    expect(screen.getByText("Remove the attunement-only actions and passives first.")).toBeInTheDocument();
  });

  it("keeps Attunable editable otherwise", () => {
    renderForm({ item: makeItem({ isAttunable: true }) });
    expect(screen.getByLabelText("Attunable")).toBeEnabled();
  });
});
