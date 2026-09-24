import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import FeatureTree, { FeatureTreeApi } from "./FeatureTree";
import { FeatureDTO } from "@/types/ClassesTypes";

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

describe("FeatureTree", () => {
  it("renders every feature with its level and name", () => {
    render(<FeatureTree {...baseProps()} />);
    expect(screen.getByText("Level 1 — Rage")).toBeInTheDocument();
    expect(screen.getByText("Level 1 — Unarmored Defense")).toBeInTheDocument();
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
        maxUses: 2,
        regainAt: "LONG_REST",
      });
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
    expect(screen.getByText("Pick 1")).toBeInTheDocument();
  });

  it("in feat mode the edit modal has no level field", () => {
    render(<FeatureTree {...baseProps()} featMode={{ classes: [] }} />);
    fireEvent.click(screen.getByRole("button", { name: "Edit feature Rage" }));
    expect(screen.getByText("Edit Feature")).toBeInTheDocument();
    expect(screen.queryByLabelText("Level")).toBeNull();
  });
});
