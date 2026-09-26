import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import CreateFeatModal from "./CreateFeatModal";

describe("CreateFeatModal", () => {
  it("creates a feat with an empty prerequisite list", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const onClose = vi.fn();
    render(<CreateFeatModal onClose={onClose} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "  Tough (Nox) " } });
    fireEvent.click(screen.getByLabelText("Repeatable"));
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    await waitFor(() =>
      expect(onSubmit).toHaveBeenCalledWith({
        name: "Tough (Nox)", description: null, repeatable: true, prerequisites: [],
      }),
    );
    expect(onClose).toHaveBeenCalled();
  });

  it("requires a name and shows the server's message inline", async () => {
    const onSubmit = vi.fn().mockRejectedValue(new Error("Tough is an SRD feat"));
    render(<CreateFeatModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.click(screen.getByRole("button", { name: "Create" }));
    expect(screen.getByText("Name is required.")).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Tough" } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));
    expect(await screen.findByText("Tough is an SRD feat")).toBeInTheDocument();
  });
});
