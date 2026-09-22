import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import PickCountsEditor from "./PickCountsEditor";

const ROWS = [
  { level: 3, picks: 2 },
  { level: 5, picks: 3 },
];

describe("PickCountsEditor", () => {
  it("renders the rows as text with no inputs when read-only", () => {
    render(<PickCountsEditor readOnly rows={ROWS} featureLevel={3} />);
    expect(screen.getByText("Level 3: pick 2")).toBeInTheDocument();
    expect(screen.getByText("Level 5: pick 3")).toBeInTheDocument();
    expect(screen.queryAllByRole("spinbutton")).toHaveLength(0);
  });

  it("appends a row one level above the last with the same picks", () => {
    const onChange = vi.fn();
    render(<PickCountsEditor rows={ROWS} featureLevel={3} onChange={onChange} />);
    fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
    expect(onChange).toHaveBeenCalledWith([...ROWS, { level: 6, picks: 3 }]);
  });

  it("reports a picks change", () => {
    const onChange = vi.fn();
    render(<PickCountsEditor rows={ROWS} featureLevel={3} onChange={onChange} />);
    fireEvent.change(screen.getByLabelText("Pick-count row 2 picks"), { target: { value: "4" } });
    expect(onChange).toHaveBeenCalledWith([
      { level: 3, picks: 2 },
      { level: 5, picks: 4 },
    ]);
  });

  it("disables the first row's level input", () => {
    render(<PickCountsEditor rows={ROWS} featureLevel={3} onChange={vi.fn()} />);
    expect(screen.getByLabelText("Pick-count row 1 level")).toBeDisabled();
    expect(screen.getByLabelText("Pick-count row 2 level")).toBeEnabled();
  });

  it("offers Remove row on every row but the first", () => {
    const onChange = vi.fn();
    render(<PickCountsEditor rows={ROWS} featureLevel={3} onChange={onChange} />);
    const removes = screen.getAllByRole("button", { name: "Remove row" });
    expect(removes).toHaveLength(1);
    fireEvent.click(removes[0]);
    expect(onChange).toHaveBeenCalledWith([{ level: 3, picks: 2 }]);
  });
});
