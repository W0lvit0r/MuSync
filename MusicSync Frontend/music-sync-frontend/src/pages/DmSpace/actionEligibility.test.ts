import { describe, it, expect } from "vitest";
import { ActionDTO } from "@/types/ClassesTypes";
import { getEligibleParentActions, actionHasChildren } from "./actionEligibility";

function action(overrides: Partial<ActionDTO>): ActionDTO {
  return {
    id: 1,
    name: "Untitled Action",
    actionType: "ACTION",
    isAttack: false,
    description: "Untitled", requiresAttunement: false, attackModifier: null, weaponAttack: false,
    parentActionId: null,
    mainAbility: null,
    range: null,
    durationAmount: null,
    durationUnit: null,
    damages: [],
    ...overrides,
  };
}

describe("getEligibleParentActions", () => {
  it("includes a parentless, non-attack action", () => {
    const actions = [action({ id: 1, description: "Channel Divinity" })];
    expect(getEligibleParentActions(actions, null)).toEqual(actions);
  });

  it("excludes actions that are themselves attacks", () => {
    const actions = [action({ id: 1, isAttack: true })];
    expect(getEligibleParentActions(actions, null)).toEqual([]);
  });

  it("excludes actions that already have a parent", () => {
    const actions = [action({ id: 1, parentActionId: 5 })];
    expect(getEligibleParentActions(actions, null)).toEqual([]);
  });

  it("excludes the action being edited from its own eligible-parent list", () => {
    const actions = [
      action({ id: 1, description: "Channel Divinity" }),
      action({ id: 2, description: "Turn Undead" }),
    ];
    expect(getEligibleParentActions(actions, 1)).toEqual([actions[1]]);
  });
});

describe("actionHasChildren", () => {
  it("is true when another action points at it via parentActionId", () => {
    const actions = [
      action({ id: 1, description: "Channel Divinity" }),
      action({ id: 2, description: "Turn Undead", parentActionId: 1 }),
    ];
    expect(actionHasChildren(actions, 1)).toBe(true);
  });

  it("is false for a leaf action with no children", () => {
    const actions = [action({ id: 1 })];
    expect(actionHasChildren(actions, 1)).toBe(false);
  });
});
