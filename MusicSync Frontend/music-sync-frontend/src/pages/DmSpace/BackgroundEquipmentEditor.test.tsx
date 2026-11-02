import { describe, it, expect, vi } from "vitest";
import { useState } from "react";
import { render, screen, fireEvent } from "@testing-library/react";
import BackgroundEquipmentEditor from "./BackgroundEquipmentEditor";
import { EquipmentDraftRow } from "./backgroundEquipment";

const ITEMS = [
  { id: 8, name: "Shortsword" },
  { id: 9, name: "Dagger" },
  { id: 12, name: "Rope" },
];

// Holds the draft the way BackgroundDetail does and exposes every change.
function Harness({
  initial = [],
  itemsError = null,
  onChange,
}: {
  initial?: EquipmentDraftRow[];
  itemsError?: string | null;
  onChange?: (rows: EquipmentDraftRow[]) => void;
}) {
  const [rows, setRows] = useState(initial);
  return (
    <BackgroundEquipmentEditor
      rows={rows}
      items={ITEMS}
      itemsError={itemsError}
      onChange={(next) => {
        setRows(next);
        onChange?.(next);
      }}
    />
  );
}

describe("BackgroundEquipmentEditor", () => {
  it("adds a row with an item", () => {
    const onChange = vi.fn();
    render(<Harness onChange={onChange} />);

    fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
    fireEvent.change(screen.getByLabelText("Row 1 add item"), { target: { value: "12" } });

    expect(screen.getByText("Rope")).toBeInTheDocument();
    expect(onChange).toHaveBeenLastCalledWith([
      { key: expect.any(String), quantity: 1, label: "", items: [{ id: 12, name: "Rope" }] },
    ]);
    // One item is fixed equipment: no label field.
    expect(screen.queryByLabelText("Row 1 label")).toBeNull();
  });

  it("makes a choice of a second item and shows the label field", () => {
    render(<Harness initial={[{ quantity: 1, label: "", items: [{ id: 8, name: "Shortsword" }] }]} />);
    expect(screen.queryByLabelText("Row 1 label")).toBeNull();

    fireEvent.change(screen.getByLabelText("Row 1 add item"), { target: { value: "9" } });

    expect(screen.getByLabelText("Row 1 label")).toBeInTheDocument();
    expect(screen.getByText("Dagger")).toBeInTheDocument();
  });

  it("filters the items by the search text and hides the ones already in the row", () => {
    render(<Harness initial={[{ quantity: 1, label: "", items: [{ id: 8, name: "Shortsword" }] }]} />);
    const picker = screen.getByLabelText("Row 1 add item");
    const optionNames = () => Array.from(picker.querySelectorAll("option")).map((o) => o.textContent);

    expect(optionNames()).toEqual(["Add an item...", "Dagger", "Rope"]);
    fireEvent.change(screen.getByLabelText("Row 1 search"), { target: { value: "rop" } });
    expect(optionNames()).toEqual(["Add an item...", "Rope"]);
  });

  it("moves and removes rows by position", () => {
    const onChange = vi.fn();
    render(
      <Harness
        onChange={onChange}
        initial={[
          { quantity: 1, label: "", items: [{ id: 8, name: "Shortsword" }] },
          { quantity: 3, label: "", items: [{ id: 12, name: "Rope" }] },
        ]}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "Move row 2 up" }));
    expect(onChange.mock.lastCall![0].map((r: EquipmentDraftRow) => r.items[0].name)).toEqual(["Rope", "Shortsword"]);

    fireEvent.click(screen.getByRole("button", { name: "Remove row 1" }));
    expect(onChange.mock.lastCall![0].map((r: EquipmentDraftRow) => r.items[0].name)).toEqual(["Shortsword"]);
    expect(screen.queryByLabelText("Row 2 quantity")).toBeNull();
  });

  it("keeps a row's search text with the row when another row is removed", () => {
    render(
      <Harness
        initial={[
          { key: "a", quantity: 1, label: "", items: [{ id: 8, name: "Shortsword" }] },
          { key: "b", quantity: 3, label: "", items: [{ id: 12, name: "Rope" }] },
        ]}
      />,
    );
    fireEvent.change(screen.getByLabelText("Row 2 search"), { target: { value: "dag" } });

    fireEvent.click(screen.getByRole("button", { name: "Remove row 1" }));

    expect(screen.getByLabelText("Row 1 search")).toHaveValue("dag");
  });

  it("removes an item from a row", () => {
    const onChange = vi.fn();
    render(
      <Harness
        onChange={onChange}
        initial={[
          {
            quantity: 1,
            label: "A weapon",
            items: [
              { id: 8, name: "Shortsword" },
              { id: 9, name: "Dagger" },
            ],
          },
        ]}
      />,
    );
    fireEvent.click(screen.getByRole("button", { name: "Remove Dagger from row 1" }));
    expect(onChange).toHaveBeenLastCalledWith([
      { quantity: 1, label: "A weapon", items: [{ id: 8, name: "Shortsword" }] },
    ]);
  });

  it("keeps an item that is missing from the list and shows it as Item #id", () => {
    const onChange = vi.fn();
    render(<Harness onChange={onChange} initial={[{ quantity: 2, label: "", items: [{ id: 99 }] }]} />);

    expect(screen.getByText("Item #99")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Row 1 quantity"), { target: { value: "3" } });
    // The id travels on unchanged.
    expect(onChange).toHaveBeenLastCalledWith([{ quantity: 3, label: "", items: [{ id: 99 }] }]);
  });

  it("says the item list failed to load and keeps the rows", () => {
    render(
      <Harness
        itemsError="Failed to load the item list."
        initial={[{ quantity: 1, label: "", items: [{ id: 8, name: "Shortsword" }] }]}
      />,
    );
    expect(screen.getByText("Failed to load the item list.")).toBeInTheDocument();
    expect(screen.getByText("Shortsword")).toBeInTheDocument();
    expect(screen.getByLabelText("Row 1 quantity")).toBeInTheDocument();
  });
});
