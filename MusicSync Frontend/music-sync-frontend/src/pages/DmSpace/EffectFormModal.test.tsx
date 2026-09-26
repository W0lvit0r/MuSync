import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, within } from "@testing-library/react";
import EffectFormModal, { EffectFormModalProps } from "./EffectFormModal";
import { SkillDefinitionDTO, SpellSummaryDTO } from "@/types/ClassesTypes";

const skills: SkillDefinitionDTO[] = [
  { id: 3, name: "Acrobatics", mainAbility: "DEX" },
  { id: 9, name: "Athletics", mainAbility: "STR" },
];
const spells: SpellSummaryDTO[] = [
  { id: 42, campaignId: null, name: "Fireball", level: 3 },
  { id: 43, campaignId: 7, name: "Frost Nova", level: 2 },
  { id: 44, campaignId: null, name: "Mage Hand", level: 0 },
];

function setup(overrides: Partial<EffectFormModalProps> = {}) {
  const props: EffectFormModalProps = {
    skillDefinitions: skills,
    spells,
    referenceError: null,
    onClose: vi.fn(),
    onSubmit: vi.fn().mockResolvedValue(undefined),
    ...overrides,
  };
  render(<EffectFormModal {...props} />);
  return props;
}

const change = (label: string, value: string) =>
  fireEvent.change(screen.getByLabelText(label), { target: { value } });
const save = () => fireEvent.click(screen.getByRole("button", { name: "Save" }));

