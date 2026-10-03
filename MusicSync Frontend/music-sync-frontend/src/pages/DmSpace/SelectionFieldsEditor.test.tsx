import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import SelectionFieldsEditor from "./SelectionFieldsEditor";
import { SelectionFieldsValue, defaultSelectionFields } from "./selectionFields";

const CLASSES = [{ id: 4, name: "Wizard" }];

const SKILLS = [
  { id: 2, name: "Stealth", mainAbility: "DEX" as const },
  { id: 1, name: "Arcana", mainAbility: "INT" as const },
];
const LABELS = {
  armorProficiencies: {},
  weaponProficiencies: {},
  toolProficiencies: { THIEVES_TOOLS: "Thieves' Tools", ALCHEMISTS_SUPPLIES: "Alchemist's Supplies" },
  languages: {},
};

function renderEditor(value: SelectionFieldsValue, typeLocked = false, featMode = true, classFeature = false) {
  const onChange = vi.fn();
  render(
    <SelectionFieldsEditor
      value={value}
      onChange={onChange}
      typeLocked={typeLocked}
      classes={CLASSES}
      featMode={featMode}
      skills={SKILLS}
      proficiencyLabels={LABELS}
      classFeature={classFeature}
    />,
  );
  return onChange;
}

describe("SelectionFieldsEditor", () => {
  it("switches the type", () => {
    const v = defaultSelectionFields();
    const onChange = renderEditor(v);
    fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "ABILITY" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, selectionType: "ABILITY" });
  });

  it("edits the ability chips, purpose and repeat flag", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "ABILITY" };
    const onChange = renderEditor(v);

    fireEvent.click(screen.getByRole("button", { name: "CON" }));
    expect(onChange).toHaveBeenLastCalledWith({ ...v, abilities: ["CON"] });
    fireEvent.change(screen.getByLabelText("Purpose"), { target: { value: "SPELLCASTING" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, abilityPurpose: "SPELLCASTING" });
    fireEvent.click(screen.getByLabelText("Allow the same ability twice"));
    expect(onChange).toHaveBeenLastCalledWith({ ...v, allowRepeat: true });
  });

  it("edits the spell filter in feat mode", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "SPELLS" };
    const onChange = renderEditor(v, false, true);

    fireEvent.change(screen.getByLabelText("Spell level"), { target: { value: "1" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, spellLevel: 1 });
    fireEvent.change(screen.getByLabelText("Spell class"), { target: { value: "4" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, spellClassId: 4 });
  });

  it("classSelectOnAClassFeature", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "SPELLS" };
    const onChange = renderEditor(v, false, false, true);

    expect(screen.getByRole("option", { name: "Any class" })).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Spell class"), { target: { value: "4" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, spellClassId: 4 });
    fireEvent.change(screen.getByLabelText("Spell level"), { target: { value: "1" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, spellLevel: 1 });
  });

  // B3a: a class's list is the standard list plus the campaign's lists.
  it("classHelpTextNamesTheStandardListAndTheCampaignLists", () => {
    renderEditor({ ...defaultSelectionFields(), selectionType: "SPELLS" }, false, false, true);

    expect(screen.getByText(/on that class's spell list: the standard list plus the campaign's spell lists/))
      .toBeInTheDocument();
  });

  it("edits the ritual filter and the availability", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "SPELLS", spellLevel: 1 };
    const onChange = renderEditor(v, false, false);

    fireEvent.click(screen.getByLabelText("Ritual spells only"));
    expect(onChange).toHaveBeenLastCalledWith({ ...v, ritualOnly: true });
    fireEvent.change(screen.getByLabelText("Availability"), { target: { value: "AT_WILL" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, spellAccess: "AT_WILL" });
    expect(screen.queryByLabelText("Uses")).toBeNull();
  });

  it("attackRollCheckboxOnlyForCantrips", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "SPELLS", spellLevel: 0 };
    const onChange = renderEditor(v, false, false);

    fireEvent.click(screen.getByLabelText("Attack-roll cantrips only"));
    expect(onChange).toHaveBeenLastCalledWith({ ...v, attackRollOnly: true });
  });

  it("clearsTheAttackRollFilterWhenTheLevelRises", () => {
    const v: SelectionFieldsValue = {
      ...defaultSelectionFields(), selectionType: "SPELLS", spellLevel: 0, attackRollOnly: true,
    };
    const onChange = renderEditor(v, false, false);

    fireEvent.change(screen.getByLabelText("Spell level"), { target: { value: "2" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, spellLevel: 2, attackRollOnly: false });
  });

  it("hidesTheAttackRollCheckboxAboveCantrips", () => {
    renderEditor({ ...defaultSelectionFields(), selectionType: "SPELLS", spellLevel: 1 }, false, false);
    expect(screen.queryByLabelText("Attack-roll cantrips only")).toBeNull();
  });

  it("limitedShowsUsesAndRest", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "SPELLS", spellAccess: "LIMITED" };
    const onChange = renderEditor(v, false, false);

    fireEvent.change(screen.getByLabelText("Uses"), { target: { value: "3" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, spellUses: 3 });
    fireEvent.change(screen.getByLabelText("Regains on"), { target: { value: "SHORT_REST" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, spellRegainAt: "SHORT_REST" });
    expect(screen.getByRole("option", { name: "Long rest" })).toBeInTheDocument();
  });

  it("leavingLimitedResetsUsesAndRest", () => {
    const v: SelectionFieldsValue = {
      ...defaultSelectionFields(), selectionType: "SPELLS", spellAccess: "LIMITED", spellUses: 4, spellRegainAt: "SHORT_REST",
    };
    const onChange = renderEditor(v, false, false);

    fireEvent.change(screen.getByLabelText("Availability"), { target: { value: "ALWAYS" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, spellAccess: "ALWAYS", spellUses: 1, spellRegainAt: "LONG_REST" });
  });

  it("edits a PROFICIENCY selection's category", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "PROFICIENCY" };
    const onChange = renderEditor(v);

    fireEvent.change(screen.getByLabelText("Category"), { target: { value: "SKILL" } });
    expect(onChange).toHaveBeenLastCalledWith({
      ...v, proficiencyCategory: "SKILL", allowedValues: [], allowedSkillIds: [],
    });
  });

  it("shows a one-line hint for FEAT", () => {
    renderEditor({ ...defaultSelectionFields(), selectionType: "FEAT" });
    expect(screen.getByText("The player picks a feat.")).toBeInTheDocument();
  });

  it("shows a locked type as text (D7)", () => {
    renderEditor({ ...defaultSelectionFields(), selectionType: "ABILITY" }, true);
    expect(screen.queryByLabelText("Selection type")).toBeNull();
    expect(screen.getByText("Ability")).toBeInTheDocument();
  });

  describe("proficiency choice fields", () => {
    const skill: SelectionFieldsValue = {
      ...defaultSelectionFields(), selectionType: "PROFICIENCY", proficiencyCategory: "SKILL",
    };
    const tool: SelectionFieldsValue = { ...skill, proficiencyCategory: "TOOL" };

    it("skillCategoryListsSkills", () => {
      renderEditor(skill);
      const names = screen.getAllByRole("button").map((b) => b.textContent);
      expect(names).toEqual(["Arcana", "Stealth"]);
      expect(screen.getByText("None selected: any Skill may be picked.")).toBeInTheDocument();
    });

    it("toolCategoryListsLabels", () => {
      renderEditor(tool);
      const names = screen.getAllByRole("button").map((b) => b.textContent);
      expect(names).toEqual(["Alchemist's Supplies", "Thieves' Tools"]);
    });

    it("togglingBuildsTheAllowedList", () => {
      const onChange = renderEditor(skill);
      fireEvent.click(screen.getByRole("button", { name: "Stealth" }));
      expect(onChange).toHaveBeenLastCalledWith({ ...skill, allowedSkillIds: [2] });

      const toolChange = renderEditor({ ...tool, allowedValues: ["THIEVES_TOOLS"] });
      fireEvent.click(screen.getAllByRole("button", { name: "Alchemist's Supplies" })[0]);
      expect(toolChange).toHaveBeenLastCalledWith({
        ...tool, allowedValues: ["ALCHEMISTS_SUPPLIES", "THIEVES_TOOLS"],
      });
    });

    it("changingTheCategoryClearsTheList", () => {
      const v = { ...skill, allowedSkillIds: [1], allowedValues: ["X"] };
      const onChange = renderEditor(v);
      fireEvent.change(screen.getByLabelText("Category"), { target: { value: "TOOL" } });
      expect(onChange).toHaveBeenLastCalledWith({
        ...v, proficiencyCategory: "TOOL", allowedSkillIds: [], allowedValues: [],
      });
    });

    it("grantsSelectOnlyForSkills", () => {
      const onChange = renderEditor(skill);
      fireEvent.change(screen.getByLabelText("Grants"), { target: { value: "EXPERTISE" } });
      expect(onChange).toHaveBeenLastCalledWith({ ...skill, proficiencyLevel: "EXPERTISE" });
    });

    it("grantsSelectIsHiddenForOtherCategories", () => {
      renderEditor(tool);
      expect(screen.queryByLabelText("Grants")).toBeNull();
    });

    it("proficiencyCheckboxOnlyWithExpertise", () => {
      renderEditor(skill);
      expect(screen.queryByLabelText("Only skills the character is proficient in")).toBeNull();
    });

    it("proficiencyCheckboxAppearsWithExpertiseAndClearsOnSwitchBack", () => {
      const v = { ...skill, proficiencyLevel: "EXPERTISE" as const, requiresProficiency: true };
      const onChange = renderEditor(v);
      const box = screen.getByLabelText("Only skills the character is proficient in");
      expect(box).toBeChecked();
      fireEvent.click(box);
      expect(onChange).toHaveBeenLastCalledWith({ ...v, requiresProficiency: false });
      fireEvent.change(screen.getByLabelText("Grants"), { target: { value: "FULL" } });
      expect(onChange).toHaveBeenLastCalledWith({ ...v, proficiencyLevel: "FULL", requiresProficiency: false });
    });

    it("classScopeOnlyOnClassFeatures", () => {
      renderEditor(skill, false, false, false);
      expect(screen.queryByLabelText("Class scope")).toBeNull();
    });

    it("classScopeIsOfferedOnClassFeatures", () => {
      const onChange = renderEditor(skill, false, false, true);
      fireEvent.change(screen.getByLabelText("Class scope"), { target: { value: "FIRST_CLASS" } });
      expect(onChange).toHaveBeenLastCalledWith({ ...skill, classScope: "FIRST_CLASS" });
    });

    it("secondCategoryHidesTheListFields", () => {
      const loaded = {
        ...skill, allowedSkillIds: [1], allowedValues: ["X"], proficiencyLevel: "EXPERTISE" as const,
        requiresProficiency: true, classScope: "FIRST_CLASS" as const,
      };
      const onChange = renderEditor(loaded);
      fireEvent.change(screen.getByLabelText("Second category"), { target: { value: "TOOL" } });
      expect(onChange).toHaveBeenLastCalledWith({
        ...loaded, secondProficiencyCategory: "TOOL", allowedSkillIds: [], allowedValues: [],
        proficiencyLevel: "FULL", requiresProficiency: false, classScope: "ANY",
      });
    });

    it("secondCategoryHidesTheListFieldsWhenSet", () => {
      renderEditor({ ...skill, secondProficiencyCategory: "TOOL" });
      expect(screen.queryByText("Allowed")).toBeNull();
      expect(screen.queryByLabelText("Grants")).toBeNull();
      expect(screen.queryByLabelText("Class scope")).toBeNull();
      expect(screen.queryByRole("button", { name: "Arcana" })).toBeNull();
      expect(screen.getByText("A two-category choice has no allowed list.")).toBeInTheDocument();
    });

    it("secondCategoryExcludesTheFirst", () => {
      renderEditor(skill);
      const options = Array.from(screen.getByLabelText("Second category").querySelectorAll("option")).map(
        (o) => o.textContent,
      );
      expect(options[0]).toBe("None");
      expect(options).not.toContain("Skill");
      expect(options).toContain("Tool");
    });

    // B2b final review: feat-only, as the server rules.
    it("secondCategoryOnlyInFeatMode", () => {
      renderEditor({ ...skill, secondProficiencyCategory: "TOOL" }, false, false, true);
      expect(screen.queryByLabelText("Second category")).toBeNull();
      expect(screen.queryByText("A two-category choice has no allowed list.")).toBeNull();
      expect(screen.getByLabelText("Grants")).toBeInTheDocument();
      expect(screen.getByLabelText("Class scope")).toBeInTheDocument();
    });

    it("changingTheFirstCategoryToTheSecondClearsTheSecond", () => {
      const v = { ...skill, secondProficiencyCategory: "TOOL" as const };
      const onChange = renderEditor(v);
      fireEvent.change(screen.getByLabelText("Category"), { target: { value: "TOOL" } });
      expect(onChange).toHaveBeenLastCalledWith({
        ...v, proficiencyCategory: "TOOL", secondProficiencyCategory: null, allowedValues: [], allowedSkillIds: [],
      });
    });
  });

  it("savingThrowCheckboxOnlyForScoreIncrease", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "ABILITY", abilities: ["CON"] };
    const onChange = renderEditor({ ...v, grantsSavingThrow: true });
    const box = screen.getByLabelText("Also grants the saving throw");
    expect(box).toBeChecked();
    fireEvent.click(box);
    expect(onChange).toHaveBeenLastCalledWith({ ...v, grantsSavingThrow: false });
    fireEvent.change(screen.getByLabelText("Purpose"), { target: { value: "SPELLCASTING" } });
    expect(onChange).toHaveBeenLastCalledWith({ ...v, abilityPurpose: "SPELLCASTING", grantsSavingThrow: false });
  });

  it("savingThrowCheckboxOnlyInFeatMode", () => {
    renderEditor({ ...defaultSelectionFields(), selectionType: "ABILITY", abilities: ["CON"] }, false, false);
    expect(screen.queryByLabelText("Also grants the saving throw")).toBeNull();
  });

  it("savingThrowCheckboxIsHiddenForOtherPurposes", () => {
    renderEditor({ ...defaultSelectionFields(), selectionType: "ABILITY", abilityPurpose: "SPELLCASTING" });
    expect(screen.queryByLabelText("Also grants the saving throw")).toBeNull();
  });
});
