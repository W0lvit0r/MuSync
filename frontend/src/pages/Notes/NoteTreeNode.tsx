import { ChevronDown, ChevronRight, Lock, Trash2 } from "lucide-react";
import { cn } from "@/lib/utils";
import { NotePageDTO, NotesScope } from "@/types/NotesTypes";
import { DropZone, getDropZone } from "./computeDropTarget";

export interface DragOverTarget {
  nodeId: number;
  zone: DropZone;
}

export interface NoteTreeNodeProps {
  node: NotePageDTO;
  depth: number;
  scope: NotesScope;
  currentUserId: number | null;
  selectedPageId: number | null;
  expandedIds: Set<number>;
  onToggleExpand: (id: number) => void;
  onSelect: (id: number) => void;
  draggedId: number | null;
  dragOverTarget: DragOverTarget | null;
  onDragStart: (id: number) => void;
  onDragEnd: () => void;
  onDragOverNode: (node: NotePageDTO, zone: DropZone) => void;
  onDrop: (hoveredNode: NotePageDTO, zone: DropZone) => void;
  onDelete: (id: number) => void;
}

export default function NoteTreeNode({
  node,
  depth,
  scope,
  currentUserId,
  selectedPageId,
  expandedIds,
  onToggleExpand,
  onSelect,
  draggedId,
  dragOverTarget,
  onDragStart,
  onDragEnd,
  onDragOverNode,
  onDrop,
  onDelete,
}: NoteTreeNodeProps) {
  const isOwn = node.ownerId === currentUserId;
  const isDraggable = scope === "personal" && isOwn;
  const isExpanded = expandedIds.has(node.id);
  const hasChildren = node.children.length > 0;
  const dropZone =
    dragOverTarget?.nodeId === node.id ? dragOverTarget.zone : null;

  function handleDragOver(e: React.DragEvent<HTMLDivElement>) {
    if (draggedId === null || draggedId === node.id) return;
    e.preventDefault();
    const rect = e.currentTarget.getBoundingClientRect();
    const zone = getDropZone(e.clientY - rect.top, rect.height);
    onDragOverNode(node, zone);
  }

  function handleDrop(e: React.DragEvent<HTMLDivElement>) {
    if (draggedId === null || draggedId === node.id) return;
    e.preventDefault();
    const rect = e.currentTarget.getBoundingClientRect();
    const zone = getDropZone(e.clientY - rect.top, rect.height);
    onDrop(node, zone);
  }

  return (
    <div>
      <div
        data-page-id={node.id}
        data-selected={node.id === selectedPageId}
        draggable={isDraggable}
        onDragStart={(e) => {
          e.dataTransfer.setData("text/plain", String(node.id));
          e.dataTransfer.effectAllowed = "move";
          onDragStart(node.id);
        }}
        onDragEnd={onDragEnd}
        onDragOver={handleDragOver}
        onDrop={handleDrop}
        onClick={() => onSelect(node.id)}
        style={{ paddingLeft: depth * 16 }}
        className={cn(
          "group flex cursor-pointer items-center gap-1 rounded border-y-2 border-transparent px-2 py-1 hover:bg-[#1E1E1E]",
          node.id === selectedPageId && "bg-[#2A2A2A]",
          dropZone === "before" && "border-t-blue-400",
          dropZone === "after" && "border-b-blue-400",
          dropZone === "inside" && "bg-[#26344A] ring-1 ring-inset ring-blue-400",
        )}
      >
        {hasChildren ? (
          <button
            onClick={(e) => {
              e.stopPropagation();
              onToggleExpand(node.id);
            }}
            className="shrink-0"
          >
            {isExpanded ? (
              <ChevronDown className="size-4" />
            ) : (
              <ChevronRight className="size-4" />
            )}
          </button>
        ) : (
          <span className="inline-block size-4 shrink-0" />
        )}
        <span title={node.title} className="truncate">
          {node.title}
        </span>
        {node.visibility === "PRIVATE" && (
          <Lock data-lock-icon className="size-3 shrink-0 text-gray-400" />
        )}
        {isOwn && scope === "personal" && (
          <button
            data-delete-button
            onClick={(e) => {
              e.stopPropagation();
              if (window.confirm(`Delete "${node.title}" and all its sub-pages?`)) {
                onDelete(node.id);
              }
            }}
            className="ml-auto hidden shrink-0 group-hover:block"
          >
            <Trash2 className="size-3 text-gray-400 hover:text-red-400" />
          </button>
        )}
      </div>
      {isExpanded &&
        node.children.map((child) => (
          <NoteTreeNode
            key={child.id}
            node={child}
            depth={depth + 1}
            scope={scope}
            currentUserId={currentUserId}
            selectedPageId={selectedPageId}
            expandedIds={expandedIds}
            onToggleExpand={onToggleExpand}
            onSelect={onSelect}
            draggedId={draggedId}
            dragOverTarget={dragOverTarget}
            onDragStart={onDragStart}
            onDragEnd={onDragEnd}
            onDragOverNode={onDragOverNode}
            onDrop={onDrop}
            onDelete={onDelete}
          />
        ))}
    </div>
  );
}
