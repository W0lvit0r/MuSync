import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import UpcastTableEditor from "./UpcastTableEditor";

describe("UpcastTableEditor", () => {
  it("renders one editable row per upcast level in ascending order", () => {
    render(
      <UpcastTableEditor
        spellLevel={3}
        rows={[
          { ...emptyRow(), level: 9, dieAmount: 14 },
          { ...emptyRow(), level: 4, dieAmount: 9 },
        ]}
        onChange={vi.fn()}
      />,
    );

    const levels = screen.getAllByTestId("upcast-row-level").map((el) => el.textContent);
    expect(levels).toEqual(["4", "9"]);
  });

  it("adds a row at the next unused level", async () => {
    const onChange = vi.fn();
    render(<UpcastTableEditor spellLevel={3} rows={[{ ...emptyRow(), level: 4 }]} onChange={onChange} />);

    await userEvent.click(screen.getByRole("button", { name: /add level/i }));

    expect(onChange).toHaveBeenCalledWith([
      expect.objectContaining({ level: 4 }),
      expect.objectContaining({ level: 5 }),
    ]);
  });

  it("removes a row", async () => {
    const onChange = vi.fn();
    render(<UpcastTableEditor spellLevel={3} rows={[{ ...emptyRow(), level: 4 }]} onChange={onChange} />);

    await userEvent.click(screen.getByRole("button", { name: /remove level 4/i }));

    expect(onChange).toHaveBeenCalledWith([]);
  });

  // The whole null-means-unchanged contract, enforced at the UI boundary:
  // clearing a field must send null, not 0.
  it("sends null rather than zero when a field is cleared", async () => {
    const onChange = vi.fn();
    render(
      <UpcastTableEditor spellLevel={3} rows={[{ ...emptyRow(), level: 4, dieAmount: 9 }]} onChange={onChange} />,
    );

    await userEvent.clear(screen.getByLabelText(/die amount for level 4/i));

    expect(onChange).toHaveBeenLastCalledWith([expect.objectContaining({ dieAmount: null })]);
  });

  it("a cantrip labels its levels as character levels", () => {
    render(<UpcastTableEditor spellLevel={0} rows={[]} onChange={vi.fn()} />);

    expect(screen.getByText(/character level/i)).toBeInTheDocument();
  });

  it("a levelled spell labels its levels as slot levels", () => {
    render(<UpcastTableEditor spellLevel={3} rows={[]} onChange={vi.fn()} />);

    expect(screen.getByText(/slot level/i)).toBeInTheDocument();
  });
});

function emptyRow() {
  return {
    id: null,
    level: 1,
    dieAmount: null,
    dieType: null,
    flatDamage: null,
    quantityOfCasts: null,
    targetCount: null,
    duration: null,
    durationUnit: null,
    areaSize: null,
    concentration: null,
  };
}
