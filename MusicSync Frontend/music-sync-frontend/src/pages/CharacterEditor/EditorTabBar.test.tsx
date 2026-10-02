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
        { tab: "CLASS", featureId: 101, text: "Fighter: Fighting Style (0/1)" },
        { tab: "SPECIES", featureId: 130, text: "Hill Dwarf: Tool Proficiency (0/1)" },
      ],
    });

    expect(screen.getByText("Unfinished choices")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Hill Dwarf: Tool Proficiency (0/1)" }));
    expect(props.onSelect).toHaveBeenCalledWith("SPECIES");
    expect(screen.getByRole("button", { name: "Finish" })).toBeEnabled();
  });
});
