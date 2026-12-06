import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import ModalShell from "@/pages/PotionCraft/ModalShell";

function panel(): HTMLElement {
  // The text is a direct child of the panel, so getByText returns the panel.
  return screen.getByText("content");
}

describe("ModalShell", () => {
  it("is 420px by default", () => {
    render(<ModalShell>content</ModalShell>);
    expect(panel()).toHaveClass("w-[420px]");
  });

  it("keeps wide at 640px", () => {
    render(<ModalShell wide>content</ModalShell>);
    expect(panel()).toHaveClass("w-[640px]", "max-h-[90vh]", "overflow-y-auto");
  });

  // Wide enough for a side-by-side two-pane layout -- 640px is below the md
  // breakpoint, so a md:grid-cols-2 layout inside `wide` would always stack.
  it("is 1100px, capped and scrollable, when xl", () => {
    render(<ModalShell xl>content</ModalShell>);
    expect(panel()).toHaveClass("w-[1100px]", "max-w-[95vw]", "max-h-[90vh]", "overflow-y-auto");
  });

  it("lets xl win when both are set", () => {
    render(
      <ModalShell wide xl>
        content
      </ModalShell>,
    );
    expect(panel()).toHaveClass("w-[1100px]");
    expect(panel()).not.toHaveClass("w-[640px]");
  });
});
