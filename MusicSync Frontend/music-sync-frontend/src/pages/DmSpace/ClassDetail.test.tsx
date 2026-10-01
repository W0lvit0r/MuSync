import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import ClassDetail from "./ClassDetail";
import { ClassDTO, ClassEntryDTO } from "@/types/ClassesTypes";

vi.mock("@/services/characterSheetService", () => ({
  getProficiencyLabels: vi.fn().mockResolvedValue({
    armorProficiencies: { HEAVY_ARMOR: "Heavy Armor" },
    weaponProficiencies: {},
    toolProficiencies: {},
    languages: {},
  }),
}));

const CLERIC: ClassDTO = {
  id: 3,
  campaignId: null,
  name: "Cleric",
  casterProgression: "FULL",
  hitDie: "D8",
  mainAbilities: ["WIS"],
  savingThrowProficiencies: ["WIS", "CHA"],
  spellcastingAbility: "WIS",
  replacesClassId: null,
  budgets: [],
  features: [],
};

function baseClass(): ClassDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Barbarian",
    casterProgression: null,
    hitDie: null,
    mainAbilities: [],
    savingThrowProficiencies: [],
    spellcastingAbility: null,
    replacesClassId: null,
    budgets: [],
    features: [
      {
        id: 10,
        name: "Rage",
        level: 1,
        description: "A furious battle state.",
        maxUses: 2,
        regainAt: "LONG_REST",
        actions: [
          {
            id: 100, name: "Rage", actionType: "BONUS_ACTION", isAttack: false, description: "Enter a berserker fury.",
            parentActionId: null, mainAbility: null, range: null, durationAmount: null,
            durationUnit: null, damages: [], requiresAttunement: false, attackModifier: null, weaponAttack: false,
          },
        ],
        passives: [],
        kind: "GRANTED",
        options: [],
        pickCounts: [],
      },
      {
        id: 11, kind: "GRANTED", options: [], pickCounts: [], name: "Unarmored Defense", level: 1, description: "Unarmored Defense", maxUses: null, regainAt: null, actions: [],
        passives: [
          {
            id: 50,
            name: "Unarmored Defense",
            description: "AC = 10 + DEX + CON",
            requiresAttunement: false,
            effects: [
              {
                id: 200, effectType: "MODIFICATION", targetType: "ADJUSTABLE_VALUE",
                adjustableValue: "ARMOR_CLASS", skillDefinitionId: null, savingThrowAbility: null,
                speedType: null, senseType: null, type: "SET_BASE", valueSource: "FLAT",
                flatValue: 10, sourceAbility: null, label: "Unarmored Defense",
              },
              { id: 200, effectType: "CONDITION", condition: "POISONED", mode: "IMMUNE" },
              {
                id: 300, effectType: "SPELL", spellId: 42, accessType: "LIMITED",
                maxUses: 1, regainAt: "LONG_REST",
              },
            ],
          },
        ],
      },
    ],
  };
}

function baseProps() {
  return {
    cls: baseClass(),
    onCreateFeature: vi.fn().mockResolvedValue(undefined),
    onUpdateFeature: vi.fn().mockResolvedValue(undefined),
    onDeleteFeature: vi.fn().mockResolvedValue(undefined),
    onCreateAction: vi.fn().mockResolvedValue(undefined),
    onUpdateAction: vi.fn().mockResolvedValue(undefined),
    onDeleteAction: vi.fn().mockResolvedValue(undefined),
    skillDefinitions: [{ id: 3, name: "Acrobatics", mainAbility: "DEX" as const }],
    spells: [{ id: 42, campaignId: null, name: "Fireball", level: 3 }],
    referenceError: null,
    onCreatePassive: vi.fn().mockResolvedValue(undefined),
    onUpdatePassive: vi.fn().mockResolvedValue(undefined),
    onDeletePassive: vi.fn().mockResolvedValue(undefined),
    onCreateEffect: vi.fn().mockResolvedValue(undefined),
    onUpdateEffect: vi.fn().mockResolvedValue(undefined),
    onDeleteEffect: vi.fn().mockResolvedValue(undefined),
    onUpdateClass: vi.fn().mockResolvedValue(undefined),
    onUpdateBudgets: vi.fn().mockResolvedValue(undefined),
    globals: [CLERIC],
    allClasses: [CLERIC],
    onSetReplaces: vi.fn().mockResolvedValue(undefined),
    onCopy: vi.fn(),
    classEntries: [] as ClassEntryDTO[],
    classEntriesError: null as string | null,
    onAssignClassEntry: vi.fn().mockResolvedValue(undefined),
    onCreateOption: vi.fn().mockResolvedValue(undefined),
    onOpenSubclasses: vi.fn(),
    subclassGroups: [],
    onAssignSubclass: vi.fn().mockResolvedValue(undefined),
  };
}

