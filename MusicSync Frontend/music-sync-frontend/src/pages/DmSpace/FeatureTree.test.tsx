import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import FeatureTree, { FeatureTreeApi } from "./FeatureTree";
import { FeatureDTO } from "@/types/ClassesTypes";

vi.mock("@/services/characterSheetService", () => ({
  getProficiencyLabels: vi.fn().mockResolvedValue({
    armorProficiencies: { HEAVY_ARMOR: "Heavy Armor" },
    weaponProficiencies: {},
    toolProficiencies: {},
    languages: {},
  }),
}));

// Same two features as ClassDetail.test.tsx's baseClass(): Rage with an
// action, Unarmored Defense with a passive.
function baseFeatures(): FeatureDTO[] {
  return [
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
          effects: [],
        },
      ],
    },
  ];
}

function baseApi(): FeatureTreeApi {
  return {
    updateFeature: vi.fn().mockResolvedValue(undefined),
    deleteFeature: vi.fn().mockResolvedValue(undefined),
    createAction: vi.fn().mockResolvedValue(undefined),
    updateAction: vi.fn().mockResolvedValue(undefined),
    deleteAction: vi.fn().mockResolvedValue(undefined),
    createPassive: vi.fn().mockResolvedValue(undefined),
    updatePassive: vi.fn().mockResolvedValue(undefined),
    deletePassive: vi.fn().mockResolvedValue(undefined),
    createEffect: vi.fn().mockResolvedValue(undefined),
    updateEffect: vi.fn().mockResolvedValue(undefined),
    deleteEffect: vi.fn().mockResolvedValue(undefined),
    createOption: vi.fn().mockResolvedValue(undefined),
  };
}

function baseProps() {
  return {
    features: baseFeatures(),
    readOnly: false,
    api: baseApi(),
    skillDefinitions: [{ id: 3, name: "Acrobatics", mainAbility: "DEX" as const }],
    spells: [{ id: 42, campaignId: null, name: "Fireball", level: 3 }],
    referenceError: null,
  };
}

// Magic Initiate's shape (spec example): Spell List -> Wizard -> two nested
// Selections, one SPELLS and one OPTIONS with its own option.
function featTree(): FeatureDTO[] {
  const cantrips: FeatureDTO = {
    id: 40, kind: "CHOICE", name: "Cantrips", level: 1, description: "Two Wizard cantrips.",
    maxUses: null, regainAt: null, actions: [], passives: [], options: [],
    pickCounts: [{ level: 1, picks: 2 }], selectionType: "SPELLS", spellLevel: 0, spellClassId: 4,
  };
  const arcane: FeatureDTO = {
    id: 51, kind: "OPTION", name: "Arcane", level: 1, description: "Arcane focus.",
    maxUses: null, regainAt: null, actions: [], passives: [], options: [], pickCounts: [],
  };
  const focus: FeatureDTO = {
    id: 50, kind: "CHOICE", name: "Focus", level: 1, description: "Pick a focus.",
    maxUses: null, regainAt: null, actions: [], passives: [], options: [arcane],
    pickCounts: [{ level: 1, picks: 1 }], selectionType: "OPTIONS",
  };
  const wizard: FeatureDTO = {
    id: 21, kind: "OPTION", name: "Wizard", level: 1, description: "The Wizard list.",
    maxUses: null, regainAt: null, actions: [], passives: [], options: [cantrips, focus], pickCounts: [],
  };
  return [
    {
      id: 20, kind: "CHOICE", name: "Spell List", level: 1, description: "Pick a class list.",
      maxUses: null, regainAt: null, actions: [], passives: [], options: [wizard],
      pickCounts: [{ level: 1, picks: 1 }], selectionType: "OPTIONS",
    },
  ];
}

const FEAT_MODE = { classes: [{ id: 4, name: "Wizard" }] };

