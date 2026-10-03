import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import FeatureList from "./FeatureList";
import type { FeatureDTO } from "@/types/ClassesTypes";
import {
  buildCatalog, buildChoice, buildPick, buildPickContext, buildSpellCatalog, buildValidDraft, FEATURES, HIGH_ELF,
} from "@/test/characterEditorFixtures";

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

  it("hides choices without a picker and subclass selection", () => {
    render(
      <FeatureList
        features={[
          feature({ id: 2, kind: "CHOICE", name: "Fighting Style" }),
          feature({ id: 3, kind: "SUBCLASS_SELECTION", name: "Martial Archetype", level: 3 }),
        ]}
        upToLevel={3}
      />,
    );
    expect(screen.queryByText("Fighting Style")).not.toBeInTheDocument();
    expect(screen.queryByText("choice — available in a later update")).not.toBeInTheDocument();
    expect(screen.queryByText("Martial Archetype")).not.toBeInTheDocument();
  });

  it("hides features above the level", () => {
    render(<FeatureList features={[feature({ level: 5, name: "Extra Attack" })]} upToLevel={4} />);
    expect(screen.queryByText("Extra Attack")).not.toBeInTheDocument();
  });

  describe("with a pick context", () => {
    const catalog = buildCatalog();
    const fighter = catalog.classes[0].features;
    const draft = buildValidDraft();

    it("openChoiceRendersAPicker", () => {
      const context = buildPickContext(draft, catalog);
      render(<FeatureList features={fighter} upToLevel={3} pickContext={context} />);
      expect(screen.getByRole("group", { name: "Fighting Style" })).toBeInTheDocument();
      expect(screen.queryByText("choice — available in a later update")).not.toBeInTheDocument();
    });

    it("outOfScopeChoiceIsHidden", () => {
      const second = buildValidDraft({
        classes: [{ classId: 2, level: 1, subclassId: null }, { classId: 1, level: 3, subclassId: 11 }],
      });
      const context = buildPickContext(second, catalog);
      render(<FeatureList features={fighter} upToLevel={3} pickContext={context} />);
      expect(screen.getByRole("group", { name: "Fighting Style" })).toBeInTheDocument();
      // Skills is first-class only: not a picker, and no later-update line either.
      expect(screen.queryByText("Skills")).not.toBeInTheDocument();
    });

    it("unpickableChoiceShowsNothing", () => {
      const features = [buildChoice(FEATURES.asiScoresChoice, "Scores", 1, "ABILITY", { 1: 2 })];
      render(<FeatureList features={features} upToLevel={3} pickContext={buildPickContext(draft, catalog)} />);
      expect(screen.queryByText("Scores")).not.toBeInTheDocument();
      expect(screen.queryByRole("group")).not.toBeInTheDocument();
    });

    it("spellChoiceRendersAPicker", () => {
      const spellCatalog = buildSpellCatalog();
      const high = buildValidDraft({ speciesId: HIGH_ELF, size: "MEDIUM" });
      const features = spellCatalog.species.find((s) => s.id === HIGH_ELF)!.features;
      render(<FeatureList features={features} upToLevel={3} pickContext={buildPickContext(high, spellCatalog)} />);
      const group = screen.getByRole("group", { name: "Cantrip" });
      expect(within(group).getByLabelText("Search spells")).toBeInTheDocument();
      expect(within(group).getByRole("radio", { name: "Fire Bolt" })).toBeInTheDocument();
      expect(screen.queryByText("choice — available in a later update")).not.toBeInTheDocument();
    });

    it("withoutContextChoicesAreNotShown", () => {
      render(<FeatureList features={fighter} upToLevel={3} />);
      expect(screen.queryByRole("group")).not.toBeInTheDocument();
      expect(screen.queryByText("Fighting Style")).not.toBeInTheDocument();
    });

    it("pickerClicksReachOnChange", () => {
      const onChange = vi.fn();
      const context = buildPickContext(draft, catalog, { onChange });
      render(<FeatureList features={fighter} upToLevel={3} pickContext={context} />);
      fireEvent.click(screen.getByRole("radio", { name: "Defense" }));
      expect(onChange).toHaveBeenCalledWith([buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] })]);
    });
  });
});
