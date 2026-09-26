import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { EMPTY_UPCAST_ROW } from "@/types/SpellsTypes";
import UpcastTableEditor from "./UpcastTableEditor";

// This file exists solely to pin FillDownControl's backstop -- "never call
// onApply with an empty fill-down result" -- on its own, independent of
// isValidFillDownRange. Every other UpcastTableEditor test relies on that
// validation to block bad input before the confirm dialog even opens, so
// none of them can reach the backstop: it is provably unreachable while
// validation holds. Stubbing isValidFillDownRange here to always return
// true simulates it being loosened, buggy, or bypassed -- exactly the
// scenario the backstop's own comment says it exists to survive -- while
// leaving every other export (fillDown included) real, so the actual
// handleApply code path in UpcastTableEditor.tsx runs unmodified.
vi.mock("./upcastUtils", async () => {
  const actual = await vi.importActual<typeof import("./upcastUtils")>("./upcastUtils");
  return { ...actual, isValidFillDownRange: () => true };
});

describe("UpcastTableEditor fill-down backstop", () => {
  it("never applies an empty fill-down result, even when range validation is bypassed", async () => {
    const onChange = vi.fn();
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const rows = [{ ...EMPTY_UPCAST_ROW, level: 4, dieAmount: 9 }];
    render(<UpcastTableEditor spellLevel={3} rows={rows} onChange={onChange} />);

    await userEvent.click(screen.getByRole("button", { name: /fill down/i }));
    // Interval 0 makes the real fillDown return [] regardless of from/to.
    // With isValidFillDownRange stubbed to always pass, nothing upstream
    // stops this input from reaching fillDown -- only the backstop can.
    await userEvent.clear(screen.getByLabelText(/fill interval/i));
    await userEvent.type(screen.getByLabelText(/fill interval/i), "0");
    await userEvent.click(screen.getByRole("button", { name: /apply fill down/i }));

    // The DM did confirm -- proving handleApply got past validation and
    // the confirm dialog, right up to the backstop -- but the table must
    // still be untouched.
    expect(window.confirm).toHaveBeenCalled();
    expect(onChange).not.toHaveBeenCalled();
  });
});
