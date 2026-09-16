import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import SpellFormModal from "./SpellFormModal";
import { makeSpell } from "@/test/spellFixtures";

function change(label: string, value: string) {
  fireEvent.change(screen.getByLabelText(label), { target: { value } });
}

describe("SpellFormModal", () => {
  it("requires a name in create mode", () => {
    const onSubmit = vi.fn();
    render(<SpellFormModal mode="create" onClose={vi.fn()} onSubmit={onSubmit} />);

    expect(screen.getByRole("heading", { name: "New Spell" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    expect(screen.getByText("Name is required.")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("shows conditional fields only when they apply", () => {
    render(<SpellFormModal mode="create" onClose={vi.fn()} onSubmit={vi.fn()} />);

    expect(screen.getByLabelText("Range (ft)")).toBeInTheDocument();
    change("Range", "SELF");
    expect(screen.queryByLabelText("Range (ft)")).not.toBeInTheDocument();

    expect(screen.queryByLabelText("Area size (ft)")).not.toBeInTheDocument();
    change("Area shape", "CONE");
    expect(screen.getByLabelText("Area size (ft)")).toBeInTheDocument();
    expect(screen.queryByLabelText("Line width (ft)")).not.toBeInTheDocument();
    change("Area shape", "LINE");
    expect(screen.getByLabelText("Line width (ft)")).toBeInTheDocument();

    expect(screen.queryByLabelText("Material description")).not.toBeInTheDocument();
    fireEvent.click(screen.getByLabelText("Material (M)"));
    expect(screen.getByLabelText("Material description")).toBeInTheDocument();

    expect(screen.queryByLabelText("Duration")).not.toBeInTheDocument();
    change("Duration unit", "HOUR");
    expect(screen.getByLabelText("Duration")).toBeInTheDocument();
  });

  it("submits the built request and closes", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const onClose = vi.fn();
    render(<SpellFormModal mode="create" onClose={onClose} onSubmit={onSubmit} />);

    change("Name", "Zap");
    change("Level", "1");
    change("School", "EVOCATION");
    change("Casting time", "BONUS_ACTION");
    change("Range (ft)", "60");
    fireEvent.click(screen.getByLabelText("Verbal (V)"));
    fireEvent.click(screen.getByLabelText("Concentration"));
    change("Duration unit", "MINUTE");
    change("Duration", "10");
    change("Description", "Zaps a creature.");
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    await waitFor(() => expect(onClose).toHaveBeenCalled());
    expect(onSubmit).toHaveBeenCalledWith({
      name: "Zap",
      level: 1,
      school: "EVOCATION",
      castingTime: "BONUS_ACTION",
      castingTimeAmount: 1,
      rangeType: "RANGED",
      rangeFeet: 60,
      areaOfEffectShape: "NONE",
      areaOfEffectSize: null,
      areaOfEffectSize2: null,
      verbalComponent: true,
      somaticComponent: false,
      materialComponent: false,
      materialDescription: null,
      concentration: true,
      ritual: false,
      duration: 10,
      durationUnit: "MINUTE",
      description: "Zaps a creature.",
      higherLevelDescription: null,
    });
  });

  it("prefills edit mode and saves", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(
      <SpellFormModal
        mode="edit"
        initial={makeSpell({ id: 9, campaignId: 7, name: "Zap" })}
        onClose={vi.fn()}
        onSubmit={onSubmit}
      />,
    );

    expect(screen.getByRole("heading", { name: "Edit Spell" })).toBeInTheDocument();
    expect(screen.getByLabelText("Name")).toHaveValue("Zap");
    expect(screen.getByLabelText("Area size (ft)")).toHaveValue(20);
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    await waitFor(() => expect(onSubmit).toHaveBeenCalled());
    expect(onSubmit.mock.calls[0][0]).toMatchObject({ name: "Zap", areaOfEffectSize: 20 });
  });

  it("prefills copy mode with the homebrew suffix", () => {
    render(
      <SpellFormModal mode="copy" initial={makeSpell()} onClose={vi.fn()} onSubmit={vi.fn()} />,
    );

    expect(screen.getByRole("heading", { name: "Copy as Homebrew" })).toBeInTheDocument();
    expect(screen.getByLabelText("Name")).toHaveValue("Fireball (Homebrew)");
    expect(screen.getByRole("button", { name: "Create copy" })).toBeInTheDocument();
  });

  it("shows backend errors inline and stays open", async () => {
    const onClose = vi.fn();
    const onSubmit = vi
      .fn()
      .mockRejectedValue(new Error("a spell named 'Zap' already exists in this campaign"));
    render(<SpellFormModal mode="create" onClose={onClose} onSubmit={onSubmit} />);

    change("Name", "Zap");
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    expect(
      await screen.findByText("a spell named 'Zap' already exists in this campaign"),
    ).toBeInTheDocument();
    expect(onClose).not.toHaveBeenCalled();
  });
});
