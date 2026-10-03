import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import EditorTabBar, { EditorTabBarProps } from "./EditorTabBar";

function setup(overrides: Partial<EditorTabBarProps> = {}) {
  const props: EditorTabBarProps = {
    activeTab: "GENERAL",
    errors: [],
    saving: false,
    unfinished: [],
    onSelect: vi.fn(),
    onFinish: vi.fn(),
    ...overrides,
  };
  render(<EditorTabBar {...props} />);
  return props;
}

describe("EditorTabBar", () => {
  it("shows nothing about unfinished choices for an empty list", () => {
    setup();

    expect(screen.queryByText("Unfinished choices")).not.toBeInTheDocument();
  });

  it("lists the unfinished choices beside Finish and selects their tab on a click", () => {
    const props = setup({
      unfinished: [
        { tab: "CLASS", text: "Fighter: Fighting Style (0/1)" },
        { tab: "SPECIES", text: "Hill Dwarf: Tool Proficiency (0/1)" },
        { tab: "FEATS", text: "Resilient: Ability Score Increase (0/1)" },
      ],
    });

    expect(screen.getByText("Unfinished choices")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Hill Dwarf: Tool Proficiency (0/1)" }));
    expect(props.onSelect).toHaveBeenCalledWith("SPECIES");
    fireEvent.click(screen.getByRole("button", { name: "Resilient: Ability Score Increase (0/1)" }));
    expect(props.onSelect).toHaveBeenCalledWith("FEATS");
    expect(screen.getByRole("button", { name: "Finish" })).toBeEnabled();
  });

  it("feats tab sits between abilities and background", () => {
    const props = setup({ errors: [{ tab: "FEATS", field: "feats[0]", message: "Unknown feat." }] });

    expect(screen.getAllByRole("tab").map((t) => t.textContent)).toEqual([
      "General", "Class", "Species", "Abilities", "Feats (has errors)", "Background",
    ]);
    expect(screen.getByTestId("tab-error-FEATS")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("tab", { name: /^Feats/ }));
    expect(props.onSelect).toHaveBeenCalledWith("FEATS");
  });
});
