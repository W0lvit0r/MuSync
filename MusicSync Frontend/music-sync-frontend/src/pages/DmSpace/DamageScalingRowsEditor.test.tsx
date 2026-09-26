import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import DamageScalingRowsEditor from "./DamageScalingRowsEditor";

const ROWS = [
  { classLevel: 5, amount: 3, die: null, flatDamage: null },
  { classLevel: 11, amount: null, die: "D8" as const, flatDamage: null },
];

describe("DamageScalingRowsEditor", () => {
  it("renders the rows as text with no inputs when read-only", () => {
    render(<DamageScalingRowsEditor readOnly value={ROWS} />);
    expect(screen.getByText("Level 5: amount 3")).toBeInTheDocument();
    expect(screen.getByText("Level 11: die D8")).toBeInTheDocument();
    expect(screen.queryAllByRole("spinbutton")).toHaveLength(0);
  });

  it("renders 'no change' for a read-only row with every column null", () => {
    render(
      <DamageScalingRowsEditor
        readOnly
        value={[{ classLevel: 4, amount: null, die: null, flatDamage: null }]}
      />,
    );
    expect(screen.getByText("Level 4: no change")).toBeInTheDocument();
  });

  it("appends a row one level above the last, all columns unchanged", () => {
    const onChange = vi.fn();
    render(<DamageScalingRowsEditor value={ROWS} onChange={onChange} />);
    fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
    expect(onChange).toHaveBeenCalledWith([
      ...ROWS,
      { classLevel: 12, amount: null, die: null, flatDamage: null },
    ]);
  });

  it("adds a first row starting at level 2 when empty", () => {
    const onChange = vi.fn();
    render(<DamageScalingRowsEditor value={[]} onChange={onChange} />);
    fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
    expect(onChange).toHaveBeenCalledWith([
      { classLevel: 2, amount: null, die: null, flatDamage: null },
    ]);
  });

  it("reports a level change", () => {
    const onChange = vi.fn();
    render(<DamageScalingRowsEditor value={ROWS} onChange={onChange} />);
    fireEvent.change(screen.getByLabelText("Scaling row 1 level"), { target: { value: "6" } });
    expect(onChange).toHaveBeenCalledWith([
      { classLevel: 6, amount: 3, die: null, flatDamage: null },
      ROWS[1],
    ]);
  });

  it("reports an amount change and clearing it to empty sends null", () => {
    const onChange = vi.fn();
    render(<DamageScalingRowsEditor value={ROWS} onChange={onChange} />);
    fireEvent.change(screen.getByLabelText("Scaling row 1 amount"), { target: { value: "4" } });
    expect(onChange).toHaveBeenCalledWith([
      { classLevel: 5, amount: 4, die: null, flatDamage: null },
      ROWS[1],
    ]);
    onChange.mockClear();
    fireEvent.change(screen.getByLabelText("Scaling row 1 amount"), { target: { value: "" } });
    expect(onChange).toHaveBeenCalledWith([
      { classLevel: 5, amount: null, die: null, flatDamage: null },
      ROWS[1],
    ]);
  });

  it("reports a die change and clearing it to 'unchanged' sends null", () => {
    const onChange = vi.fn();
    render(<DamageScalingRowsEditor value={ROWS} onChange={onChange} />);
    fireEvent.change(screen.getByLabelText("Scaling row 2 die"), { target: { value: "D10" } });
    expect(onChange).toHaveBeenCalledWith([
      ROWS[0],
      { classLevel: 11, amount: null, die: "D10", flatDamage: null },
    ]);
    onChange.mockClear();
    fireEvent.change(screen.getByLabelText("Scaling row 2 die"), { target: { value: "" } });
    expect(onChange).toHaveBeenCalledWith([
      ROWS[0],
      { classLevel: 11, amount: null, die: null, flatDamage: null },
    ]);
  });

  it("reports a flatDamage change", () => {
    const onChange = vi.fn();
    render(<DamageScalingRowsEditor value={ROWS} onChange={onChange} />);
    fireEvent.change(screen.getByLabelText("Scaling row 1 flat damage"), {
      target: { value: "2" },
    });
    expect(onChange).toHaveBeenCalledWith([
      { classLevel: 5, amount: 3, die: null, flatDamage: 2 },
      ROWS[1],
    ]);
  });

  it("removes a row", () => {
    const onChange = vi.fn();
    render(<DamageScalingRowsEditor value={ROWS} onChange={onChange} />);
    fireEvent.click(screen.getAllByRole("button", { name: "Remove row" })[0]);
    expect(onChange).toHaveBeenCalledWith([ROWS[1]]);
  });
});
