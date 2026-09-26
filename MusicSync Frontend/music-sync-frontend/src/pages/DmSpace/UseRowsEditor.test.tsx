import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import UseRowsEditor from "./UseRowsEditor";

const ROWS = [
  { level: 1, maxUses: 2 },
  { level: 3, maxUses: 3 },
];

describe("UseRowsEditor", () => {
  it("renders the rows as text with no inputs when read-only", () => {
    render(<UseRowsEditor readOnly value={ROWS} />);
    expect(screen.getByText("Level 1: 2")).toBeInTheDocument();
    expect(screen.getByText("Level 3: 3")).toBeInTheDocument();
    expect(screen.queryAllByRole("spinbutton")).toHaveLength(0);
  });

  it("renders 'unlimited' for a read-only row with maxUses null", () => {
    render(<UseRowsEditor readOnly value={[{ level: 20, maxUses: null }]} />);
    expect(screen.getByText("Level 20: unlimited")).toBeInTheDocument();
  });

  it("appends a row one level above the last with the same maxUses", () => {
    const onChange = vi.fn();
    render(<UseRowsEditor value={ROWS} onChange={onChange} />);
    fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
    expect(onChange).toHaveBeenCalledWith([...ROWS, { level: 4, maxUses: 3 }]);
  });

  it("reports a level change", () => {
    const onChange = vi.fn();
    render(<UseRowsEditor value={ROWS} onChange={onChange} />);
    fireEvent.change(screen.getByLabelText("Use row 2 level"), { target: { value: "6" } });
    expect(onChange).toHaveBeenCalledWith([
      { level: 1, maxUses: 2 },
      { level: 6, maxUses: 3 },
    ]);
  });

  it("reports a maxUses change", () => {
    const onChange = vi.fn();
    render(<UseRowsEditor value={ROWS} onChange={onChange} />);
    fireEvent.change(screen.getByLabelText("Use row 1 max uses"), { target: { value: "5" } });
    expect(onChange).toHaveBeenCalledWith([
      { level: 1, maxUses: 5 },
      { level: 3, maxUses: 3 },
    ]);
  });

  it("checking the unlimited box sets maxUses to null and disables the number input", () => {
    const onChange = vi.fn();
    render(<UseRowsEditor value={ROWS} onChange={onChange} />);
    fireEvent.click(screen.getByLabelText("Use row 1 unlimited"));
    expect(onChange).toHaveBeenCalledWith([
      { level: 1, maxUses: null },
      { level: 3, maxUses: 3 },
    ]);
  });

  it("shows the max-uses input disabled once a row is unlimited", () => {
    render(<UseRowsEditor value={[{ level: 1, maxUses: null }]} onChange={vi.fn()} />);
    expect(screen.getByLabelText("Use row 1 max uses")).toBeDisabled();
    expect(screen.getByLabelText("Use row 1 unlimited")).toBeChecked();
  });

  it("unchecking the unlimited box resets maxUses to 1", () => {
    const onChange = vi.fn();
    render(<UseRowsEditor value={[{ level: 1, maxUses: null }]} onChange={onChange} />);
    fireEvent.click(screen.getByLabelText("Use row 1 unlimited"));
    expect(onChange).toHaveBeenCalledWith([{ level: 1, maxUses: 1 }]);
  });

  it("removes a row", () => {
    const onChange = vi.fn();
    render(<UseRowsEditor value={ROWS} onChange={onChange} />);
    fireEvent.click(screen.getAllByRole("button", { name: "Remove row" })[0]);
    expect(onChange).toHaveBeenCalledWith([{ level: 3, maxUses: 3 }]);
  });

  it("adds a first row starting at level 1 with maxUses 1 when empty", () => {
    const onChange = vi.fn();
    render(<UseRowsEditor value={[]} onChange={onChange} />);
    fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
    expect(onChange).toHaveBeenCalledWith([{ level: 1, maxUses: 1 }]);
  });
});
