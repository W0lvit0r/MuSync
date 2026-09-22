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
    },
    {
      id: 11, name: "Unarmored Defense", level: 1, description: "Unarmored Defense", maxUses: null, regainAt: null, actions: [],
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
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = baseProps();
    render(<FeatureTree {...props} />);
    fireEvent.click(screen.getByRole("button", { name: "Delete feature Rage" }));
    expect(props.api.deleteFeature).toHaveBeenCalledWith(10);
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
});