describe("EffectFormModal", () => {
  describe("modification", () => {
    it("submits a flat SET_BASE on an adjustable value", () => {
      const props = setup();
      change("Adjustable value", "ARMOR_CLASS");
      change("Modification type", "SET_BASE");
      change("Value source", "FLAT");
      change("Flat value", "10");
      change("Label", "Unarmored Defense");
      save();
      expect(props.onSubmit).toHaveBeenCalledWith({
        effectType: "MODIFICATION",
        targetType: "ADJUSTABLE_VALUE",
        adjustableValue: "ARMOR_CLASS",
        type: "SET_BASE",
        valueSource: "FLAT",
        flatValue: 10,
        label: "Unarmored Defense",
      });
    });

    it("shows only the slot picker matching the target type", () => {
      setup();
      const slots = [
        ["ADJUSTABLE_VALUE", "Adjustable value"],
        ["SKILL", "Skill"],
        ["SAVING_THROW", "Saving throw ability"],
        ["SPEED", "Speed type"],
        ["SENSE", "Sense type"],
      ];
      for (const [target, label] of slots) {
        change("Target type", target);
        for (const [, other] of slots) {
          if (other === label) expect(screen.getByLabelText(other)).toBeInTheDocument();
          else expect(screen.queryByLabelText(other)).not.toBeInTheDocument();
        }
      }
    });

    it("shows only the field the value source needs", () => {
      setup();
      change("Value source", "FLAT");
      expect(screen.getByLabelText("Flat value")).toBeInTheDocument();
      expect(screen.queryByLabelText("Source ability")).not.toBeInTheDocument();

      change("Value source", "ABILITY_MODIFIER");
      expect(screen.queryByLabelText("Flat value")).not.toBeInTheDocument();
      expect(screen.getByLabelText("Source ability")).toBeInTheDocument();

      change("Value source", "PROFICIENCY_BONUS");
      expect(screen.queryByLabelText("Flat value")).not.toBeInTheDocument();
      expect(screen.queryByLabelText("Source ability")).not.toBeInTheDocument();

      change("Value source", "LEVEL");
      expect(screen.queryByLabelText("Flat value")).not.toBeInTheDocument();
      expect(screen.queryByLabelText("Source ability")).not.toBeInTheDocument();
    });

    it("submits a LEVEL modification without flatValue or sourceAbility", () => {
      const props = setup();
      change("Value source", "LEVEL");
      change("Label", "Sneak Attack Dice");
      save();
      expect(props.onSubmit).toHaveBeenCalledWith({
        effectType: "MODIFICATION",
        targetType: "ADJUSTABLE_VALUE",
        adjustableValue: "ARMOR_CLASS",
        type: "BONUS",
        valueSource: "LEVEL",
        label: "Sneak Attack Dice",
      });
    });

    it("shows a tooltip on the LEVEL value source option", () => {
      setup();
      const select = screen.getByLabelText("Value source");
      const levelOption = Array.from(select.querySelectorAll("option")).find(
        (o) => o.value === "LEVEL",
      );
      expect(levelOption).toBeDefined();
      expect(levelOption!.title).toBe(
        "the owning root's level — class level for class features, total level otherwise",
      );
    });

    it("picks a skill from the loaded skill definitions", () => {
      const props = setup();
      change("Target type", "SKILL");
      const picker = screen.getByLabelText("Skill");
      expect(within(picker).getByRole("option", { name: "Acrobatics (DEX)" })).toBeInTheDocument();
      expect(within(picker).getByRole("option", { name: "Athletics (STR)" })).toBeInTheDocument();

      change("Label", "Tumbler");
      save();
      expect(screen.getByText("Pick a skill.")).toBeInTheDocument();
      expect(props.onSubmit).not.toHaveBeenCalled();

      change("Skill", "3");
      change("Value source", "PROFICIENCY_BONUS");
      save();
      expect(props.onSubmit).toHaveBeenCalledWith({
        effectType: "MODIFICATION",
        targetType: "SKILL",
        skillDefinitionId: 3,
        type: "BONUS",
        valueSource: "PROFICIENCY_BONUS",
        label: "Tumbler",
      });
    });

    it("submits an ability-modifier bonus to a saving throw", () => {
      const props = setup();
      change("Target type", "SAVING_THROW");
      change("Saving throw ability", "WIS");
      change("Value source", "ABILITY_MODIFIER");
      change("Source ability", "CHA");
      change("Label", "Aura of Protection");
      save();
      expect(props.onSubmit).toHaveBeenCalledWith({
        effectType: "MODIFICATION",
        targetType: "SAVING_THROW",
        savingThrowAbility: "WIS",
        type: "BONUS",
        valueSource: "ABILITY_MODIFIER",
        sourceAbility: "CHA",
        label: "Aura of Protection",
      });
    });

    it("requires a label", () => {
      const props = setup();
      save();
      expect(screen.getByText("Label is required.")).toBeInTheDocument();
      expect(props.onSubmit).not.toHaveBeenCalled();
    });
  });

  it("submits a condition effect", () => {
    const props = setup();
    change("Effect type", "CONDITION");
    expect(screen.queryByLabelText("Label")).not.toBeInTheDocument();
    change("Condition", "POISONED");
    change("Mode", "IMMUNE");
    save();
    expect(props.onSubmit).toHaveBeenCalledWith({
      effectType: "CONDITION",
      condition: "POISONED",
      mode: "IMMUNE",
    });
  });

  describe("spell", () => {
    it("filters the spell list by the search text", () => {
      setup();
      change("Effect type", "SPELL");
      change("Search spells", "F");
      const picker = screen.getByLabelText("Spell");
      expect(within(picker).getByRole("option", { name: "Fireball (level 3)" })).toBeInTheDocument();
      expect(within(picker).getByRole("option", { name: "Frost Nova (level 2, homebrew)" })).toBeInTheDocument();
      expect(within(picker).queryByRole("option", { name: /Mage Hand/ })).not.toBeInTheDocument();
    });

    it("requires a spell, and submits permanent access without uses", () => {
      const props = setup();
      change("Effect type", "SPELL");
      save();
      expect(screen.getByText("Pick a spell.")).toBeInTheDocument();

      change("Spell", "44");
      expect(screen.queryByLabelText("Max uses")).not.toBeInTheDocument();
      save();
      expect(props.onSubmit).toHaveBeenCalledWith({
        effectType: "SPELL",
        spellId: 44,
        accessType: "PERMANENT",
      });
    });

    it("reveals uses and regain-at for limited access", () => {
      const props = setup();
      change("Effect type", "SPELL");
      change("Spell", "42");
      change("Access type", "LIMITED");
      change("Max uses", "1");
      change("Regains at", "LONG_REST");
      save();
      expect(props.onSubmit).toHaveBeenCalledWith({
        effectType: "SPELL",
        spellId: 42,
        accessType: "LIMITED",
        maxUses: 1,
        regainAt: "LONG_REST",
        useCost: 1,
      });
    });

    it("renders access type labels for always-prepared and expanded-list", () => {
      setup();
      change("Effect type", "SPELL");
      const picker = screen.getByLabelText("Access type");
      expect(within(picker).getByRole("option", { name: "Always prepared" })).toBeInTheDocument();
      expect(within(picker).getByRole("option", { name: "Expanded list" })).toBeInTheDocument();
    });

    it("hides maxUses, regainAt, and useCost for always-prepared and expanded-list access, and submits without them", () => {
      const props = setup();
      change("Effect type", "SPELL");
      change("Spell", "42");
      change("Access type", "ALWAYS_PREPARED");
      expect(screen.queryByLabelText("Max uses")).not.toBeInTheDocument();
      expect(screen.queryByLabelText("Regains at")).not.toBeInTheDocument();
      expect(screen.queryByLabelText("Use cost")).not.toBeInTheDocument();
      save();
      expect(props.onSubmit).toHaveBeenCalledWith({
        effectType: "SPELL",
        spellId: 42,
        accessType: "ALWAYS_PREPARED",
      });
    });

    it("submits expanded-list access without maxUses, regainAt, or useCost", () => {
      const props = setup();
      change("Effect type", "SPELL");
      change("Spell", "42");
      change("Access type", "EXPANDED_LIST");
      save();
      expect(props.onSubmit).toHaveBeenCalledWith({
        effectType: "SPELL",
        spellId: 42,
        accessType: "EXPANDED_LIST",
      });
    });

    it("shows a useCost input only for limited access, defaulting to 1", () => {
      setup();
      change("Effect type", "SPELL");
      expect(screen.queryByLabelText("Use cost")).not.toBeInTheDocument();
      change("Access type", "LIMITED");
      expect(screen.getByLabelText("Use cost")).toHaveValue(1);
    });

    it("submits a custom useCost for limited access", () => {
      const props = setup();
      change("Effect type", "SPELL");
      change("Spell", "42");
      change("Access type", "LIMITED");
      change("Max uses", "3");
      change("Regains at", "SHORT_REST");
      change("Use cost", "2");
      save();
      expect(props.onSubmit).toHaveBeenCalledWith({
        effectType: "SPELL",
        spellId: 42,
        accessType: "LIMITED",
        maxUses: 3,
        regainAt: "SHORT_REST",
        useCost: 2,
      });
    });

    it("requires useCost to be a positive integer for limited access", () => {
      const props = setup();
      change("Effect type", "SPELL");
      change("Spell", "42");
      change("Access type", "LIMITED");
      change("Use cost", "0");
      save();
      expect(screen.getByText("useCost must be a positive integer")).toBeInTheDocument();
      expect(props.onSubmit).not.toHaveBeenCalled();
    });

    it("keeps the selected spell visible even when the search excludes it", () => {
      setup({
        initial: {
          id: 300, effectType: "SPELL", spellId: 44, accessType: "PERMANENT",
          maxUses: null, regainAt: null,
        },
      });
      change("Search spells", "fire");
      const picker = screen.getByLabelText("Spell");
      expect(picker).toHaveValue("44");
      expect(within(picker).getByRole("option", { name: "Mage Hand (level 0)" })).toBeInTheDocument();
    });
  });

  it("pre-fills an existing effect and locks its type", () => {
    const props = setup({
      initial: { id: 200, effectType: "CONDITION", condition: "CHARMED", mode: "ADVANTAGE_AGAINST" },
    });
    expect(screen.getByText("Edit Effect")).toBeInTheDocument();
    expect(screen.getByLabelText("Effect type")).toBeDisabled();
    expect(screen.getByLabelText("Condition")).toHaveValue("CHARMED");
    change("Mode", "APPLY");
    save();
    expect(props.onSubmit).toHaveBeenCalledWith({
      effectType: "CONDITION",
      condition: "CHARMED",
      mode: "APPLY",
    });
  });

  it("shows the backend's validation message inline and stays open", async () => {
    const props = setup({
      onSubmit: vi.fn().mockRejectedValue(new Error("savingThrowAbility is required")),
    });
    change("Label", "x");
    save();
    expect(await screen.findByText("savingThrowAbility is required")).toBeInTheDocument();
    expect(props.onClose).not.toHaveBeenCalled();
  });

  it("closes after a successful save", async () => {
    const props = setup();
    change("Label", "x");
    save();
    await vi.waitFor(() => expect(props.onClose).toHaveBeenCalled());
  });

  it("warns when spells/skills failed to load", () => {
    setup({ referenceError: "Failed to load spells and skills." });
    expect(screen.getByText("Failed to load spells and skills.")).toBeInTheDocument();
  });
});