describe("ClassDetail", () => {
  it("renders every feature with its level/name and limited-use badge", () => {
    render(<ClassDetail {...baseProps()} />);
    expect(screen.getByText("Level 1 — Rage")).toBeInTheDocument();
    expect(screen.getByText("2 uses / long rest")).toBeInTheDocument();
    expect(screen.getByText("Level 1 — Unarmored Defense")).toBeInTheDocument();
  });

  it("expands a feature to show its description and its actions' names and descriptions", () => {
    render(<ClassDetail {...baseProps()} />);
    fireEvent.click(screen.getByText("Level 1 — Rage"));
    expect(screen.getByText("A furious battle state.")).toBeInTheDocument();
    expect(screen.getByText("BONUS_ACTION — Rage")).toBeInTheDocument();
    expect(screen.getByText("Enter a berserker fury.")).toBeInTheDocument();
  });

  it("opens the create-feature modal and calls onCreateFeature", async () => {
    const props = baseProps();
    render(<ClassDetail {...props} />);
    fireEvent.click(screen.getByRole("button", { name: "+ Add Feature" }));
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Danger Sense" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Danger Sense" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(props.onCreateFeature).toHaveBeenCalledWith(
      1,
      expect.objectContaining({ name: "Danger Sense", description: "Danger Sense" }),
    );
  });

  it("deletes a feature after confirmation", () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = baseProps();
    render(<ClassDetail {...props} />);
    fireEvent.click(screen.getAllByRole("button", { name: /delete feature/i })[0]);
    expect(window.confirm).toHaveBeenCalledWith(
      'Delete "Rage" and every Action, Passive and Effect under it?',
    );
    expect(props.onDeleteFeature).toHaveBeenCalledWith(1, 10);
  });

  it("opens the create-action modal from an expanded feature and calls onCreateAction", async () => {
    const props = baseProps();
    render(<ClassDetail {...props} />);
    fireEvent.click(screen.getByText("Level 1 — Unarmored Defense"));
    fireEvent.click(screen.getByRole("button", { name: "+ Add Action" }));
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Passive" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Passive" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(props.onCreateAction).toHaveBeenCalledWith(
      1, 11,
      expect.objectContaining({ name: "Passive", description: "Passive" }),
    );
  });

  it("deletes an action after confirmation", () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = baseProps();
    render(<ClassDetail {...props} />);
    fireEvent.click(screen.getByText("Level 1 — Rage"));
    fireEvent.click(screen.getByRole("button", { name: /delete action/i }));
    expect(window.confirm).toHaveBeenCalledWith('Delete "Rage"?');
    expect(props.onDeleteAction).toHaveBeenCalledWith(1, 10, 100);
  });

  it("surfaces the error message inline when onDeleteFeature rejects", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = baseProps();
    props.onDeleteFeature = vi.fn().mockRejectedValue(new Error("Feature is in use."));
    render(<ClassDetail {...props} />);
    fireEvent.click(screen.getAllByRole("button", { name: /delete feature/i })[0]);
    expect(await screen.findByText("Feature is in use.")).toBeInTheDocument();
  });

  it("surfaces the error message inline when onDeleteAction rejects", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = baseProps();
    props.onDeleteAction = vi.fn().mockRejectedValue(new Error("Action is in use."));
    render(<ClassDetail {...props} />);
    fireEvent.click(screen.getByText("Level 1 — Rage"));
    fireEvent.click(screen.getByRole("button", { name: /delete action/i }));
    expect(await screen.findByText("Action is in use.")).toBeInTheDocument();
  });

  describe("passives", () => {
    function expandUnarmoredDefense() {
      fireEvent.click(screen.getByText("Level 1 — Unarmored Defense"));
    }

    it("shows each passive's name, description and effect summaries", () => {
      render(<ClassDetail {...baseProps()} />);
      expandUnarmoredDefense();
      expect(screen.getByText("Unarmored Defense", { selector: "span" })).toBeInTheDocument();
      expect(screen.getByText("AC = 10 + DEX + CON")).toBeInTheDocument();
      expect(screen.getByText("SET_BASE ARMOR_CLASS = 10 · Unarmored Defense")).toBeInTheDocument();
      expect(screen.getByText("Immune to POISONED")).toBeInTheDocument();
      expect(screen.getByText("Fireball — 1× / LONG_REST")).toBeInTheDocument();
    });

    it("shows an empty state for a feature without passives", () => {
      render(<ClassDetail {...baseProps()} />);
      fireEvent.click(screen.getByText("Level 1 — Rage"));
      expect(screen.getByText("No passives yet.")).toBeInTheDocument();
    });

    it("creates a passive on the expanded feature", async () => {
      const props = baseProps();
      render(<ClassDetail {...props} />);
      fireEvent.click(screen.getByText("Level 1 — Rage"));
      fireEvent.click(screen.getByRole("button", { name: "+ Add Passive" }));
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Reckless" } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Go wild" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      expect(props.onCreatePassive).toHaveBeenCalledWith(1, 10, {
        name: "Reckless",
        description: "Go wild",
      });
    });

    it("edits a passive", () => {
      const props = baseProps();
      render(<ClassDetail {...props} />);
      expandUnarmoredDefense();
      fireEvent.click(screen.getByRole("button", { name: "Edit passive Unarmored Defense" }));
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "UD" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      expect(props.onUpdatePassive).toHaveBeenCalledWith(1, 11, 50, {
        name: "UD",
        description: "AC = 10 + DEX + CON",
      });
    });

    it("warns that a passive's effects go with it before deleting", () => {
      const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
      const props = baseProps();
      render(<ClassDetail {...props} />);
      expandUnarmoredDefense();
      fireEvent.click(screen.getByRole("button", { name: "Delete passive Unarmored Defense" }));
      expect(confirm).toHaveBeenCalledWith(
        'Delete "Unarmored Defense" and its 3 effect(s)?',
      );
      expect(props.onDeletePassive).toHaveBeenCalledWith(1, 11, 50);
    });

    it("does not delete a passive when the confirmation is cancelled", () => {
      vi.spyOn(window, "confirm").mockReturnValue(false);
      const props = baseProps();
      render(<ClassDetail {...props} />);
      expandUnarmoredDefense();
      fireEvent.click(screen.getByRole("button", { name: "Delete passive Unarmored Defense" }));
      expect(props.onDeletePassive).not.toHaveBeenCalled();
    });

    it("surfaces the error inline when onDeletePassive rejects", async () => {
      vi.spyOn(window, "confirm").mockReturnValue(true);
      const props = baseProps();
      props.onDeletePassive = vi.fn().mockRejectedValue(new Error("Passive not found."));
      render(<ClassDetail {...props} />);
      expandUnarmoredDefense();
      fireEvent.click(screen.getByRole("button", { name: "Delete passive Unarmored Defense" }));
      expect(await screen.findByText("Passive not found.")).toBeInTheDocument();
    });

    it("deletes an effect with its type in the call", () => {
      vi.spyOn(window, "confirm").mockReturnValue(true);
      const props = baseProps();
      render(<ClassDetail {...props} />);
      expandUnarmoredDefense();
      fireEvent.click(screen.getByRole("button", { name: "Delete effect Immune to POISONED" }));
      expect(props.onDeleteEffect).toHaveBeenCalledWith(1, 11, 50, "CONDITION", 200);
    });

    it("adds an effect to a passive", () => {
      const props = baseProps();
      render(<ClassDetail {...props} />);
      expandUnarmoredDefense();
      fireEvent.click(screen.getByRole("button", { name: "+ Add Effect to Unarmored Defense" }));
      fireEvent.change(screen.getByLabelText("Effect type"), { target: { value: "CONDITION" } });
      fireEvent.change(screen.getByLabelText("Condition"), { target: { value: "FRIGHTENED" } });
      fireEvent.change(screen.getByLabelText("Mode"), { target: { value: "IMMUNE" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      expect(props.onCreateEffect).toHaveBeenCalledWith(1, 11, 50, {
        effectType: "CONDITION",
        condition: "FRIGHTENED",
        mode: "IMMUNE",
      });
    });

    it("edits an effect through its typed route", () => {
      const props = baseProps();
      render(<ClassDetail {...props} />);
      expandUnarmoredDefense();
      fireEvent.click(screen.getByRole("button", { name: "Edit effect Immune to POISONED" }));
      fireEvent.change(screen.getByLabelText("Mode"), { target: { value: "APPLY" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      expect(props.onUpdateEffect).toHaveBeenCalledWith(1, 11, 50, "CONDITION", 200, {
        effectType: "CONDITION",
        condition: "POISONED",
        mode: "APPLY",
      });
    });

    it("mentions passives in the feature delete warning", () => {
      const confirm = vi.spyOn(window, "confirm").mockReturnValue(false);
      render(<ClassDetail {...baseProps()} />);
      fireEvent.click(screen.getAllByRole("button", { name: /delete feature/i })[0]);
      expect(confirm).toHaveBeenCalledWith(
        'Delete "Rage" and every Action, Passive and Effect under it?',
      );
    });
  });

  describe("homebrew class rules", () => {
    it("shows the rules editor and saves through onUpdateClass with the class id", () => {
      const props = baseProps();
      render(<ClassDetail {...props} />);
      expect(screen.queryByText("Read-only SRD class")).toBeNull();
      fireEvent.change(screen.getByLabelText(/caster progression/i), {
        target: { value: "FULL" },
      });
      fireEvent.click(screen.getByRole("button", { name: "Save Rules" }));
      expect(props.onUpdateClass).toHaveBeenCalledWith(1, {
        name: "Barbarian",
        casterProgression: "FULL",
        mainAbilities: [],
        savingThrowProficiencies: [],
      });
    });

    it("shows the replaces picker and saves through onSetReplaces with the class id", async () => {
      const props = baseProps();
      render(<ClassDetail {...props} />);
      fireEvent.change(screen.getByLabelText("Replaces SRD class"), { target: { value: "3" } });
      await waitFor(() => expect(props.onSetReplaces).toHaveBeenCalledWith(1, 3));
    });

    it("has no copy button", () => {
      render(<ClassDetail {...baseProps()} />);
      expect(screen.queryByRole("button", { name: "Copy as homebrew" })).toBeNull();
    });

    it("shows the budgets editor and saves through onUpdateBudgets with the class id", () => {
      const props = baseProps();
      render(<ClassDetail {...props} />);
      fireEvent.change(screen.getByLabelText("Level 1 cantrips"), { target: { value: "2" } });
      fireEvent.click(screen.getByRole("button", { name: "Save Budgets" }));
      expect(props.onUpdateBudgets).toHaveBeenCalledWith(1, [
        { classLevel: 1, cantripsKnown: 2, spellsKnown: null },
      ]);
    });
  });

  it("shows the class-entry assignment panel and assigns through onAssignClassEntry", async () => {
    const props = baseProps();
    props.classEntries = [
      {
        entryId: 40, characterId: 8, characterName: "Tess", entryName: "Cleric", level: 3,
        classId: null, className: null, subclassId: null, subclassName: null, linkedSubclassName: null,
      },
    ];
    render(<ClassDetail {...props} />);
    fireEvent.change(screen.getByLabelText("Class for Tess Cleric"), { target: { value: "3" } });
    await waitFor(() => expect(props.onAssignClassEntry).toHaveBeenCalledWith(40, 3));
  });

  it("shows a class-entry load error inline", () => {
    const props = baseProps();
    props.classEntriesError = "Failed to load class entries.";
    render(<ClassDetail {...props} />);
    expect(screen.getByText("Failed to load class entries.")).toBeInTheDocument();
  });

  describe("global SRD class", () => {
    function globalProps() {
      const props = baseProps();
      props.cls = {
        ...props.cls,
        campaignId: null,
        name: "Cleric",
        casterProgression: "FULL",
        hitDie: "D8",
        mainAbilities: ["WIS"],
        savingThrowProficiencies: ["WIS", "CHA"],
        spellcastingAbility: "WIS",
      };
      return props;
    }

    it("is marked read-only and shows its rules as text", () => {
      render(<ClassDetail {...globalProps()} />);
      expect(screen.getByText("Read-only SRD class")).toBeInTheDocument();
      expect(screen.getByText("Hit die: D8")).toBeInTheDocument();
      expect(screen.getByText("Main abilities: WIS")).toBeInTheDocument();
      expect(screen.getByText("Saving throws: WIS, CHA")).toBeInTheDocument();
      expect(screen.getByText("Spellcasting: WIS")).toBeInTheDocument();
      expect(
        screen.getByText("Caster progression: Full caster (Bard, Cleric, Druid, Sorcerer, Wizard)"),
      ).toBeInTheDocument();
    });

    it("has no rules or budgets editor", () => {
      render(<ClassDetail {...globalProps()} />);
      expect(screen.queryByRole("button", { name: "Save Rules" })).toBeNull();
      expect(screen.queryByRole("button", { name: "Save Budgets" })).toBeNull();
      expect(screen.queryByRole("combobox")).toBeNull();
    });

    it("copies itself as homebrew through onCopy", async () => {
      const props = globalProps();
      props.onCopy = vi.fn().mockResolvedValue({
        ...props.cls, id: 9, campaignId: 7, name: "Cleric (Homebrew)", replacesClassId: 1,
      });
      render(<ClassDetail {...props} />);
      fireEvent.click(screen.getByRole("button", { name: "Copy as homebrew" }));
      await waitFor(() => expect(props.onCopy).toHaveBeenCalledWith(1));
      expect(screen.queryByText(/already replaces/)).toBeNull();
    });

    it("explains when the copy could not replace the class", async () => {
      const props = globalProps();
      props.onCopy = vi.fn().mockResolvedValue({
        ...props.cls, id: 9, campaignId: 7, name: "Cleric (Homebrew)", replacesClassId: null,
      });
      render(<ClassDetail {...props} />);
      fireEvent.click(screen.getByRole("button", { name: "Copy as homebrew" }));
      expect(
        await screen.findByText(
          "Another class in this campaign already replaces Cleric, so the copy doesn't replace it.",
        ),
      ).toBeInTheDocument();
    });

    it("shows a failed copy's message inline", async () => {
      const props = globalProps();
      props.onCopy = vi.fn().mockRejectedValue(new Error("Failed to copy class."));
      render(<ClassDetail {...props} />);
      fireEvent.click(screen.getByRole("button", { name: "Copy as homebrew" }));
      expect(await screen.findByText("Failed to copy class.")).toBeInTheDocument();
    });

    it("has no replaces picker", () => {
      render(<ClassDetail {...globalProps()} />);
      expect(screen.queryByLabelText("Replaces SRD class")).toBeNull();
    });

    it("shows its features without any add, edit or delete control", () => {
      render(<ClassDetail {...globalProps()} />);
      fireEvent.click(screen.getByText("Level 1 — Rage"));
      fireEvent.click(screen.getByText("Level 1 — Unarmored Defense"));
      expect(screen.getByText("BONUS_ACTION — Rage")).toBeInTheDocument();
      expect(screen.getByText("Immune to POISONED")).toBeInTheDocument();
      expect(screen.queryAllByRole("button", { name: /add|edit|delete/i })).toEqual([]);
    });
  });

  describe("feature kinds", () => {
    function kindOptions(): (string | null)[] {
      return Array.from(screen.getByLabelText("Kind").querySelectorAll("option")).map(
        (o) => o.textContent,
      );
    }

    const selection = {
      id: 30, kind: "SUBCLASS_SELECTION" as const, name: "Primal Path", level: 3,
      description: "Choose a path.", maxUses: null, regainAt: null, actions: [], passives: [],
      options: [], pickCounts: [],
    };

    it("offers Subclass Selection when the class has none yet", () => {
      render(<ClassDetail {...baseProps()} />);
      fireEvent.click(screen.getByRole("button", { name: "+ Add Feature" }));
      expect(kindOptions()).toEqual(["Granted", "Choice", "Subclass Selection"]);
    });

    it("offers only Granted and Choice once a selection exists", () => {
      const props = baseProps();
      props.cls = { ...props.cls, features: [...props.cls.features, selection] };
      render(<ClassDetail {...props} />);
      fireEvent.click(screen.getByRole("button", { name: "+ Add Feature" }));
      expect(kindOptions()).toEqual(["Granted", "Choice"]);
    });

    it("opens the subclasses for this class from its selection feature", () => {
      const props = baseProps();
      props.cls = { ...props.cls, features: [...props.cls.features, selection] };
      render(<ClassDetail {...props} />);
      fireEvent.click(screen.getByText("Level 3 — Primal Path (Subclass Selection)"));
      fireEvent.click(screen.getByRole("button", { name: "Manage subclasses →" }));
      expect(props.onOpenSubclasses).toHaveBeenCalledWith(1);
    });
  });

  it("offers First class only on a class feature's proficiency grant (A11)", () => {
    render(<ClassDetail {...baseProps()} />);
    fireEvent.click(screen.getByText("Level 1 — Unarmored Defense"));
    fireEvent.click(screen.getByRole("button", { name: "+ Add Effect to Unarmored Defense" }));
    fireEvent.change(screen.getByLabelText("Effect type"), { target: { value: "PROFICIENCY" } });
    expect(screen.getByLabelText(/First class only/)).toBeInTheDocument();
  });
});
