import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import GeneralTab from "./GeneralTab";
import { emptyDraft } from "./validateDraft";

const TEXT_FIELDS = [
  ["Name", "name"],
  ["Age", "age"],
  ["Faith", "faith"],
  ["Hair", "hair"],
  ["Skin", "skin"],
  ["Eyes", "eyes"],
  ["Height", "height"],
  ["Weight", "weight"],
  ["Gender", "gender"],
] as const;

describe("GeneralTab", () => {
  it("edits every text field", () => {
    const onChange = vi.fn();
    render(<GeneralTab draft={{ ...emptyDraft(), hair: "red" }} errors={[]} onChange={onChange} />);

    expect(screen.getByLabelText("Hair")).toHaveValue("red");
    for (const [label, field] of TEXT_FIELDS) {
      fireEvent.change(screen.getByLabelText(label), { target: { value: `new ${field}` } });
      expect(onChange).toHaveBeenLastCalledWith({ [field]: `new ${field}` });
    }
  });

  it("offers no alignment plus the nine alignments", () => {
    const onChange = vi.fn();
    render(<GeneralTab draft={{ ...emptyDraft(), alignment: "CHAOTIC_GOOD" }} errors={[]} onChange={onChange} />);

    const select = screen.getByLabelText("Alignment");
    expect(select).toHaveValue("CHAOTIC_GOOD");
    expect(within(select).getAllByRole("option").map((o) => o.textContent)).toEqual([
      "—",
      "Lawful Good", "Neutral Good", "Chaotic Good",
      "Lawful Neutral", "True Neutral", "Chaotic Neutral",
      "Lawful Evil", "Neutral Evil", "Chaotic Evil",
    ]);

    fireEvent.change(select, { target: { value: "LAWFUL_EVIL" } });
    expect(onChange).toHaveBeenLastCalledWith({ alignment: "LAWFUL_EVIL" });
    fireEvent.change(select, { target: { value: "" } });
    expect(onChange).toHaveBeenLastCalledWith({ alignment: null });
  });

  it("marks a failing field and shows its message", () => {
    render(
      <GeneralTab
        draft={emptyDraft()}
        errors={[{ tab: "GENERAL", field: "name", message: "Name is required." }]}
        onChange={vi.fn()}
      />,
    );

    expect(screen.getByLabelText("Name")).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByLabelText("Name")).toHaveClass("border-red-500");
    expect(screen.getByText("Name is required.")).toHaveClass("text-red-500");
    expect(screen.getByLabelText("Age")).not.toHaveAttribute("aria-invalid");
  });
});
