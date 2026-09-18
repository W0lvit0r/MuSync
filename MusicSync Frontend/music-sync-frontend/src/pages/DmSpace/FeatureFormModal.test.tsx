import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import FeatureFormModal from "./FeatureFormModal";
import { FeatureDTO } from "@/types/ClassesTypes";

describe("FeatureFormModal", () => {
  it("submits level/description with no maxUses/regainAt when Limited use is unchecked", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Unarmored Defense" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Unarmored Defense" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      level: 1,
      name: "Unarmored Defense",
      description: "Unarmored Defense",
    });
  });

  it("submits maxUses and regainAt together when Limited use is checked", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Rage" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByLabelText("Limited use?"));
    fireEvent.change(screen.getByLabelText("Max uses"), { target: { value: "2" } });
    fireEvent.change(screen.getByLabelText("Regains at"), { target: { value: "LONG_REST" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      level: 1,
      name: "Rage",
      description: "Rage",
      maxUses: 2,
      regainAt: "LONG_REST",
    });
  });

  it("pre-fills from an existing feature and shows the limited-use fields", () => {
    const feature: FeatureDTO = {
      id: 10, name: "Rage", level: 1, description: "Rage", maxUses: 2, regainAt: "LONG_REST", actions: [], passives: [],
    };
    render(<FeatureFormModal initial={feature} onClose={vi.fn()} onSubmit={vi.fn()} />);

    expect(screen.getByLabelText("Name")).toHaveValue("Rage");
    expect(screen.getByLabelText("Level")).toHaveValue(1);
    expect(screen.getByLabelText("Description")).toHaveValue("Rage");
    expect(screen.getByLabelText("Limited use?")).toBeChecked();
    expect(screen.getByLabelText("Max uses")).toHaveValue(2);
  });

  it("shows the thrown error message and does not close on failure", async () => {
    const onSubmit = vi.fn().mockRejectedValue(new Error("Both-or-neither."));
    const onClose = vi.fn();
    render(<FeatureFormModal onClose={onClose} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Rage" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(await screen.findByText("Both-or-neither.")).toBeInTheDocument();
    expect(onClose).not.toHaveBeenCalled();
  });

  it("submits the name alongside the description", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "  Rage  " } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "You fly into a rage." } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      level: 1,
      name: "Rage",
      description: "You fly into a rage.",
    });
  });

  it("refuses to submit a blank name", async () => {
    const onSubmit = vi.fn();
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText("Name is required.")).toBeInTheDocument();
  });

  it("refuses to submit a name over 120 characters", async () => {
    const onSubmit = vi.fn();
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "a".repeat(121) } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText("Name must be at most 120 characters.")).toBeInTheDocument();
  });
});
