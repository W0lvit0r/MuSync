import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { Bold } from "lucide-react";
import ToolbarButton from "./ToolbarButton";

describe("ToolbarButton", () => {
  it("renders with the given aria-label", () => {
    render(<ToolbarButton ariaLabel="Bold" icon={Bold} onClick={vi.fn()} />);
    expect(screen.getByRole("button", { name: "Bold" })).toBeInTheDocument();
  });

  it("applies active styling and aria-pressed when isActive is true", () => {
    render(
      <ToolbarButton ariaLabel="Bold" icon={Bold} isActive onClick={vi.fn()} />,
    );
    const button = screen.getByRole("button", { name: "Bold" });
    expect(button).toHaveAttribute("aria-pressed", "true");
    expect(button).toHaveClass("bg-[#333333]");
  });

  it("does not set aria-pressed when isActive is omitted", () => {
    render(<ToolbarButton ariaLabel="Undo" icon={Bold} onClick={vi.fn()} />);
    expect(screen.getByRole("button", { name: "Undo" })).not.toHaveAttribute(
      "aria-pressed",
    );
  });

  it("respects disabled", () => {
    render(
      <ToolbarButton ariaLabel="Undo" icon={Bold} disabled onClick={vi.fn()} />,
    );
    expect(screen.getByRole("button", { name: "Undo" })).toBeDisabled();
  });

  it("calls onClick when clicked", () => {
    const onClick = vi.fn();
    render(<ToolbarButton ariaLabel="Bold" icon={Bold} onClick={onClick} />);
    fireEvent.click(screen.getByRole("button", { name: "Bold" }));
    expect(onClick).toHaveBeenCalled();
  });
});
