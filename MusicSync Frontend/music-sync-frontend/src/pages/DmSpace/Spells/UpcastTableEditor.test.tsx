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

  // F1: a cantrip's rows are character levels (1-20), not slot levels
  // (1-9). Filling rows up to level 9 must not disable "Add level" -- the
  // damage steps nearly every cantrip cares about (11, 17) are above it.
  it("lets a cantrip add a row above level 9", async () => {
    const onChange = vi.fn();
    const rows = [2, 3, 4, 5, 6, 7, 8, 9].map((level) => ({ ...emptyRow(), level }));
    render(<UpcastTableEditor spellLevel={0} rows={rows} onChange={onChange} />);

    const addButton = screen.getByRole("button", { name: /add level/i });
    expect(addButton).toBeEnabled();
    await userEvent.click(addButton);

    expect(onChange).toHaveBeenCalledWith(
      expect.arrayContaining([expect.objectContaining({ level: 10 })]),
    );
  });

  it("keeps adding enabled through level 19 and disables once a cantrip reaches level 20", () => {
    const { rerender } = render(
      <UpcastTableEditor spellLevel={0} rows={[{ ...emptyRow(), level: 19 }]} onChange={vi.fn()} />,
    );
    expect(screen.getByRole("button", { name: /add level/i })).toBeEnabled();

    rerender(<UpcastTableEditor spellLevel={0} rows={[{ ...emptyRow(), level: 20 }]} onChange={vi.fn()} />);
    expect(screen.getByRole("button", { name: /add level/i })).toBeDisabled();
  });

  it("disables adding once a levelled spell reaches level 9", () => {
    render(<UpcastTableEditor spellLevel={3} rows={[{ ...emptyRow(), level: 9 }]} onChange={vi.fn()} />);

    expect(screen.getByRole("button", { name: /add level/i })).toBeDisabled();
  });

  // F3: a 9th-level spell has no higher slot to cast from -- min (10)
  // exceeds max (9), so nothing is addable. That must read as "can't be
  // upcast", not as a permanently disabled button with no explanation.
  it("makes adding and filling unavailable for a 9th-level spell, with an explanation", () => {
    render(<UpcastTableEditor spellLevel={9} rows={[]} onChange={vi.fn()} />);

    expect(screen.queryByRole("button", { name: /add level/i })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /fill down/i })).not.toBeInTheDocument();
    expect(screen.getByText(/can't be upcast/i)).toBeInTheDocument();
  });

  // F2 (Critical): interval 0 makes fillDown return [] -- fill-down must
  // refuse before it ever asks the DM to confirm discarding their rows,
  // or a bad interval silently wipes the upcast table on the next save.
  it("rejects a zero interval before asking to confirm", async () => {
    const onChange = vi.fn();
    const confirm = vi.spyOn(window, "confirm");
    render(<UpcastTableEditor spellLevel={3} rows={[]} onChange={onChange} />);

    await userEvent.click(screen.getByRole("button", { name: /fill down/i }));
    await userEvent.clear(screen.getByLabelText(/fill interval/i));
    await userEvent.type(screen.getByLabelText(/fill interval/i), "0");
    await userEvent.click(screen.getByRole("button", { name: /apply fill down/i }));

    expect(confirm).not.toHaveBeenCalled();
    expect(onChange).not.toHaveBeenCalled();
  });

  // F2 (Critical): the same data-loss door, opened by from > to.
  it("rejects an inverted range before asking to confirm", async () => {
    const onChange = vi.fn();
    const confirm = vi.spyOn(window, "confirm");
    render(<UpcastTableEditor spellLevel={3} rows={[]} onChange={onChange} />);

    await userEvent.click(screen.getByRole("button", { name: /fill down/i }));
    await userEvent.clear(screen.getByLabelText(/fill from level/i));
    await userEvent.type(screen.getByLabelText(/fill from level/i), "9");
    await userEvent.clear(screen.getByLabelText(/fill to level/i));
    await userEvent.type(screen.getByLabelText(/fill to level/i), "4");
    await userEvent.click(screen.getByRole("button", { name: /apply fill down/i }));

    expect(confirm).not.toHaveBeenCalled();
    expect(onChange).not.toHaveBeenCalled();
  });

  // F3: a range reaching above the spell's maximum legal level (9 for a
  // levelled spell) must not generate or apply stray high-level rows.
  it("rejects a range reaching above the spell's maximum level", async () => {
    const onChange = vi.fn();
    const confirm = vi.spyOn(window, "confirm");
    render(<UpcastTableEditor spellLevel={3} rows={[]} onChange={onChange} />);

    await userEvent.click(screen.getByRole("button", { name: /fill down/i }));
    await userEvent.clear(screen.getByLabelText(/fill to level/i));
    await userEvent.type(screen.getByLabelText(/fill to level/i), "12");
    await userEvent.click(screen.getByRole("button", { name: /apply fill down/i }));

    expect(confirm).not.toHaveBeenCalled();
    expect(onChange).not.toHaveBeenCalled();
  });

  it("does not apply the fill-down when the confirmation is cancelled", async () => {
    const onChange = vi.fn();
    vi.spyOn(window, "confirm").mockReturnValue(false);
    render(<UpcastTableEditor spellLevel={3} rows={[]} onChange={onChange} />);

    await userEvent.click(screen.getByRole("button", { name: /fill down/i }));
    await userEvent.click(screen.getByRole("button", { name: /apply fill down/i }));

    expect(onChange).not.toHaveBeenCalled();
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
