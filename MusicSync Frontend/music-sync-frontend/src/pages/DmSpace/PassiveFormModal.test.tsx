import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import PassiveFormModal from "./PassiveFormModal";
import { PassiveDTO } from "@/types/ClassesTypes";

describe("PassiveFormModal", () => {
  it("submits trimmed name and description only (no effects)", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const onClose = vi.fn();
    render(<PassiveFormModal onClose={onClose} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: " Unarmored Defense " } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: " AC = 10 + DEX + CON " } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      name: "Unarmored Defense",
      description: "AC = 10 + DEX + CON",
    });
    await vi.waitFor(() => expect(onClose).toHaveBeenCalled());
  });

  it("requires both name and description", () => {
    const onSubmit = vi.fn();
    render(<PassiveFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(screen.getByText("Name is required.")).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "UD" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(screen.getByText("Description is required.")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("pre-fills from an existing passive", () => {
    const passive: PassiveDTO = { id: 50, name: "UD", description: "desc", effects: [], requiresAttunement: false };
    render(<PassiveFormModal initial={passive} onClose={vi.fn()} onSubmit={vi.fn()} />);

    expect(screen.getByText("Edit Passive")).toBeInTheDocument();
    expect(screen.getByLabelText("Name")).toHaveValue("UD");
    expect(screen.getByLabelText("Description")).toHaveValue("desc");
  });

  it("shows the thrown error message and does not close on failure", async () => {
    const onSubmit = vi.fn().mockRejectedValue(new Error("name must not be blank"));
    const onClose = vi.fn();
    render(<PassiveFormModal onClose={onClose} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "UD" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "d" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(await screen.findByText("name must not be blank")).toBeInTheDocument();
    expect(onClose).not.toHaveBeenCalled();
  });

  it("passes requiresAttunement through when given", () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<PassiveFormModal requiresAttunement onClose={vi.fn()} onSubmit={onSubmit} />);
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Glow" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Sheds light." } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(onSubmit).toHaveBeenCalledWith({
      name: "Glow", description: "Sheds light.", requiresAttunement: true,
    });
  });
});
