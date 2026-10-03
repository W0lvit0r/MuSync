import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import ClassTab from "./ClassTab";
import { emptyDraft } from "./validateDraft";
import {
  buildCatalog, buildCatalogClass, buildFeatCatalog, buildFeatContext, buildFeatDraft, buildPick, buildPickCatalog,
  buildPickContext, buildValidDraft, FEATS, FEATURES,
} from "@/test/characterEditorFixtures";
import type { CharacterCatalog, CharacterDraft, DraftFieldError } from "@/types/CharacterEditorTypes";
import type { FeatureDTO } from "@/types/ClassesTypes";

function setup(draft: CharacterDraft, errors: DraftFieldError[] = [], catalog: CharacterCatalog = buildCatalog()) {
  const onChange = vi.fn();
  const onPicks = vi.fn();
  const onFeats = vi.fn();
  const pickContext = buildPickContext(draft, catalog, {
    onChange: onPicks,
    errors,
    feats: { draft, catalog, context: buildFeatContext(), onChange: onFeats, onOpenFeatsTab: vi.fn() },
  });
  const view = render(
    <ClassTab draft={draft} catalog={catalog} errors={errors} pickContext={pickContext} onChange={onChange} />,
  );
  return { onChange, onPicks, onFeats, ...view };
}

const levelsOf = (select: HTMLElement) =>
  within(select).getAllByRole("option").map((o) => Number((o as HTMLOptionElement).value));

function feat(id: number, name: string, level: number, kind: FeatureDTO["kind"] = "GRANTED"): FeatureDTO {
  return {
    id, kind, name, level, description: "d", maxUses: null, regainAt: null,
    actions: [], passives: [], options: [], pickCounts: [],
  };
}

