import { ActionDTO } from "@/types/ClassesTypes";

// Mirrors the contract's parentActionId rule: the referenced parent must
// belong to the same Feature, have no parent of its own, and not itself
// be an attack. Does NOT constrain the action being edited's own
// isAttack value — see the design spec's correction.
export function getEligibleParentActions(
  actions: ActionDTO[],
  excludeActionId: number | null,
): ActionDTO[] {
  return actions.filter(
    (a) =>
      a.id !== excludeActionId &&
      !a.isAttack &&
      a.parentActionId === null,
  );
}

export function actionHasChildren(
  actions: ActionDTO[],
  actionId: number,
): boolean {
  return actions.some((a) => a.parentActionId === actionId);
}
