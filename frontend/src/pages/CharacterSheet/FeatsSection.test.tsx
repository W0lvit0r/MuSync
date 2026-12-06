import { describe, it, expect } from "vitest";
import { render, screen, within } from "@testing-library/react";
import FeatsSection from "./FeatsSection";

describe("FeatsSection", () => {
  it("shows each feat with its picks, and badges an unlinked feat", () => {
    render(
      <FeatsSection
        feats={[
          {
            id: 1, featName: "Resilient", featId: 10, linkedFeatName: "Resilient (Nox)", linked: true,
            picks: [{ selectionId: 30, selectionName: "Ability", value: "CON", valueType: "ABILITY" }],
          },
          { id: 2, featName: "Halfling Origin", featId: null, linkedFeatName: null, linked: false, picks: [] },
          {
            id: 3, featName: "Magic Initiate", featId: 11, linkedFeatName: "Magic Initiate", linked: true,
            picks: [{ selectionId: 20, selectionName: "Spell List", value: null, valueType: "MISSING" }],
          },
        ]}
      />,
    );

    // Linked: the feat's current name, not the PDF text (D21).
    expect(screen.getByTestId("feat-1")).toHaveTextContent("Resilient (Nox): CON");
    expect(within(screen.getByTestId("feat-2")).getByText("unlinked")).toBeInTheDocument();
    expect(screen.getByTestId("feat-2")).toHaveTextContent("Halfling Origin");
    expect(screen.getByTestId("feat-3")).toHaveTextContent("Magic Initiate: — (pick missing)");
    expect(within(screen.getByTestId("feat-1")).queryByText("unlinked")).toBeNull();
  });

  it("says so when the character has no feats", () => {
    render(<FeatsSection feats={[]} />);
    expect(within(screen.getByTestId("feats-list")).getByText("No feats.")).toBeInTheDocument();
  });
});
