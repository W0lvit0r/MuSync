import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import UseHexagons from "./UseHexagons";

describe("UseHexagons", () => {
  it("renders exactly featureMaxUses hexagons, all full", () => {
    render(<UseHexagons featureMaxUses={3} />);
    const hexagons = screen.getAllByTestId("use-hexagon");
    expect(hexagons).toHaveLength(3);
  });

  // Fix round 2 (requester's call): violet, not the proficiency blue
  // (#3B82F6) a one-use Feature used to share with a FULL-proficiency
  // skill marker, and not the expertise amber (#EAB308) either. The fill
  // sits on the inner <polygon>, not the <svg> root itself.
  it("fills with violet, not the proficiency blue or expertise amber", () => {
    render(<UseHexagons featureMaxUses={1} />);
    const hexagon = screen.getByTestId("use-hexagon");
    const filled = hexagon.querySelector('polygon[fill]:not([fill="none"])');
    expect(filled).toHaveAttribute("fill", "#8B5CF6");
    expect(filled).not.toHaveAttribute("fill", "#3B82F6");
    expect(filled).not.toHaveAttribute("fill", "#EAB308");
  });

  it("renders nothing when featureMaxUses is null", () => {
    render(<UseHexagons featureMaxUses={null} />);
    expect(screen.queryByTestId("use-hexagons")).not.toBeInTheDocument();
    expect(screen.queryByTestId("use-hexagon")).not.toBeInTheDocument();
  });

  it("renders nothing when featureMaxUses is zero", () => {
    render(<UseHexagons featureMaxUses={0} />);
    expect(screen.queryByTestId("use-hexagon")).not.toBeInTheDocument();
  });
});
