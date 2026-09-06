import { NotePageDTO } from "@/types/NotesTypes";

export type DropZone = "before" | "inside" | "after";

export interface DropTarget {
  newParentPageId: number | null;
  newPosition: number;
}

/**
 * offsetY: pointer Y position relative to the row's top edge.
 * elementHeight: the row's rendered height.
 */
export function getDropZone(offsetY: number, elementHeight: number): DropZone {
  if (elementHeight <= 0) return "inside";
  const ratio = offsetY / elementHeight;
  if (ratio < 1 / 3) return "before";
  if (ratio > 2 / 3) return "after";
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
