import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import ActionFormModal from "./ActionFormModal";
import { ActionDTO } from "@/types/ClassesTypes";

function action(overrides: Partial<ActionDTO>): ActionDTO {
  return {
    id: 1, name: "Untitled Action", actionType: "ACTION", isAttack: false, description: "Untitled", requiresAttunement: false, attackModifier: null, weaponAttack: false,
    parentActionId: null, mainAbility: null, range: null, durationAmount: null,
    durationUnit: null, damages: [], ...overrides,
  };
}

describe("ActionFormModal", () => {
  it("submits a non-attack body with no attack-only fields", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<ActionFormModal siblingActions={[]} onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Rage" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      actionType: "ACTION",
      isAttack: false,
      name: "Rage",
      description: "Rage",
    });
  });

  it("reveals attack fields and submits all of them plus damages when isAttack is checked", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<ActionFormModal siblingActions={[]} onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Greataxe Swing" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Greataxe Swing" } });
    fireEvent.click(screen.getByLabelText("Is attack?"));
    fireEvent.change(screen.getByLabelText("Main ability"), { target: { value: "STR" } });
    fireEvent.change(screen.getByLabelText("Range (ft)"), { target: { value: "5" } });
    fireEvent.change(screen.getByLabelText("Duration amount"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Duration unit"), { target: { value: "ROUNDS" } });
    fireEvent.click(screen.getByRole("button", { name: "+ Add Damage" }));
    fireEvent.change(screen.getByLabelText("Die 1"), { target: { value: "D12" } });
    fireEvent.change(screen.getByLabelText("Damage type 1"), { target: { value: "SLASHING" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      actionType: "ACTION",
      isAttack: true,
      name: "Greataxe Swing",
      description: "Greataxe Swing",
      mainAbility: "STR",
      range: 5,
      durationAmount: 1,
      durationUnit: "ROUNDS",
      damages: [{ die: "D12", amount: 1, baseDamage: null, damageType: "SLASHING" }],
    });
  });

  it("only offers eligible actions as ParentAction options", () => {
    const siblings = [
      action({ id: 2, name: "Channel Divinity", isAttack: false, parentActionId: null }),
      action({ id: 3, name: "An Attack", isAttack: true, parentActionId: null }),
      action({ id: 4, name: "Already A Sub", isAttack: false, parentActionId: 2 }),
    ];
    render(<ActionFormModal siblingActions={siblings} onClose={vi.fn()} onSubmit={vi.fn()} />);

    const select = screen.getByLabelText("Parent action");
    const optionLabels = Array.from(select.querySelectorAll("option")).map((o) => o.textContent);
    expect(optionLabels).toContain("Channel Divinity");
    expect(optionLabels).not.toContain("An Attack");
    expect(optionLabels).not.toContain("Already A Sub");
  });

  it("keeps the ParentAction picker available even when isAttack is checked", () => {
    const siblings = [action({ id: 2, description: "Channel Divinity" })];
    render(<ActionFormModal siblingActions={siblings} onClose={vi.fn()} onSubmit={vi.fn()} />);

    fireEvent.click(screen.getByLabelText("Is attack?"));

    expect(screen.getByLabelText("Parent action")).toBeEnabled();
  });

  it("disables Is attack? with a note when editing an action that has Sub-Actions", () => {
    const editing = action({ id: 1, description: "Channel Divinity", isAttack: false });
    const siblings = [action({ id: 2, description: "Turn Undead", parentActionId: 1 })];
    render(
      <ActionFormModal
        initial={editing}
        siblingActions={siblings}
        onClose={vi.fn()}
        onSubmit={vi.fn()}
      />,
    );

    expect(screen.getByLabelText("Is attack?")).toBeDisabled();
    expect(screen.getByText(/can't become an attack/i)).toBeInTheDocument();
  });

  it("disables the Parent action picker when editing an action that has Sub-Actions", () => {
    const editing = action({ id: 1, description: "Channel Divinity", isAttack: false });
    const siblings = [action({ id: 2, description: "Turn Undead", parentActionId: 1 })];
    render(
      <ActionFormModal
        initial={editing}
        siblingActions={siblings}
        onClose={vi.fn()}
        onSubmit={vi.fn()}
      />,
    );

    expect(screen.getByLabelText("Parent action")).toBeDisabled();
  });

  it("sends the attack modifier and requiresAttunement for item attacks", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(
      <ActionFormModal siblingActions={[]} requiresAttunement onClose={vi.fn()} onSubmit={onSubmit} />,
    );
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Fire Bolt" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Fire Bolt" } });
    fireEvent.click(screen.getByLabelText("Is attack?"));
    fireEvent.change(screen.getByLabelText("Attack modifier"), { target: { value: "2" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      actionType: "ACTION", isAttack: true, name: "Fire Bolt", description: "Fire Bolt",
      mainAbility: "STR", range: 5, durationAmount: 1, durationUnit: "ROUNDS",
      damages: [], attackModifier: 2, requiresAttunement: true,
    });
  });

  it("sends requiresAttunement false for non-attacks when given", () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(
      <ActionFormModal siblingActions={[]} requiresAttunement={false} onClose={vi.fn()} onSubmit={onSubmit} />,
    );
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Glow" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Glow" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(onSubmit).toHaveBeenCalledWith({
      actionType: "ACTION", isAttack: false, name: "Glow", description: "Glow", requiresAttunement: false,
    });
  });

  it("pre-fills the attack modifier and omits it once cleared", () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const editing = action({
      isAttack: true, description: "Hit", mainAbility: "DEX", range: 30,
      durationAmount: 1, durationUnit: "ROUNDS", attackModifier: 3,
    });
    render(<ActionFormModal initial={editing} siblingActions={[]} onClose={vi.fn()} onSubmit={onSubmit} />);
    expect(screen.getByLabelText("Attack modifier")).toHaveValue(3);
    fireEvent.change(screen.getByLabelText("Attack modifier"), { target: { value: "" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(onSubmit.mock.calls[0][0]).not.toHaveProperty("attackModifier");
  });

  it("rejects a fractional attack modifier", () => {
    const onSubmit = vi.fn();
    render(<ActionFormModal siblingActions={[]} onClose={vi.fn()} onSubmit={onSubmit} />);
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Hit" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Hit" } });
    fireEvent.click(screen.getByLabelText("Is attack?"));
    fireEvent.change(screen.getByLabelText("Attack modifier"), { target: { value: "1.5" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText("Attack modifier must be a whole number.")).toBeInTheDocument();
  });

  it("submits the name alongside the description", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<ActionFormModal siblingActions={[]} onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "  Rage  " } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "You fly into a rage." } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      actionType: "ACTION",
      isAttack: false,
      name: "Rage",
      description: "You fly into a rage.",
    });
  });

  it("refuses to submit a blank name", async () => {
    const onSubmit = vi.fn();
    render(<ActionFormModal siblingActions={[]} onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText("Name is required.")).toBeInTheDocument();
  });

  it("refuses to submit a name over 120 characters", async () => {
    const onSubmit = vi.fn();
    render(<ActionFormModal siblingActions={[]} onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "a".repeat(121) } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText("Name must be at most 120 characters.")).toBeInTheDocument();
  });
});
