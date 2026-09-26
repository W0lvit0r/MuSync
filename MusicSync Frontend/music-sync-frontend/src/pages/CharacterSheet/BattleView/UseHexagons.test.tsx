import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import UseHexagons from "./UseHexagons";

describe("UseHexagons", () => {
  it("renders exactly max hexagons", () => {
    render(<UseHexagons max={3} used={0} />);
    const hexagons = screen.getAllByTestId("use-hexagon");
    expect(hexagons).toHaveLength(3);
  });

  // Fix round 2 (requester's call): violet, not the proficiency blue
  // (#3B82F6) a one-use Feature used to share with a FULL-proficiency
  // skill marker, and not the expertise amber (#EAB308) either. The fill
  // sits on the inner <polygon>, not the <svg> root itself.
  it("fills with violet, not the proficiency blue or expertise amber", () => {
    render(<UseHexagons max={1} used={0} />);
    const hexagon = screen.getByTestId("use-hexagon");
    const filled = hexagon.querySelector('polygon[fill]:not([fill="none"])');
    expect(filled).toHaveAttribute("fill", "#8B5CF6");
    expect(filled).not.toHaveAttribute("fill", "#3B82F6");
    expect(filled).not.toHaveAttribute("fill", "#EAB308");
  });

  // Task 8: hexagons are now state-driven. `used` empties hexagons from the
  // right -- max - used stay full, the rest render as an outline only.
  it("fills max - used hexagons and leaves the rest empty", () => {
    render(<UseHexagons max={3} used={1} />);
    const hexagons = screen.getAllByTestId("use-hexagon");
    expect(hexagons).toHaveLength(3);
    const filled = hexagons.filter((hex) => hex.querySelector('polygon[fill]:not([fill="none"])'));
    expect(filled).toHaveLength(2);
  });

  it("renders every hexagon empty once used reaches max", () => {
    render(<UseHexagons max={2} used={2} />);
    const hexagons = screen.getAllByTestId("use-hexagon");
    const filled = hexagons.filter((hex) => hex.querySelector('polygon[fill]:not([fill="none"])'));
    expect(filled).toHaveLength(0);
  });

  it("never renders a negative fill count when used somehow exceeds max", () => {
    render(<UseHexagons max={2} used={5} />);
    const hexagons = screen.getAllByTestId("use-hexagon");
    const filled = hexagons.filter((hex) => hex.querySelector('polygon[fill]:not([fill="none"])'));
    expect(filled).toHaveLength(0);
  });

  it("renders nothing when max is zero", () => {
    render(<UseHexagons max={0} used={0} />);
    expect(screen.queryByTestId("use-hexagon")).not.toBeInTheDocument();
  });

  // null = unlimited uses at this level (a useRow with maxUses: null) --
  // shown as an infinity glyph, never as zero hexagons (that would read as
  // "no uses left", the opposite of what null means).
  it("renders an infinity glyph, not hexagons, when max is null", () => {
    render(<UseHexagons max={null} used={0} />);
    expect(screen.queryByTestId("use-hexagon")).not.toBeInTheDocument();
    expect(screen.getByTestId("use-infinity")).toBeInTheDocument();
  });

  // undefined = no uses concept at all for this Feature -- render nothing,
  // same as the pre-Task-8 "no counter" case.
  it("renders nothing when max is undefined", () => {
    render(<UseHexagons max={undefined} used={0} />);
    expect(screen.queryByTestId("use-hexagons")).not.toBeInTheDocument();
    expect(screen.queryByTestId("use-hexagon")).not.toBeInTheDocument();
    expect(screen.queryByTestId("use-infinity")).not.toBeInTheDocument();
  });
});
