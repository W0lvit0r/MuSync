import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import ChoicePicker from "./ChoicePicker";
import {
  buildCatalog, buildChoice, buildPick, buildPickCatalog, buildPickContext, buildValidDraft, FEATURES, SKILLS,
} from "@/test/characterEditorFixtures";
import type { CharacterCatalog, CharacterDraft, PickDraft } from "@/types/CharacterEditorTypes";
import type { PickContext } from "./editorFields";

function setup(
  featureId: number,
  picks: PickDraft[] = [],
  options: {
    draft?: Partial<CharacterDraft>;
    catalog?: CharacterCatalog;
    context?: Partial<PickContext>;
    baseline?: number[];
  } = {},
) {
  const catalog = options.catalog ?? buildCatalog();
  const draft = buildValidDraft({ picks, ...options.draft });
  const onChange = vi.fn();
  const context = buildPickContext(draft, catalog, { onChange, ...options.context }, options.baseline);
  const choice = context.open.find((c) => c.feature.id === featureId)!;
  render(<ChoicePicker choice={choice} context={context} />);
  return { onChange, context };
}

describe("ChoicePicker", () => {
  it("rendersRadiosForASinglePick", () => {
    setup(FEATURES.fightingStyle);
    const group = screen.getByRole("group", { name: "Fighting Style" });
    expect(within(group).getAllByRole("radio")).toHaveLength(2);
    expect(screen.getByRole("radio", { name: "Archery" })).toHaveAttribute("name", `pick-${FEATURES.fightingStyle}`);
  });

  it("clickingTheCheckedRadioClearsThePick", () => {
    const { onChange } = setup(FEATURES.fightingStyle, [buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] })]);
    const defense = screen.getByRole("radio", { name: "Defense" });
    expect(defense).toBeChecked();

    fireEvent.click(defense);

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(onChange).toHaveBeenCalledWith([]);
  });

  it("clickingAnUncheckedRadioPicksItOnce", () => {
    const { onChange } = setup(FEATURES.fightingStyle);

    fireEvent.click(screen.getByRole("radio", { name: "Archery" }));

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(onChange).toHaveBeenCalledWith([buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.archery] })]);
  });

  it("clickingTheCheckedValueRadioClearsThePick", () => {
    const { onChange } = setup(FEATURES.toolChoice, [buildPick(FEATURES.toolChoice, { values: ["SMITHS_TOOLS"] })], {
      context: { labels: {
        armorProficiencies: {}, weaponProficiencies: {}, languages: {},
        toolProficiencies: { SMITHS_TOOLS: "Smith's Tools", MASONS_TOOLS: "Mason's Tools" },
      } },
    });

    fireEvent.click(screen.getByRole("radio", { name: "Smith's Tools" }));

    expect(onChange).toHaveBeenCalledWith([]);
  });

  it("rendersCheckboxesForSeveralPicks", () => {
    setup(FEATURES.maneuvers);
    expect(screen.getAllByRole("checkbox")).toHaveLength(2);
    expect(screen.queryByRole("radio")).not.toBeInTheDocument();
  });

  it("showsTheCount", () => {
    setup(FEATURES.maneuvers, [buildPick(FEATURES.maneuvers, { optionIds: [FEATURES.parry] })]);
    expect(screen.getByText("pick 2 (1/2)")).toBeInTheDocument();
  });

  it("disablesUncheckedBoxesWhenFull", () => {
    const catalog = buildCatalog();
    catalog.classes[0].features.push(
      buildChoice(150, "Pair", 1, "PROFICIENCY", { 1: 2 }, { proficiencyCategory: "SKILL" }),
    );
    setup(150, [buildPick(150, { skillIds: [SKILLS.athletics, SKILLS.arcana] })], { catalog });
    expect(screen.getByRole("checkbox", { name: "Athletics" })).toBeEnabled();
    expect(screen.getByRole("checkbox", { name: "History" })).toBeDisabled();
  });

  it("togglingCallsOnChangeWithTheNewPicks", () => {
    const { onChange } = setup(FEATURES.maneuvers, [buildPick(FEATURES.maneuvers, { optionIds: [FEATURES.parry] })]);
    fireEvent.click(screen.getByRole("checkbox", { name: "Riposte" }));
    expect(onChange).toHaveBeenCalledWith([buildPick(FEATURES.maneuvers, { optionIds: [FEATURES.parry, FEATURES.riposte] })]);
    fireEvent.click(screen.getByRole("checkbox", { name: "Parry" }));
    expect(onChange).toHaveBeenLastCalledWith([]);
  });

  it("pickedOptionShowsItsNestedChoice", () => {
    setup(FEATURES.additionalTraining, [buildPick(FEATURES.additionalTraining, { optionIds: [FEATURES.scholar] })]);
    const nested = screen.getByRole("group", { name: "Scholar's Skill" });
    expect(within(nested).getByRole("radio", { name: "Arcana" })).toBeInTheDocument();
  });

  it("nestedLaterChoiceShowsTheNote", () => {
    const catalog = buildCatalog();
    catalog.classes[0].subclasses[0].features = [
      buildChoice(160, "Gift", 3, "OPTIONS", { 3: 1 }, {
        options: [
          { ...buildChoice(161, "Boon", 3, "OPTIONS", {}), kind: "OPTION", options: [buildChoice(162, "Stat", 3, "ABILITY", { 3: 1 })] },
          { ...buildChoice(163, "Plain", 3, "OPTIONS", {}), kind: "OPTION" },
        ],
      }),
    ];
    setup(160, [buildPick(160, { optionIds: [161] })], { catalog });
    expect(screen.getByText("Stat")).toBeInTheDocument();
    expect(screen.getByText("choice — available in a later update")).toBeInTheDocument();
  });

  it("skillChoiceListsTheAllowedSkills", () => {
    setup(FEATURES.fighterSkills);
    expect(screen.getAllByRole("checkbox")).toHaveLength(3);
    for (const name of ["Athletics", "History", "Insight"]) {
      expect(screen.getByRole("checkbox", { name })).toBeInTheDocument();
    }
    expect(screen.queryByRole("checkbox", { name: "Arcana" })).not.toBeInTheDocument();
  });

  it("anySkillChoiceListsEverySkill", () => {
    setup(FEATURES.scholarSkill, [buildPick(FEATURES.additionalTraining, { optionIds: [FEATURES.scholar] })]);
    expect(screen.getAllByRole("radio")).toHaveLength(6);
  });

  it("expertiseListsOnlyProficientSkills", () => {
    setup(FEATURES.expertise, [], {
      catalog: buildPickCatalog(),
      draft: { classes: [{ classId: 5, level: 1, subclassId: null }] },
      baseline: [SKILLS.stealth, SKILLS.perception],
    });
    expect(screen.getAllByRole("checkbox")).toHaveLength(2);
    expect(screen.getByRole("checkbox", { name: "Stealth" })).toBeInTheDocument();
    expect(screen.getByRole("checkbox", { name: "Perception" })).toBeInTheDocument();
    expect(screen.queryByRole("checkbox", { name: "Athletics" })).not.toBeInTheDocument();
  });

  it("expertiseWithoutProficiencyShowsTheNote", () => {
    setup(FEATURES.expertise, [], {
      catalog: buildPickCatalog(),
      draft: { classes: [{ classId: 5, level: 1, subclassId: null }], speciesId: null },
    });
    expect(screen.getByText("No proficient skill to pick yet.")).toBeInTheDocument();
  });

  it("expertiseKeepsAPickedButNoLongerProficientSkillVisible", () => {
    setup(FEATURES.expertise, [buildPick(FEATURES.expertise, { skillIds: [SKILLS.history] })], {
      catalog: buildPickCatalog(),
      draft: { classes: [{ classId: 5, level: 1, subclassId: null }] },
      baseline: [SKILLS.stealth],
    });
    expect(screen.getByRole("checkbox", { name: "History" })).toBeChecked();
    expect(screen.getByRole("checkbox", { name: "Stealth" })).toBeInTheDocument();
  });

  it("toolChoiceUsesTheLabels", () => {
    const labels = {
      armorProficiencies: {}, weaponProficiencies: {}, languages: {},
      toolProficiencies: { SMITHS_TOOLS: "Smith's Tools", MASONS_TOOLS: "Mason's Tools", ALCHEMISTS_SUPPLIES: "Alchemist's Supplies" },
    };
    const { onChange } = setup(FEATURES.toolChoice, [], { context: { labels } });
    const names = screen.getAllByRole("radio").map((r) => r.parentElement!.textContent);
    expect(names).toEqual(["Mason's Tools", "Smith's Tools"]);
    fireEvent.click(screen.getByRole("radio", { name: "Smith's Tools" }));
    expect(onChange).toHaveBeenCalledWith([buildPick(FEATURES.toolChoice, { values: ["SMITHS_TOOLS"] })]);
  });

  it("emptyAllowedValuesListEveryKeyOfTheCategory", () => {
    const catalog = buildCatalog();
    catalog.species[1].features = [
      buildChoice(170, "Language", 1, "PROFICIENCY", { 1: 1 }, { proficiencyCategory: "LANGUAGE" }),
    ];
    const labels = {
      armorProficiencies: {}, weaponProficiencies: {}, toolProficiencies: {},
      languages: { ELVISH: "Elvish", COMMON: "Common" },
    };
    setup(170, [], { catalog, context: { labels } });
    expect(screen.getByRole("radio", { name: "Common" })).toBeInTheDocument();
    expect(screen.getByRole("radio", { name: "Elvish" })).toBeInTheDocument();
  });

  it("waitsForTheLabelsWhenTheListIsOpenEnded", () => {
    const catalog = buildCatalog();
    catalog.species[1].features = [
      buildChoice(170, "Language", 1, "PROFICIENCY", { 1: 1 }, { proficiencyCategory: "LANGUAGE" }),
    ];
    setup(170, [], { catalog });
    expect(screen.getByText("Loading…")).toBeInTheDocument();
  });

  it("showsTheFieldError", () => {
    setup(FEATURES.fightingStyle, [], {
      context: { errors: [{ tab: "CLASS", field: `picks[${FEATURES.fightingStyle}]`, message: "Pick at most 0." }] },
    });
    expect(screen.getByText("Pick at most 0.")).toBeInTheDocument();
  });

  it("expandsTheDescription", () => {
    const catalog = buildCatalog();
    catalog.classes[0].features[0].description = "Adopt a style.";
    setup(FEATURES.fightingStyle, [], { catalog });
    expect(screen.queryByText("Adopt a style.")).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Description" }));
    expect(screen.getByText("Adopt a style.")).toBeInTheDocument();
  });
});
