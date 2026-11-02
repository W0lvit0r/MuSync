import { describe, it, expect } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import BackgroundFeaturesSection from "./BackgroundFeaturesSection";

describe("BackgroundFeaturesSection", () => {
  it("backgroundFeatureTextIsShown", () => {
    render(
      <BackgroundFeaturesSection
        features={[
          { name: "Shelter of the Faithful", description: "You can find help at a temple." },
          { name: "Keen Eye", description: "You notice what others miss." },
        ]}
      />,
    );

    expect(screen.getByText("Background features")).toBeInTheDocument();
    const feature = screen.getByRole("button", { name: /Shelter of the Faithful/ });
    expect(feature).toHaveAttribute("aria-expanded", "false");
    expect(screen.queryByText("You can find help at a temple.")).not.toBeInTheDocument();

    fireEvent.click(feature);
    expect(feature).toHaveAttribute("aria-expanded", "true");
    expect(screen.getByText("You can find help at a temple.")).toBeInTheDocument();
    expect(screen.queryByText("You notice what others miss.")).not.toBeInTheDocument();

    fireEvent.click(feature);
    expect(screen.queryByText("You can find help at a temple.")).not.toBeInTheDocument();
  });

  it("noBlockWithoutFeatures", () => {
    const { container } = render(<BackgroundFeaturesSection features={[]} />);

    expect(container).toBeEmptyDOMElement();
  });
});