describe("FeatureTree", () => {
  it("renders every feature with its level and name", () => {
    render(<FeatureTree {...baseProps()} />);
    expect(screen.getByText("Level 1 — Rage")).toBeInTheDocument();
    expect(screen.getByText("Level 1 — Unarmored Defense")).toBeInTheDocument();
  });

  it("shows a legacy (maxUses-only) feature's uses as a formatUsesFormula summary", () => {
    render(<FeatureTree {...baseProps()} />);
    // Rage: maxUses 2, regainAt LONG_REST, no usesSource -- loads as FLAT.
    expect(screen.getByText("2 uses / long rest")).toBeInTheDocument();
  });

  it("expands a feature to show its actions", () => {
    render(<FeatureTree {...baseProps()} />);
    fireEvent.click(screen.getByText("Level 1 — Rage"));
    expect(screen.getByText("BONUS_ACTION — Rage")).toBeInTheDocument();
  });

  it("hides edit/delete/add-action controls when read-only", () => {
    render(<FeatureTree {...baseProps()} readOnly />);
    fireEvent.click(screen.getByText("Level 1 — Rage"));
    expect(screen.queryByRole("button", { name: "Edit feature Rage" })).toBeNull();
    expect(screen.queryByRole("button", { name: "Delete feature Rage" })).toBeNull();
    expect(screen.queryByRole("button", { name: "+ Add Action" })).toBeNull();
  });

  it("calls api.deleteFeature after confirmation", () => {
    const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = baseProps();
    render(<FeatureTree {...props} />);
    fireEvent.click(screen.getByRole("button", { name: "Delete feature Rage" }));
    expect(confirm).toHaveBeenCalledWith(
      'Delete "Rage" and every Action, Passive and Effect under it?',
    );
    expect(props.api.deleteFeature).toHaveBeenCalledWith(10);
  });

  it("does not delete when the confirmation is declined", () => {
    vi.spyOn(window, "confirm").mockReturnValue(false);
    const props = baseProps();
    render(<FeatureTree {...props} />);
    fireEvent.click(screen.getByRole("button", { name: "Delete feature Rage" }));
    expect(props.api.deleteFeature).not.toHaveBeenCalled();
  });

  it("passes minLevel to the edit modal, refusing a level below it", () => {
    const props = baseProps();
    render(<FeatureTree {...props} minLevel={3} />);
    fireEvent.click(screen.getByRole("button", { name: "Edit feature Rage" }));
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "2" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(screen.getByText("Level must be at least 3.")).toBeInTheDocument();
    expect(props.api.updateFeature).not.toHaveBeenCalled();
  });

  it("shows a rejected api.deleteFeature's message in red", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = baseProps();
    props.api.deleteFeature = vi.fn().mockRejectedValue(new Error("Feature is in use."));
    render(<FeatureTree {...props} />);
    fireEvent.click(screen.getByRole("button", { name: "Delete feature Rage" }));
    const message = await screen.findByText("Feature is in use.");
    expect(message).toBeInTheDocument();
    expect(message).toHaveClass("text-red-500");
  });

  it("edits a feature through the edit modal and calls api.updateFeature", () => {
    const props = baseProps();
    render(<FeatureTree {...props} />);
    fireEvent.click(screen.getByRole("button", { name: "Edit feature Rage" }));
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Renamed Rage" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(props.api.updateFeature).toHaveBeenCalledWith(
      10,
      expect.objectContaining({ name: "Renamed Rage" }),
    );
  });

  describe("choice features", () => {
    function option(id: number, name: string): FeatureDTO {
      return {
        id, kind: "OPTION", name, level: 1, description: `${name} description.`,
        maxUses: null, regainAt: null, actions: [], passives: [], options: [], pickCounts: [],
      };
    }

    function choiceProps() {
      const props = baseProps();
      props.features = [
        {
          id: 20, kind: "CHOICE", name: "Fighting Style", level: 1, description: "Pick a style.",
          maxUses: null, regainAt: null, actions: [], passives: [],
          options: [option(21, "Archery"), option(22, "Defense")],
          pickCounts: [{ level: 1, picks: 1 }],
        },
      ];
      return props;
    }

    it("shows the pick counts and options, with + Add Option but no + Add Action", () => {
      render(<FeatureTree {...choiceProps()} />);
      fireEvent.click(screen.getByText("Level 1 — Fighting Style"));
      expect(screen.getByText("Level 1: pick 1")).toBeInTheDocument();
      expect(screen.getByText("Level 1 — Archery")).toBeInTheDocument();
      expect(screen.getByText("Level 1 — Defense")).toBeInTheDocument();
      expect(screen.getByRole("button", { name: "+ Add Option" })).toBeInTheDocument();
      expect(screen.queryByRole("button", { name: "+ Add Action" })).toBeNull();
    });

    it("creates an option through the option modal without uses", () => {
      const props = choiceProps();
      render(<FeatureTree {...props} />);
      fireEvent.click(screen.getByText("Level 1 — Fighting Style"));
      fireEvent.click(screen.getByRole("button", { name: "+ Add Option" }));
      expect(screen.getByText("New Option")).toBeInTheDocument();
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Dueling" } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "+2 damage." } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(props.api.createOption).toHaveBeenCalledWith(20, {
        name: "Dueling",
        description: "+2 damage.",
      });
      const sent = vi.mocked(props.api.createOption).mock.calls[0][1];
      expect(sent).not.toHaveProperty("maxUses");
      expect(sent).not.toHaveProperty("regainAt");
    });

    it("creates a limited-use option with its uses", () => {
      const props = choiceProps();
      render(<FeatureTree {...props} />);
      fireEvent.click(screen.getByText("Level 1 — Fighting Style"));
      fireEvent.click(screen.getByRole("button", { name: "+ Add Option" }));
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Dueling" } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "+2 damage." } });
      fireEvent.click(screen.getByLabelText("Limited use?"));
      fireEvent.change(screen.getByLabelText("Max uses"), { target: { value: "2" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(props.api.createOption).toHaveBeenCalledWith(20, {
        name: "Dueling",
        description: "+2 damage.",
        usesSource: "FLAT",
        usesFlat: 2,
        useRows: [],
        regainAt: "LONG_REST",
      });
      const sent = vi.mocked(props.api.createOption).mock.calls[0][1];
      expect(sent).not.toHaveProperty("maxUses");
    });

    it("adds an action to an expanded option", () => {
      const props = choiceProps();
      render(<FeatureTree {...props} />);
      fireEvent.click(screen.getByText("Level 1 — Fighting Style"));
      fireEvent.click(screen.getByText("Level 1 — Archery"));
      fireEvent.click(screen.getByRole("button", { name: "+ Add Action" }));
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Volley" } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Shoot twice." } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(props.api.createAction).toHaveBeenCalledWith(
        21,
        expect.objectContaining({ name: "Volley", description: "Shoot twice." }),
      );
    });

    it("edits an option through the option variant of the edit modal", () => {
      const props = choiceProps();
      render(<FeatureTree {...props} />);
      fireEvent.click(screen.getByText("Level 1 — Fighting Style"));
      fireEvent.click(screen.getByRole("button", { name: "Edit feature Archery" }));
      expect(screen.getByText("Edit Option")).toBeInTheDocument();
      expect(screen.queryByLabelText("Level")).toBeNull();
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Archery II" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(props.api.updateFeature).toHaveBeenCalledWith(21, {
        kind: "OPTION",
        level: 1,
        name: "Archery II",
        description: "Archery description.",
      });
    });

    it("warns that deleting a choice deletes its options too", () => {
      const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
      const props = choiceProps();
      render(<FeatureTree {...props} />);
      fireEvent.click(screen.getByRole("button", { name: "Delete feature Fighting Style" }));
      expect(confirm).toHaveBeenCalledWith(
        'Delete "Fighting Style", all its options, and every Action, Passive and Effect under them?',
      );
      expect(props.api.deleteFeature).toHaveBeenCalledWith(20);
    });

    it("does not apply minLevel to an option edit", () => {
      const props = choiceProps();
      render(<FeatureTree {...props} minLevel={3} />);
      fireEvent.click(screen.getByText("Level 1 — Fighting Style"));
      fireEvent.click(screen.getByRole("button", { name: "Edit feature Archery" }));
      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      expect(props.api.updateFeature).toHaveBeenCalledWith(21, expect.objectContaining({ level: 1 }));
    });

    it("deletes an option through api.deleteFeature", () => {
      const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
      const props = choiceProps();
      render(<FeatureTree {...props} />);
      fireEvent.click(screen.getByText("Level 1 — Fighting Style"));
      fireEvent.click(screen.getByRole("button", { name: "Delete feature Defense" }));
      expect(confirm).toHaveBeenCalledWith(
        'Delete "Defense" and every Action, Passive and Effect under it?',
      );
      expect(props.api.deleteFeature).toHaveBeenCalledWith(22);
    });

    it("hides + Add Option and the option controls when read-only", () => {
      render(<FeatureTree {...choiceProps()} readOnly />);
      fireEvent.click(screen.getByText("Level 1 — Fighting Style"));
      expect(screen.getByText("Level 1 — Archery")).toBeInTheDocument();
      expect(screen.queryByRole("button", { name: "+ Add Option" })).toBeNull();
      expect(screen.queryByRole("button", { name: "Edit feature Archery" })).toBeNull();
      expect(screen.queryByRole("button", { name: "Delete feature Archery" })).toBeNull();
    });
  });

  describe("subclass selection features", () => {
    function selectionProps() {
      const props = baseProps();
      props.features = [
        {
          id: 30, kind: "SUBCLASS_SELECTION", name: "Primal Path", level: 3, description: "Choose a path.",
          maxUses: null, regainAt: null, actions: [], passives: [], options: [], pickCounts: [],
        },
      ];
      return props;
    }

    it("is labelled Subclass Selection and links to the subclasses, with no actions or passives", () => {
      const onOpenSubclasses = vi.fn();
      render(<FeatureTree {...selectionProps()} onOpenSubclasses={onOpenSubclasses} />);
      fireEvent.click(screen.getByText("Level 3 — Primal Path (Subclass Selection)"));
      expect(screen.getByText("Choose a path.")).toBeInTheDocument();
      expect(screen.queryByRole("button", { name: "+ Add Action" })).toBeNull();
      expect(screen.queryByRole("button", { name: "+ Add Passive" })).toBeNull();
      expect(screen.queryByText(/passive/i)).toBeNull();

      fireEvent.click(screen.getByRole("button", { name: "Manage subclasses →" }));
      expect(onOpenSubclasses).toHaveBeenCalled();
    });

    it("warns that deleting it fails while the class has subclasses", () => {
      const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
      const props = selectionProps();
      render(<FeatureTree {...props} />);
      fireEvent.click(screen.getByRole("button", { name: "Delete feature Primal Path" }));
      expect(confirm).toHaveBeenCalledWith(
        'Delete "Primal Path"? Subclasses depend on it; this fails while the class has subclasses.',
      );
      expect(props.api.deleteFeature).toHaveBeenCalledWith(30);
    });
  });

  it("in feat mode shows names without levels and a Selection's pick count", () => {
    const selection: FeatureDTO = {
      id: 12, kind: "CHOICE", name: "Spell List", level: 1, description: "Pick a class list.",
      maxUses: null, regainAt: null, actions: [], passives: [], options: [],
      pickCounts: [{ level: 1, picks: 1 }],
    };
    render(<FeatureTree {...baseProps()} features={[baseFeatures()[0], selection]} featMode={{ classes: [] }} />);

    expect(screen.getByText("Rage")).toBeInTheDocument();
    expect(screen.queryByText("Level 1 — Rage")).toBeNull();
    fireEvent.click(screen.getByText("Spell List (Selection)"));
    expect(screen.getByText("Pick 1 option")).toBeInTheDocument();
  });

  // B3a: on a class, subclass or species tree a spell choice says what it
  // allows, read-only (seeded) ones included.
  it("outside feat mode a SPELLS choice shows its summary next to its pick counts", () => {
    const cantrip: FeatureDTO = {
      id: 12, kind: "CHOICE", name: "Cantrip", level: 1, description: "One Wizard cantrip.",
      maxUses: null, regainAt: null, actions: [], passives: [], options: [],
      pickCounts: [{ level: 1, picks: 1 }], selectionType: "SPELLS", spellLevel: 0, spellClassId: 4,
      attackRollOnly: true, spellAccess: "LIMITED", spellUses: 1, spellRegainAt: "LONG_REST",
    };
    render(<FeatureTree {...baseProps()} features={[cantrip]} readOnly spellClasses={[{ id: 4, name: "Wizard" }]} />);

    fireEvent.click(screen.getByText("Level 1 — Cantrip"));

    expect(screen.getByText("Pick 1 cantrip from Wizard · attack-roll cantrips · 1/long rest")).toBeInTheDocument();
  });

  it("outside feat mode the other choice types show no summary line", () => {
    const style: FeatureDTO = {
      id: 12, kind: "CHOICE", name: "Fighting Style", level: 1, description: "Pick a style.",
      maxUses: null, regainAt: null, actions: [], passives: [], options: [],
      pickCounts: [{ level: 1, picks: 1 }], selectionType: "OPTIONS",
    };
    render(<FeatureTree {...baseProps()} features={[style]} />);

    fireEvent.click(screen.getByText("Level 1 — Fighting Style"));

    expect(screen.queryByText("Pick 1 option")).toBeNull();
  });

  it("in feat mode the edit modal has no level field", () => {
    render(<FeatureTree {...baseProps()} featMode={{ classes: [] }} />);
    fireEvent.click(screen.getByRole("button", { name: "Edit feature Rage" }));
    expect(screen.getByText("Edit Feature")).toBeInTheDocument();
    expect(screen.queryByLabelText("Level")).toBeNull();
  });

  it("in feat mode shows summaries and an option's nested Selections (D6)", () => {
    render(<FeatureTree {...baseProps()} features={featTree()} featMode={FEAT_MODE} />);

    fireEvent.click(screen.getByText("Spell List (Selection)"));
    expect(screen.getByText("Pick 1 option")).toBeInTheDocument();
    fireEvent.click(screen.getByText("Wizard"));
    fireEvent.click(screen.getByText("Cantrips (Selection)"));
    expect(screen.getByText("Pick 2 cantrips from Wizard")).toBeInTheDocument();
    // A SPELLS Selection has no options (P4): only Spell List offers one so far.
    expect(screen.getAllByRole("button", { name: "+ Add Option" })).toHaveLength(1);

    fireEvent.click(screen.getByText("Focus (Selection)"));
    fireEvent.click(screen.getByText("Arcane"));
    // Only an option of a top-level Selection can hold a Selection.
    expect(screen.getAllByRole("button", { name: /^Add a Selection to/ })).toHaveLength(1);
    expect(screen.getByRole("button", { name: "Add a Selection to Wizard" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Add a Selection to Arcane" })).toBeNull();
  });

  it("+ Selection opens a Selection-only modal and calls api.createSelection", () => {
    const props = baseProps();
    const createSelection = vi.fn().mockResolvedValue(undefined);
    render(<FeatureTree {...props} api={{ ...props.api, createSelection }} features={featTree()} featMode={FEAT_MODE} />);

    fireEvent.click(screen.getByText("Spell List (Selection)"));
    fireEvent.click(screen.getByText("Wizard"));
    fireEvent.click(screen.getByRole("button", { name: "Add a Selection to Wizard" }));
    expect(screen.getByText("New Selection")).toBeInTheDocument();
    expect(screen.queryByLabelText("Kind")).toBeNull();

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Level 1 Spell" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "One level-1 spell." } });
    fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "SPELLS" } });
    fireEvent.change(screen.getByLabelText("Spell level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Spell class"), { target: { value: "4" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(createSelection).toHaveBeenCalledWith(21, {
      kind: "CHOICE",
      level: 1,
      name: "Level 1 Spell",
      description: "One level-1 spell.",
      pickCounts: [{ level: 1, picks: 1 }],
      selectionType: "SPELLS",
      spellLevel: 1,
      spellClassId: 4,
    });
  });

  it("offers no nested Selection outside feat mode", () => {
    const [top] = featTree();
    render(<FeatureTree {...baseProps()} features={[{ ...top, options: [{ ...top.options[0], options: [] }] }]} />);
    fireEvent.click(screen.getByText("Level 1 — Spell List"));
    fireEvent.click(screen.getByText("Level 1 — Wizard"));
    expect(screen.queryByRole("button", { name: /^Add a Selection to/ })).toBeNull();
  });

  it("in feat mode, deleting an ABILITY or SPELLS Selection doesn't mention options it doesn't have", () => {
    const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
    const ability: FeatureDTO = {
      id: 60, kind: "CHOICE", name: "Ability Bump", level: 1, description: "x",
      maxUses: null, regainAt: null, actions: [], passives: [], options: [],
      pickCounts: [{ level: 1, picks: 1 }], selectionType: "ABILITY",
      abilities: ["STR"], abilityPurpose: "SCORE_INCREASE", allowRepeat: false,
    };
    render(<FeatureTree {...baseProps()} features={[ability]} featMode={FEAT_MODE} />);
    fireEvent.click(screen.getByRole("button", { name: "Delete feature Ability Bump" }));
    expect(confirm).toHaveBeenCalledWith('Delete "Ability Bump" and every Action, Passive and Effect under it?');
  });

  it("in feat mode, an OPTIONS Selection keeps the 'all its options' wording", () => {
    const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
    render(<FeatureTree {...baseProps()} features={featTree()} featMode={FEAT_MODE} />);
    fireEvent.click(screen.getByRole("button", { name: "Delete feature Spell List" }));
    expect(confirm).toHaveBeenCalledWith(
      'Delete "Spell List", all its options, and every Action, Passive and Effect under them?',
    );
  });

  it("in feat mode, deleting an OPTION with nested Selections warns they're deleted too", () => {
    const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
    render(<FeatureTree {...baseProps()} features={featTree()} featMode={FEAT_MODE} />);
    fireEvent.click(screen.getByText("Spell List (Selection)"));
    fireEvent.click(screen.getByRole("button", { name: "Delete feature Wizard" }));
    expect(confirm).toHaveBeenCalledWith(
      'Delete "Wizard", its nested Selections, and every Action, Passive and Effect under it?',
    );
  });

  it("in feat mode, doesn't render the empty Selection spacer under a leaf option with no nested Selections", () => {
    const leaf: FeatureDTO = {
      id: 70, kind: "OPTION", name: "Leaf", level: 1, description: "x",
      maxUses: null, regainAt: null, actions: [], passives: [], options: [], pickCounts: [],
    };
    const topChoice: FeatureDTO = {
      id: 71, kind: "CHOICE", name: "Bonus", level: 1, description: "x",
      maxUses: null, regainAt: null, actions: [], passives: [], options: [leaf],
      pickCounts: [{ level: 1, picks: 1 }], selectionType: "OPTIONS",
    };
    const { container } = render(
      <FeatureTree {...baseProps()} features={[topChoice]} featMode={FEAT_MODE} readOnly />,
    );
    fireEvent.click(screen.getByText("Bonus (Selection)"));
    fireEvent.click(screen.getByText("Leaf"));
    // Only the Selection's own OPTIONS wrapper (holding Leaf) should exist;
    // Leaf has no nested Selections and, being read-only, no "+ Selection"
    // button either, so it must not render an empty spacer of its own.
    const wrappers = container.querySelectorAll('div[class="ml-4 flex flex-col gap-2 pb-2"]');
    expect(wrappers).toHaveLength(1);
  });

  describe("proficiency effects", () => {
    function openAddEffect() {
      fireEvent.click(screen.getByText("Level 1 — Unarmored Defense"));
      fireEvent.click(screen.getByRole("button", { name: "+ Add Effect to Unarmored Defense" }));
      fireEvent.change(screen.getByLabelText("Effect type"), { target: { value: "PROFICIENCY" } });
    }

    it("offers First class only when the tree allows it", () => {
      render(<FeatureTree {...baseProps()} allowFirstClassOnly />);
      openAddEffect();
      expect(screen.getByLabelText(/First class only/)).toBeInTheDocument();
    });

    it("leaves First class only out by default", () => {
      render(<FeatureTree {...baseProps()} />);
      openAddEffect();
      expect(screen.getByLabelText("Category")).toBeInTheDocument();
      expect(screen.queryByLabelText(/First class only/)).not.toBeInTheDocument();
    });

    it("summarizes a grant with the server's label", async () => {
      const props = baseProps();
      props.features[1].passives[0].effects = [
        {
          id: 7, effectType: "PROFICIENCY", category: "ARMOR", value: "HEAVY_ARMOR",
          skillDefinitionId: null, level: null, firstClassOnly: true,
        },
      ];
      render(<FeatureTree {...props} />);
      fireEvent.click(screen.getByText("Level 1 — Unarmored Defense"));
      expect(await screen.findByText("Proficiency: Heavy Armor (first class only)")).toBeInTheDocument();
    });
  });
});

describe("FeatureTree, levelless", () => {
  it("shows a part without its level", () => {
    render(<FeatureTree {...baseProps()} levelless />);
    expect(screen.getByText("Rage")).toBeInTheDocument();
    expect(screen.queryByText("Level 1 — Rage")).toBeNull();
  });

  it("says what a non-OPTIONS choice is, and keeps 'Picks: n' for a plain one", () => {
    const props = baseProps();
    props.features = [
      {
        id: 20, kind: "CHOICE", name: "Languages", level: 1, description: "Two.", maxUses: null, regainAt: null,
        actions: [], passives: [], options: [], pickCounts: [{ level: 1, picks: 2 }],
        selectionType: "PROFICIENCY", proficiencyCategory: "LANGUAGE",
      },
      {
        id: 21, kind: "CHOICE", name: "Trinket", level: 1, description: "One.", maxUses: null, regainAt: null,
        actions: [], passives: [], options: [], pickCounts: [{ level: 1, picks: 1 }], selectionType: "OPTIONS",
      },
    ];
    render(<FeatureTree {...props} readOnly levelless />);
    fireEvent.click(screen.getByText("Languages"));
    fireEvent.click(screen.getByText("Trinket"));

    expect(screen.getByText("Pick 2 proficiencies · Language")).toBeInTheDocument();
    expect(screen.getByText("Picks: 1")).toBeInTheDocument();
  });
});
