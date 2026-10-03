import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import ChoicePicker from "./ChoicePicker";
import {
  buildCatalog, buildChoice, buildFeatCatalog, buildFeatDraft, buildPick, buildPickCatalog, buildPickContext, buildValidDraft,
  buildSpellCatalog, FEATS, FEATURES, HALF_ELF, SKILLS, SPELL_CHOICES, SPELL_CLASSES, VARIANT_HUMAN,
} from "@/test/characterEditorFixtures";
import type { CharacterCatalog, CharacterDraft, PickDraft } from "@/types/CharacterEditorTypes";
import type { PickContext } from "./editorFields";
import type { Ability } from "@/types/CharacterSheetTypes";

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

  it("nestedUnpickableChoiceShowsNothing", () => {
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
    expect(screen.queryByText("Stat")).not.toBeInTheDocument();
    expect(screen.queryByText("choice — available in a later update")).not.toBeInTheDocument();
    expect(screen.queryByText(/Spellcasting ability/)).not.toBeInTheDocument();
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

  describe("ability picks", () => {
    const asiDraft = { classes: [{ classId: 1, level: 4, subclassId: null }] };
    // The nested choice is open once its option is picked.
    const asiPicks = (...abilities: Ability[]) => [
      buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiScores] }),
      buildPick(FEATURES.asiScoresChoice, { abilities }),
    ];
    const dropdown = (n: number) => screen.getByRole("combobox", { name: `+1 to (pick ${n})` });

    it("repeatChoiceRendersOneDropdownPerPick", () => {
      setup(FEATURES.asiScoresChoice, asiPicks(), { catalog: buildPickCatalog(), draft: asiDraft });
      expect(screen.getAllByRole("combobox")).toHaveLength(2);
      const options = within(dropdown(1)).getAllByRole("option").map((o) => o.textContent);
      expect(options).toEqual(["—", "Strength", "Dexterity", "Constitution", "Intelligence", "Wisdom", "Charisma"]);
    });

    it("dropdownsShowTheStoredPicksInOrder", () => {
      setup(FEATURES.asiScoresChoice, asiPicks("STR", "STR"), {
        catalog: buildPickCatalog(), draft: asiDraft,
      });
      expect(dropdown(1)).toHaveValue("STR");
      expect(dropdown(2)).toHaveValue("STR");
    });

    it("choosingAnAbilityCallsOnChange", () => {
      const { onChange } = setup(FEATURES.asiScoresChoice, asiPicks(), { catalog: buildPickCatalog(), draft: asiDraft });
      fireEvent.change(dropdown(1), { target: { value: "CON" } });
      expect(onChange).toHaveBeenCalledWith(asiPicks("CON"));
    });

    it("sameAbilityTwiceIsPossible", () => {
      const { onChange } = setup(
        FEATURES.asiScoresChoice, asiPicks("STR"),
        { catalog: buildPickCatalog(), draft: asiDraft },
      );
      fireEvent.change(dropdown(2), { target: { value: "STR" } });
      expect(onChange).toHaveBeenCalledWith(asiPicks("STR", "STR"));
    });

    it("clearingADropdownRemovesThatPick", () => {
      const { onChange } = setup(
        FEATURES.asiScoresChoice, asiPicks("STR", "DEX"),
        { catalog: buildPickCatalog(), draft: asiDraft },
      );
      fireEvent.change(dropdown(1), { target: { value: "" } });
      expect(onChange).toHaveBeenCalledWith(asiPicks("DEX"));
    });

    const variant = { catalog: buildPickCatalog(), draft: { speciesId: VARIANT_HUMAN, size: "MEDIUM" as const } };

    it("noRepeatChoiceRendersCheckboxes", () => {
      const { onChange } = setup(FEATURES.variantScores, [], variant);
      expect(screen.getAllByRole("checkbox")).toHaveLength(6);
      expect(screen.queryByRole("combobox")).not.toBeInTheDocument();
      fireEvent.click(screen.getByRole("checkbox", { name: "Wisdom" }));
      expect(onChange).toHaveBeenCalledWith([buildPick(FEATURES.variantScores, { abilities: ["WIS"] })]);
    });

    it("noRepeatChoiceDisablesWhenFull", () => {
      setup(FEATURES.variantScores, [buildPick(FEATURES.variantScores, { abilities: ["STR", "DEX"] })], variant);
      expect(screen.getByRole("checkbox", { name: "Strength" })).toBeEnabled();
      expect(screen.getByRole("checkbox", { name: "Charisma" })).toBeDisabled();
    });

    it("listsOnlyTheAbilitiesOfTheChoice", () => {
      setup(FEATURES.halfElfScores, [], { catalog: buildPickCatalog(), draft: { speciesId: HALF_ELF, size: "MEDIUM" } });
      expect(screen.getAllByRole("checkbox")).toHaveLength(5);
      expect(screen.queryByRole("checkbox", { name: "Charisma" })).not.toBeInTheDocument();
    });

    it("asiShowsTheAbilityPickerUnderItsOption", () => {
      setup(FEATURES.abilityScoreImprovement, [buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiScores] })], {
        catalog: buildPickCatalog(), draft: asiDraft,
      });
      expect(screen.getByRole("radio", { name: "Ability Score Increase" })).toBeChecked();
      const nested = screen.getByRole("group", { name: "Abilities" });
      expect(within(nested).getAllByRole("combobox")).toHaveLength(2);
    });

    it("asiFeatOptionShowsTheFeatPicker", () => {
      setup(FEATURES.abilityScoreImprovement, [buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiFeat] })], {
        catalog: buildFeatCatalog(), draft: asiDraft,
      });
      const nested = screen.getByRole("group", { name: "Feat" });
      expect(within(nested).getByLabelText("Search feats")).toBeInTheDocument();
      expect(within(nested).getByText("(0/1)")).toBeInTheDocument();
      expect(screen.queryByText("choice — available in a later update")).not.toBeInTheDocument();
      expect(screen.queryByRole("combobox")).not.toBeInTheDocument();
    });

    it("featChoiceCountReadsOneOfOneOnceAFeatIsTaken", () => {
      setup(FEATURES.abilityScoreImprovement, [buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiFeat] })], {
        catalog: buildFeatCatalog(), draft: { ...asiDraft, feats: [buildFeatDraft(FEATS.alert, FEATURES.asiFeatChoice)] },
      });
      expect(screen.getByText("(1/1)")).toBeInTheDocument();
      expect(screen.getByText("Its choices are in the Feats tab.")).toBeInTheDocument();
    });

    // B3a: a spell choice under a picked option is a pick block with the
    // spell picker.
    it("tomeOptionShowsItsSpellPicker", () => {
      setup(SPELL_CHOICES.pactBoon, [buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.tome] })], {
        catalog: buildSpellCatalog(),
        draft: { classes: [{ classId: SPELL_CLASSES.warlock, level: 3, subclassId: null }] },
      });
      const nested = screen.getByRole("group", { name: "Cantrips" });
      expect(within(nested).getByLabelText("Search spells")).toBeInTheDocument();
      expect(within(nested).getByRole("checkbox", { name: "Guidance" })).toBeInTheDocument();
      expect(within(nested).getByText("pick 3 (0/3)")).toBeInTheDocument();
      expect(screen.queryByText("choice — available in a later update")).not.toBeInTheDocument();
      expect(screen.queryByLabelText("Search feats")).not.toBeInTheDocument();
    });

    it("multiAbilitySpellcastingChoiceRendersAbilityRows", () => {
      const catalog = buildFeatCatalog();
      const fey = catalog.feats!.find((f) => f.id === FEATS.feyTouched)!;
      const context = buildPickContext(buildValidDraft(), catalog);
      const choice = {
        feature: fey.features![0],
        source: { tab: "FEATS" as const, label: fey.name, features: fey.features!, levelBasis: 1, firstClass: false },
        allowed: 1,
      };
      render(<ChoicePicker choice={choice} context={context} />);
      const group = screen.getByRole("group", { name: "Spellcasting Ability" });
      expect(within(group).getAllByRole("radio").map((r) => (r as HTMLInputElement).labels?.[0].textContent)).toEqual([
        "Intelligence", "Wisdom", "Charisma",
      ]);
      expect(within(group).queryByLabelText("Search spells")).not.toBeInTheDocument();
    });

    it("showsTheCountForAbilityPicks", () => {
      setup(FEATURES.asiScoresChoice, asiPicks("STR"), {
        catalog: buildPickCatalog(), draft: asiDraft,
      });
      expect(screen.getByText("pick 2 (1/2)")).toBeInTheDocument();
    });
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
