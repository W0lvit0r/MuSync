import { useState, useEffect } from "react";
import { Plus } from "lucide-react";
import { cn } from "@/lib/utils";
import {
  MoveNotePageRequestDTO,
  NotePageDTO,
  NotesScope,
} from "@/types/NotesTypes";
import { computeDropTarget, DropZone } from "./computeDropTarget";
import { wouldCreateCycle } from "./notesTreeUtils";
import NoteTreeNode, { DragOverTarget } from "./NoteTreeNode";

export interface NotesTreeProps {
  tree: NotePageDTO[];
  scope: NotesScope;
  onScopeChange: (scope: NotesScope) => void;
  selectedPageId: number | null;
  onSelect: (pageId: number) => void;
  currentUserId: number | null;
  onCreatePage: () => Promise<void>;
  onMove: (pageId: number, dto: MoveNotePageRequestDTO) => Promise<void>;
  onDelete: (pageId: number) => Promise<void>;
}

function findAncestorIds(tree: NotePageDTO[], targetId: number): Set<number> {
  const ancestors = new Set<number>();

  function traverse(nodes: NotePageDTO[]): boolean {
    for (const node of nodes) {
      if (node.id === targetId) return true;
      if (traverse(node.children)) {
        ancestors.add(node.id);
        return true;
      }
    }
    return false;
  }

  traverse(tree);
  return ancestors;
}

export default function NotesTree({
  tree,
  scope,
  onScopeChange,
  selectedPageId,
  onSelect,
  currentUserId,
  onCreatePage,
  onMove,
  onDelete,
}: NotesTreeProps) {
  const [expandedIds, setExpandedIds] = useState<Set<number>>(new Set());
  const [draggedId, setDraggedId] = useState<number | null>(null);
  const [dragOverTarget, setDragOverTarget] = useState<DragOverTarget | null>(
    null,
  );
  const [actionError, setActionError] = useState<string | null>(null);

  useEffect(() => {
    if (selectedPageId !== null) {
      const ancestorIds = findAncestorIds(tree, selectedPageId);
      setExpandedIds((prev) => {
        const next = new Set(prev);
        ancestorIds.forEach((id) => next.add(id));
        return next;
      });
    }
  }, [selectedPageId, tree]);

  function toggleExpand(id: number) {
    setExpandedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  }

  function handleDragOverNode(node: NotePageDTO, zone: DropZone) {
    setDragOverTarget({ nodeId: node.id, zone });
  }

  async function handleDrop(hoveredNode: NotePageDTO, zone: DropZone) {
    setDragOverTarget(null);
    if (draggedId === null) return;
    setActionError(null);
    const newParentId = zone === "inside" ? hoveredNode.id : hoveredNode.parentPageId;
    if (wouldCreateCycle(tree, draggedId, newParentId)) {
      setActionError("Can't move a page into one of its own sub-pages.");
      setDraggedId(null);
      return;
    }
    const target = computeDropTarget(hoveredNode, zone);
    try {
      await onMove(draggedId, target);
    } catch (err) {
      setActionError((err as Error).message);
    } finally {
      setDraggedId(null);
    }
  }

  async function handleDelete(pageId: number) {
    setActionError(null);
    try {
      await onDelete(pageId);
    } catch (err) {
      setActionError((err as Error).message);
    }
  }

  async function handleCreatePage() {
    setActionError(null);
    try {
      await onCreatePage();
    } catch (err) {
      setActionError((err as Error).message);
    }
  }

  return (
    <div className="flex w-72 shrink-0 flex-col border-r border-black bg-[#111111] text-[#EDEDED]">
      <div className="border-b border-black p-3">
        <h2 className="mb-2 text-lg font-semibold tracking-wide">NOTES</h2>
        <div className="flex rounded-md bg-[#1A1A1A] p-1">
          <button
            onClick={() => onScopeChange("personal")}
            className={cn(
              "flex-1 rounded px-2 py-1 text-sm",
              scope === "personal" ? "bg-[#333333]" : "text-gray-400",
            )}
          >
            Personal
          </button>
          <button
            onClick={() => onScopeChange("party")}
            className={cn(
              "flex-1 rounded px-2 py-1 text-sm",
              scope === "party" ? "bg-[#333333]" : "text-gray-400",
            )}
          >
            Party
          </button>
        </div>
      </div>

      {actionError && (
        <div className="border-b border-black bg-red-950/40 px-3 py-2 text-xs text-red-300">
          {actionError}
        </div>
      )}

      <div className="flex-1 overflow-y-auto p-2">
        {tree.map((node) => (
          <NoteTreeNode
            key={node.id}
            node={node}
            depth={0}
            scope={scope}
            currentUserId={currentUserId}
            selectedPageId={selectedPageId}
            expandedIds={expandedIds}
            onToggleExpand={toggleExpand}
            onSelect={onSelect}
            draggedId={draggedId}
            dragOverTarget={dragOverTarget}
            onDragStart={setDraggedId}
            onDragEnd={() => {
              setDraggedId(null);
              setDragOverTarget(null);
            }}
            onDragOverNode={handleDragOverNode}
            onDrop={handleDrop}
            onDelete={handleDelete}
          />
        ))}
      </div>

      {scope === "personal" && (
        <div className="border-t border-black p-2">
          <button
            type="button"
            onClick={handleCreatePage}
            className="flex w-full items-center gap-2 rounded-md bg-[#1A1A1A] px-3 py-2 text-sm text-[#EDEDED] hover:bg-[#2A2A2A]"
          >
            <Plus className="size-4" /> New Page
          </button>
        </div>
      )}
    </div>
  );
}
