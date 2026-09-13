import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import ClassDetail from "./ClassDetail";
import { ClassDTO } from "@/types/ClassesTypes";

function baseClass(): ClassDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Barbarian",
    features: [
      {
        id: 10,
        level: 1,
        description: "Rage",
        maxUses: 2,
        regainAt: "LONG_REST",
        actions: [
          {
            id: 100, actionType: "BONUS_ACTION", isAttack: false, description: "Rage",
            parentActionId: null, mainAbility: null, range: null, durationAmount: null,
            durationUnit: null, damages: [],
          },
        ],
      },
      {
        id: 11, level: 1, description: "Unarmored Defense", maxUses: null, regainAt: null, actions: [],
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
  };
}

describe("ClassDetail", () => {
  it("renders every feature with its level/description and limited-use badge", () => {
    render(<ClassDetail {...baseProps()} />);
    expect(screen.getByText("Level 1 — Rage")).toBeInTheDocument();
    expect(screen.getByText("2× / LONG_REST")).toBeInTheDocument();
    expect(screen.getByText("Level 1 — Unarmored Defense")).toBeInTheDocument();
  });

  it("expands a feature to show its actions", () => {
    render(<ClassDetail {...baseProps()} />);
    fireEvent.click(screen.getByText("Level 1 — Rage"));
    expect(screen.getByText("BONUS_ACTION — Rage")).toBeInTheDocument();
  });

  it("opens the create-feature modal and calls onCreateFeature", async () => {
    const props = baseProps();
    render(<ClassDetail {...props} />);
    fireEvent.click(screen.getByRole("button", { name: "+ Add Feature" }));
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Danger Sense" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(props.onCreateFeature).toHaveBeenCalledWith(
      1,
      expect.objectContaining({ description: "Danger Sense" }),
    );
  });

  it("deletes a feature after confirmation", () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = baseProps();
    render(<ClassDetail {...props} />);
    fireEvent.click(screen.getAllByRole("button", { name: /delete feature/i })[0]);
    expect(props.onDeleteFeature).toHaveBeenCalledWith(1, 10);
  });

  it("opens the create-action modal from an expanded feature and calls onCreateAction", async () => {
    const props = baseProps();
    render(<ClassDetail {...props} />);
    fireEvent.click(screen.getByText("Level 1 — Unarmored Defense"));
    fireEvent.click(screen.getByRole("button", { name: "+ Add Action" }));
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Passive" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(props.onCreateAction).toHaveBeenCalledWith(
      1, 11,
      expect.objectContaining({ description: "Passive" }),
    );
  });

  it("deletes an action after confirmation", () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = baseProps();
    render(<ClassDetail {...props} />);
    fireEvent.click(screen.getByText("Level 1 — Rage"));
    fireEvent.click(screen.getByRole("button", { name: /delete action/i }));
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
});
