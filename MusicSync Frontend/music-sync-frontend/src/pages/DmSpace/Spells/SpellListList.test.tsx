import { describe, it, expect, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import SpellListList, { SpellListListProps } from "./SpellListList";
import { SpellListDTO } from "@/types/SpellsTypes";

function list(id: number, name: string): SpellListDTO {
  return { id, campaignId: 7, name, globalClasses: [], homebrewClasses: [], spells: [] };
}

function renderList(overrides: Partial<SpellListListProps> = {}) {
  const props: SpellListListProps = {
    lists: [list(1, "Wizard List"), list(2, "Cleric List")],
    selectedListId: 1,
    onSelect: vi.fn(),
    onCreate: vi.fn().mockResolvedValue(undefined),
    onRename: vi.fn().mockResolvedValue(undefined),
    onDelete: vi.fn().mockResolvedValue(undefined),
    ...overrides,
  };
  const utils = render(<SpellListList {...props} />);
  return { ...utils, props };
}

beforeEach(() => {
  vi.restoreAllMocks();
});

describe("SpellListList", () => {
  it("renders the lists, marks the selected one and selects on click", () => {
    const { container, props } = renderList();

    expect(container.querySelector('[data-list-id="1"]')).toHaveAttribute("data-selected", "true");
    fireEvent.click(screen.getByText("Cleric List"));
    expect(props.onSelect).toHaveBeenCalledWith(2);
  });

  it("renames a list on Enter", async () => {
    const { props } = renderList();

    fireEvent.click(screen.getByRole("button", { name: "Rename Wizard List" }));
    const input = screen.getByDisplayValue("Wizard List");
    fireEvent.change(input, { target: { value: "  Arcane List " } });
    fireEvent.keyDown(input, { key: "Enter" });

    await waitFor(() => expect(props.onRename).toHaveBeenCalledWith(1, "Arcane List"));
    expect(props.onSelect).not.toHaveBeenCalled();
  });

  it("shows rename errors", async () => {
    renderList({ onRename: vi.fn().mockRejectedValue(new Error("name taken")) });

    fireEvent.click(screen.getByRole("button", { name: "Rename Wizard List" }));
    const input = screen.getByDisplayValue("Wizard List");
    fireEvent.change(input, { target: { value: "Cleric List" } });
    fireEvent.keyDown(input, { key: "Enter" });

    expect(await screen.findByText("name taken")).toBeInTheDocument();
  });

  it("deletes a list only after confirming", async () => {
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    const { props } = renderList();

    fireEvent.click(screen.getByRole("button", { name: "Delete Wizard List" }));
    expect(props.onDelete).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole("button", { name: "Delete Wizard List" }));
    await waitFor(() => expect(props.onDelete).toHaveBeenCalledWith(1));
    expect(confirm).toHaveBeenCalledWith('Delete spell list "Wizard List"?');
  });

  it("creates a list from the modal", async () => {
    const { props } = renderList();

    fireEvent.click(screen.getByRole("button", { name: "+ New Spell List" }));
    expect(screen.getByRole("heading", { name: "New Spell List" })).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: " Druid List " } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    await waitFor(() => expect(props.onCreate).toHaveBeenCalledWith("Druid List"));
    await waitFor(() =>
      expect(screen.queryByRole("heading", { name: "New Spell List" })).not.toBeInTheDocument(),
    );
  });

  it("keeps the modal open and shows create errors", async () => {
    renderList({ onCreate: vi.fn().mockRejectedValue(new Error("Save or discard your changes first.")) });

    fireEvent.click(screen.getByRole("button", { name: "+ New Spell List" }));
    fireEvent.click(screen.getByRole("button", { name: "Create" }));
    expect(screen.getByText("Name is required.")).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Druid List" } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    expect(await screen.findByText("Save or discard your changes first.")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "New Spell List" })).toBeInTheDocument();
  });
});
