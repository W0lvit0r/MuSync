import { useState } from "react";
import { Pencil, Trash2 } from "lucide-react";
import { cn } from "@/lib/utils";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import { SpellListDTO } from "@/types/SpellsTypes";

export interface SpellListListProps {
  lists: SpellListDTO[];
  selectedListId: number | null;
  onSelect: (listId: number) => void;
  onCreate: (name: string) => Promise<void>;
  onRename: (listId: number, name: string) => Promise<void>;
  onDelete: (listId: number) => Promise<void>;
}

export default function SpellListList({
  lists,
  selectedListId,
  onSelect,
  onCreate,
  onRename,
  onDelete,
}: SpellListListProps) {
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [renamingId, setRenamingId] = useState<number | null>(null);
  const [renameValue, setRenameValue] = useState("");
  const [actionError, setActionError] = useState<string | null>(null);

  function startRename(list: SpellListDTO) {
    setRenamingId(list.id);
    setRenameValue(list.name);
  }

  async function commitRename(listId: number) {
    const trimmed = renameValue.trim();
    setRenamingId(null);
    if (trimmed) {
      setActionError(null);
      try {
        await onRename(listId, trimmed);
      } catch (err) {
        setActionError((err as Error).message);
      }
    }
  }

  async function handleDelete(listId: number) {
    setActionError(null);
    try {
      await onDelete(listId);
    } catch (err) {
      setActionError((err as Error).message);
    }
  }

  return (
    <div className="w-64 shrink-0 border-r border-[#1E1E1E] py-4">
      <h2 className="px-4 pb-2 text-xs tracking-widest text-gray-500">SPELL LISTS</h2>
      {actionError && <p className="px-4 pb-2 text-xs text-red-500">{actionError}</p>}
      {lists.map((list) => (
        <div
          key={list.id}
          data-list-id={list.id}
          data-selected={list.id === selectedListId}
          onClick={() => onSelect(list.id)}
          className={cn(
            "group flex cursor-pointer items-center gap-1 px-4 py-2 text-sm tracking-wide transition",
            list.id === selectedListId
              ? "bg-[#1E1E1E] text-[#EDEDED]"
              : "text-gray-500 hover:bg-[#161616] hover:text-gray-300",
          )}
        >
          {renamingId === list.id ? (
            <input
              autoFocus
              value={renameValue}
              onChange={(e) => setRenameValue(e.target.value)}
              onClick={(e) => e.stopPropagation()}
              onBlur={() => commitRename(list.id)}
              onKeyDown={(e) => {
                if (e.key === "Enter") commitRename(list.id);
              }}
              className="w-full border border-[#2A2A2A] bg-[#111111] px-1 text-sm text-[#EDEDED] focus:outline-none"
            />
          ) : (
            <span className="flex-1 truncate">{list.name}</span>
          )}
          <button
            aria-label={`Rename ${list.name}`}
            onClick={(e) => {
              e.stopPropagation();
              startRename(list);
            }}
            className="hidden shrink-0 group-hover:block"
          >
            <Pencil className="size-3 text-gray-400 hover:text-[#EDEDED]" />
          </button>
          <button
            aria-label={`Delete ${list.name}`}
            onClick={(e) => {
              e.stopPropagation();
              if (window.confirm(`Delete spell list "${list.name}"?`)) {
                handleDelete(list.id);
              }
            }}
            className="hidden shrink-0 group-hover:block"
          >
            <Trash2 className="size-3 text-gray-400 hover:text-red-400" />
          </button>
        </div>
      ))}

      <button
        onClick={() => setShowCreateModal(true)}
        className="mt-2 w-full px-4 py-2 text-left text-sm tracking-wide text-gray-400 transition hover:bg-[#161616] hover:text-gray-300"
      >
        + New Spell List
      </button>

      {showCreateModal && (
        <CreateSpellListModal onClose={() => setShowCreateModal(false)} onCreate={onCreate} />
      )}
    </div>
  );
}

interface CreateSpellListModalProps {
  onClose: () => void;
  onCreate: (name: string) => Promise<void>;
}

function CreateSpellListModal({ onClose, onCreate }: CreateSpellListModalProps) {
  const [name, setName] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit() {
    if (!name.trim()) {
      setError("Name is required.");
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await onCreate(name.trim());
      onClose();
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <ModalShell>
      <div className="flex items-center justify-between">
        <h2 className="text-lg tracking-wide text-[#EDEDED]">New Spell List</h2>
        <button onClick={onClose} className="text-gray-500 transition hover:text-[#EDEDED]">
          ✕
        </button>
      </div>

      <label className="mt-4 block text-xs tracking-wide text-gray-500">
        Name
        <input
          type="text"
          value={name}
          onChange={(e) => setName(e.target.value)}
          className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
        />
      </label>

      {error && <p className="mt-2 text-xs text-red-500">{error}</p>}

      <div className="mt-4 flex justify-end gap-3">
        <button
          onClick={onClose}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Cancel
        </button>
        <button
          onClick={handleSubmit}
          disabled={submitting}
          className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
        >
          {submitting ? "Creating..." : "Create"}
        </button>
      </div>
    </ModalShell>
  );
}