describe("ClassTab", () => {
  it("lists every catalogue class when empty and adds the confirmed pick", () => {
    const catalog = buildCatalog();
    catalog.classes[2] = buildCatalogClass({ id: 3, name: "Commoner", homebrew: true, subclassChoiceLevel: null, subclasses: [] });
    const { onChange } = setup(emptyDraft(), [], catalog);
    expect(screen.getByRole("button", { name: /Fighter/ })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Wizard/ })).toBeInTheDocument();
    expect(screen.getByText("Homebrew")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: /Wizard/ }));
    const select = screen.getByLabelText("New class level");
    expect(levelsOf(select)).toHaveLength(20);
    fireEvent.change(select, { target: { value: "4" } });
    fireEvent.click(screen.getByRole("button", { name: "Add class" }));
    expect(onChange).toHaveBeenCalledWith([{ classId: 2, level: 4, subclassId: null }]);
  });

  it("shows only chosen classes with level capped by the 20 total", () => {
    setup(buildValidDraft({
      classes: [{ classId: 1, level: 15, subclassId: null }, { classId: 2, level: 2, subclassId: null }],
    }));
    expect(screen.queryByRole("button", { name: /Commoner/ })).not.toBeInTheDocument();
    expect(levelsOf(screen.getByLabelText("Wizard level"))).toEqual([1, 2, 3, 4, 5]);
    expect(levelsOf(screen.getByLabelText("Fighter level"))).toHaveLength(18);
  });

  it("removes an entry", () => {
    const { onChange } = setup(buildValidDraft({
      classes: [{ classId: 1, level: 3, subclassId: null }, { classId: 2, level: 2, subclassId: null }],
    }));
    fireEvent.click(screen.getByRole("button", { name: "Remove Fighter" }));
    expect(onChange).toHaveBeenCalledWith([{ classId: 2, level: 2, subclassId: null }]);
  });

  it("moves the first class tag to the next entry once the first is gone", () => {
    const catalog = buildCatalog();
    const two = buildValidDraft({
      classes: [{ classId: 1, level: 3, subclassId: null }, { classId: 2, level: 2, subclassId: null }],
    });
    const { rerender } = setup(two, [], catalog);
    expect(screen.getAllByText("first class")).toHaveLength(1);
    expect(screen.getByText("first class").closest("li")).toHaveTextContent("Fighter");
    rerender(
      <ClassTab
        draft={buildValidDraft({ classes: [{ classId: 2, level: 2, subclassId: null }] })}
        catalog={catalog} errors={[]} pickContext={buildPickContext(buildValidDraft(), catalog)} onChange={vi.fn()}
      />,
    );
    expect(screen.getByText("first class").closest("li")).toHaveTextContent("Wizard");
  });

  it("offers only unchosen classes under Add new Class", () => {
    setup(buildValidDraft({ classes: [{ classId: 1, level: 3, subclassId: null }] }));
    fireEvent.click(screen.getByRole("button", { name: "Add new Class" }));
    expect(screen.getByRole("button", { name: /Wizard/ })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /^Fighter$/ })).not.toBeInTheDocument();
  });

  it("hides Add new Class at total level 20", () => {
    setup(buildValidDraft({ classes: [{ classId: 1, level: 20, subclassId: null }] }));
    expect(screen.queryByRole("button", { name: "Add new Class" })).not.toBeInTheDocument();
  });

  it("does not offer a replaced global class but still displays an existing entry of it", () => {
    const catalog = buildCatalog();
    catalog.classes.push(buildCatalogClass({
      id: 4, name: "Old Rogue", replacedById: 5, subclassChoiceLevel: 3,
      subclasses: [{ id: 41, name: "Thief", homebrew: false, features: [], spellcaster: false }],
      features: [feat(9, "Sneak Attack", 1)],
    }));
    catalog.classes.push(buildCatalogClass({ id: 5, name: "New Rogue", homebrew: true, subclasses: [] }));

    const first = setup(emptyDraft(), [], catalog);
    expect(screen.queryByRole("button", { name: /^Old Rogue/ })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: /New Rogue/ })).toBeInTheDocument();
    first.unmount();

    setup(buildValidDraft({ classes: [{ classId: 4, level: 3, subclassId: 41 }] }), [], catalog);
    expect(screen.getByText("Old Rogue")).toBeInTheDocument();
    expect(screen.getByLabelText("Old Rogue level")).toHaveValue("3");
    expect(screen.getByLabelText("Old Rogue subclass")).toHaveValue("41");
    expect(screen.getByText("Sneak Attack")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Add new Class" }));
    expect(screen.queryByRole("button", { name: /^Old Rogue/ })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: /New Rogue/ })).toBeInTheDocument();
  });

  it("shows the subclass select only from the choice level and sets it", () => {
    const low = setup(buildValidDraft({ classes: [{ classId: 1, level: 2, subclassId: null }] }));
    expect(screen.queryByLabelText("Fighter subclass")).not.toBeInTheDocument();
    low.unmount();

    const { onChange } = setup(buildValidDraft({ classes: [{ classId: 1, level: 3, subclassId: null }] }));
    fireEvent.change(screen.getByLabelText("Fighter subclass"), { target: { value: "11" } });
    expect(onChange).toHaveBeenCalledWith([{ classId: 1, level: 3, subclassId: 11 }]);
  });

  it("clears the subclass when the level drops below the choice level and says so", () => {
    const { onChange } = setup(buildValidDraft({ classes: [{ classId: 1, level: 3, subclassId: 11 }] }));
    fireEvent.change(screen.getByLabelText("Fighter level"), { target: { value: "2" } });
    expect(onChange).toHaveBeenCalledWith([{ classId: 1, level: 2, subclassId: null }]);
    expect(screen.getByText("Subclass cleared: chosen at level 3.")).toBeInTheDocument();
  });

  it("shows class and subclass features up to the level, unpickable choices as plain rows", () => {
    const catalog = buildCatalog();
    catalog.classes[0] = buildCatalogClass({
      features: [feat(1, "Second Wind", 1), { ...feat(2, "Fighting Style", 1, "CHOICE"), selectionType: "ABILITY" }, feat(3, "Extra Attack", 5)],
      subclasses: [{
        id: 11, name: "Champion", homebrew: false, features: [feat(4, "Improved Critical", 3)], spellcaster: false,
      }],
    });
    setup(buildValidDraft({ classes: [{ classId: 1, level: 3, subclassId: 11 }] }), [], catalog);
    expect(screen.getByText("Second Wind")).toBeInTheDocument();
    expect(screen.getByText("Improved Critical")).toBeInTheDocument();
    expect(screen.queryByText("Extra Attack")).not.toBeInTheDocument();
    // An ability choice without a purpose has no pick block: a plain row, no note.
    expect(screen.getByText(/Fighting Style/)).toBeInTheDocument();
    expect(screen.queryByRole("group", { name: "Fighting Style" })).not.toBeInTheDocument();
    expect(screen.queryByText("choice — available in a later update")).not.toBeInTheDocument();
  });

  it("shows the entry's level error under it and the classes error at the top", () => {
    setup(
      buildValidDraft({
        classes: [{ classId: 1, level: 3, subclassId: null }, { classId: 2, level: 2, subclassId: null }],
      }),
      [
        { tab: "CLASS", field: "classes", message: "Total level can't exceed 20." },
        { tab: "CLASS", field: "classes[1].level", message: "Level must be between 1 and 20." },
      ],
    );
    expect(screen.getByText("Total level can't exceed 20.")).toBeInTheDocument();
    expect(screen.getByLabelText("Wizard level")).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByText("Level must be between 1 and 20.")).toBeInTheDocument();
    expect(screen.getByLabelText("Fighter level")).not.toHaveAttribute("aria-invalid");
  });

  it("renders the Fighting Style picker and passes a click to the pick context", () => {
    const { onPicks } = setup(buildValidDraft());
    expect(screen.getByRole("group", { name: "Fighting Style" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("radio", { name: "Archery" }));
    expect(onPicks).toHaveBeenCalledWith([buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.archery] })]);
  });

  it("renders the ability picker of an ASI and passes a change to the pick context", () => {
    const catalog = buildPickCatalog();
    const draft = buildValidDraft({
      classes: [{ classId: 1, level: 4, subclassId: null }],
      picks: [buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiScores] })],
    });
    const { onPicks } = setup(draft, [], catalog);
    expect(screen.getByRole("group", { name: "Abilities" })).toBeInTheDocument();
    fireEvent.change(screen.getByRole("combobox", { name: "+1 to (pick 1)" }), { target: { value: "DEX" } });
    expect(onPicks).toHaveBeenCalledWith([
      buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiScores] }),
      buildPick(FEATURES.asiScoresChoice, { abilities: ["DEX"] }),
    ]);
  });

  it("renders the feat picker of an ASI and passes a Take to the feat context", () => {
    const catalog = buildFeatCatalog();
    const draft = buildValidDraft({
      classes: [{ classId: 1, level: 4, subclassId: null }],
      picks: [buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiFeat] })],
    });
    const { onFeats, onPicks } = setup(draft, [], catalog);
    expect(screen.getByRole("group", { name: "Feat" })).toBeInTheDocument();
    fireEvent.click(within(screen.getByText("Alert", { selector: "span" }).closest("li")!).getByRole("button", { name: "Take" }));
    expect(onFeats).toHaveBeenCalledWith([buildFeatDraft(FEATS.alert, FEATURES.asiFeatChoice)]);
    expect(onPicks).not.toHaveBeenCalled();
  });
});
