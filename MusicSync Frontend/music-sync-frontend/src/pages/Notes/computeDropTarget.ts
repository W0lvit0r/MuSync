import { NotePageDTO } from "@/types/NotesTypes";

export type DropZone = "before" | "inside" | "after";

export interface DropTarget {
  newParentPageId: number | null;
  newPosition: number;
}

/**
 * offsetY: pointer Y position relative to the row's top edge.
 * elementHeight: the row's rendered height.
 *
 * The "inside" (nest as child) zone spans the middle 50% of the row -
 * wider than a plain even split - since nesting is fiddly to hit on a
 * ~32px row otherwise. "before"/"after" (reorder as sibling) get the
 * remaining 25% at each edge.
 */
export function getDropZone(offsetY: number, elementHeight: number): DropZone {
  if (elementHeight <= 0) return "inside";
  const ratio = offsetY / elementHeight;
  if (ratio < 1 / 4) return "before";
  if (ratio > 3 / 4) return "after";
  return "inside";
}

export function computeDropTarget(
  hoveredNode: Pick<NotePageDTO, "id" | "parentPageId" | "position">,
  zone: DropZone,
): DropTarget {
  if (zone === "inside") {
    return { newParentPageId: hoveredNode.id, newPosition: 0 };
  }
  return {
    newParentPageId: hoveredNode.parentPageId,
    newPosition:
      zone === "before" ? hoveredNode.position : hoveredNode.position + 1,
  };
}
