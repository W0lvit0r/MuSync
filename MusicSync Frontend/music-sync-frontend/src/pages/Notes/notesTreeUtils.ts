import { NotePageDTO, NoteVisibility } from "@/types/NotesTypes";

export function findNodeById(
  tree: NotePageDTO[],
  id: number,
): NotePageDTO | null {
  for (const node of tree) {
    if (node.id === id) return node;
    const found = findNodeById(node.children, id);
    if (found) return found;
  }
  return null;
}

export function containsId(node: NotePageDTO, targetId: number): boolean {
  if (node.id === targetId) return true;
  return node.children.some((child) => containsId(child, targetId));
}

export function wouldCreateCycle(
  tree: NotePageDTO[],
  draggedId: number,
  newParentId: number | null,
): boolean {
  if (newParentId === null) return false;
  if (newParentId === draggedId) return true;
  const draggedNode = findNodeById(tree, draggedId);
  if (!draggedNode) return false;
  return containsId(draggedNode, newParentId);
}

type PatchableFields = Partial<
  Pick<NotePageDTO, "title" | "content" | "visibility">
>;

function patchNode(node: NotePageDTO, id: number, fields: PatchableFields): NotePageDTO {
  if (node.id === id) {
    return { ...node, ...fields };
  }
  if (node.children.length === 0) return node;
  return { ...node, children: node.children.map((c) => patchNode(c, id, fields)) };
}

export function replaceNodeFields(
  tree: NotePageDTO[],
  id: number,
  fields: PatchableFields,
): NotePageDTO[] {
  return tree.map((node) => patchNode(node, id, fields));
}

function filterOut(nodes: NotePageDTO[], id: number): NotePageDTO[] {
  return nodes
    .filter((node) => node.id !== id)
    .map((node) => ({ ...node, children: filterOut(node.children, id) }));
}

export function removeNode(tree: NotePageDTO[], id: number): NotePageDTO[] {
  return filterOut(tree, id);
}

export function appendRootNode(
  tree: NotePageDTO[],
  page: NotePageDTO,
): NotePageDTO[] {
  return [...tree, page];
}

// Re-exported so callers don't need a second import just for the type.
export type { NoteVisibility };
