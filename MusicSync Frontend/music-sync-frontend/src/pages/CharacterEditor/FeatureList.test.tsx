import { describe, it, expect } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import FeatureList from "./FeatureList";
import type { FeatureDTO } from "@/types/ClassesTypes";

function feature(over: Partial<FeatureDTO>): FeatureDTO {
  return {
    id: 1, kind: "GRANTED", name: "Second Wind", level: 1, description: "Heal yourself.",
    maxUses: null, regainAt: null, actions: [], passives: [], options: [], pickCounts: [], ...over,
  };
}

describe("FeatureList", () => {
  it("shows a granted feature collapsed and expands on click", () => {
    render(<FeatureList features={[feature({})]} upToLevel={3} />);
    expect(screen.getByText("Second Wind")).toBeInTheDocument();
    expect(screen.getByText(/Level 1/)).toBeInTheDocument();
    expect(screen.queryByText("Heal yourself.")).not.toBeInTheDocument();
    fireEvent.click(screen.getByText("Second Wind"));
    expect(screen.getByText("Heal yourself.")).toBeInTheDocument();
  });

  it("notes choices as a later update and hides subclass selection", () => {
    render(
      <FeatureList
        features={[
          feature({ id: 2, kind: "CHOICE", name: "Fighting Style" }),
          feature({ id: 3, kind: "SUBCLASS_SELECTION", name: "Martial Archetype", level: 3 }),
        ]}
        upToLevel={3}
      />,
    );
    expect(screen.getByText("Fighting Style")).toBeInTheDocument();
    expect(screen.getByText("choice — available in a later update")).toBeInTheDocument();
    expect(screen.queryByText("Martial Archetype")).not.toBeInTheDocument();
  });

  it("hides features above the level", () => {
    render(<FeatureList features={[feature({ level: 5, name: "Extra Attack" })]} upToLevel={4} />);
    expect(screen.queryByText("Extra Attack")).not.toBeInTheDocument();
  });
});
