import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import ClassList from "./ClassList";
import { ClassDTO } from "@/types/ClassesTypes";

function cls(overrides: Partial<ClassDTO>): ClassDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Barbarian",
    casterProgression: null,
    hitDie: null,
    mainAbilities: [],
    replacesClassId: null,
    budgets: [],
    features: [],
    ...overrides,
  };
}

function baseProps() {
  return {
    classes: [cls({ id: 1, name: "Barbarian" }), cls({ id: 2, name: "Wizard" })],
    selectedClassId: 1,
    onSelect: vi.fn(),
    onCreate: vi.fn().mockResolvedValue(undefined),
    onRename: vi.fn().mockResolvedValue(undefined),
    onDelete: vi.fn().mockResolvedValue(undefined),
  };
}

describe("ClassList", () => {
  it("renders every class and highlights the selected one", () => {
    render(<ClassList {...baseProps()} />);
    const barbarianRow = screen.getByText("Barbarian").closest("[data-class-id]");
    const wizardRow = screen.getByText("Wizard").closest("[data-class-id]");
    expect(barbarianRow).toHaveAttribute("data-selected", "true");
    expect(wizardRow).toHaveAttribute("data-selected", "false");
  });

  it("calls onSelect when a row is clicked", () => {
    const props = baseProps();
    render(<ClassList {...props} />);
    fireEvent.click(screen.getByText("Wizard"));
    expect(props.onSelect).toHaveBeenCalledWith(2);
  });

  it("opens a create-class modal and calls onCreate with the entered name", async () => {
    const props = baseProps();
    render(<ClassList {...props} />);
    fireEvent.click(screen.getByRole("button", { name: "+ New Class" }));
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Rogue" } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));
    expect(props.onCreate).toHaveBeenCalledWith("Rogue");
  });

  it("deletes a class after confirmation", () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = baseProps();
    render(<ClassList {...props} />);
    fireEvent.click(screen.getAllByRole("button", { name: /delete/i })[0]);
    expect(props.onDelete).toHaveBeenCalledWith(1);
  });

  it("does not delete when the confirmation is declined", () => {
    vi.spyOn(window, "confirm").mockReturnValue(false);
    const props = baseProps();
    render(<ClassList {...props} />);
    fireEvent.click(screen.getAllByRole("button", { name: /delete/i })[0]);
    expect(props.onDelete).not.toHaveBeenCalled();
  });

  it("surfaces the error message inline when onDelete rejects", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = baseProps();
    props.onDelete = vi.fn().mockRejectedValue(new Error("Cannot delete class in use."));
    render(<ClassList {...props} />);
    fireEvent.click(screen.getAllByRole("button", { name: /delete/i })[0]);
    expect(await screen.findByText("Cannot delete class in use.")).toBeInTheDocument();
  });

  it("surfaces the error message inline when onRename rejects", async () => {
    const props = baseProps();
    props.onRename = vi.fn().mockRejectedValue(
      new Error("A class with that name already exists."),
    );
    render(<ClassList {...props} />);
    fireEvent.click(screen.getByRole("button", { name: "Rename Barbarian" }));
    fireEvent.change(screen.getByDisplayValue("Barbarian"), {
      target: { value: "Wizard" },
    });
    fireEvent.keyDown(screen.getByDisplayValue("Wizard"), { key: "Enter" });
    expect(
      await screen.findByText("A class with that name already exists."),
    ).toBeInTheDocument();
  });
});
