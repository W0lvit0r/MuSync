import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import CreateBackgroundModal from "./CreateBackgroundModal";

describe("CreateBackgroundModal", () => {
  it("creates a background with no gold and no equipment", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const onClose = vi.fn();
    render(<CreateBackgroundModal onClose={onClose} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "  Soldier (Nox) " } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    await waitFor(() =>
      expect(onSubmit).toHaveBeenCalledWith({ name: "Soldier (Nox)", description: null, gold: 0, equipment: [] }),
    );
    expect(onClose).toHaveBeenCalled();
  });

  it("requires a name and shows the server's message inline", async () => {
    const onSubmit = vi.fn().mockRejectedValue(new Error("Acolyte is an SRD background"));
    render(<CreateBackgroundModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.click(screen.getByRole("button", { name: "Create" }));
    expect(screen.getByText("Name is required.")).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Acolyte" } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));
    expect(await screen.findByText("Acolyte is an SRD background")).toBeInTheDocument();
  });
});
