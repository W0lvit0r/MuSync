import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import UseHexagons from "./UseHexagons";

describe("UseHexagons", () => {
  it("renders exactly featureMaxUses hexagons, all full", () => {
    render(<UseHexagons featureMaxUses={3} />);
    const hexagons = screen.getAllByTestId("use-hexagon");
    expect(hexagons).toHaveLength(3);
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
