import { useState } from "react";
import { Pencil, Trash2 } from "lucide-react";
import { cn } from "@/lib/utils";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import { ClassDTO, isGlobalClass } from "@/types/ClassesTypes";

export interface ClassListProps {
  classes: ClassDTO[];
  selectedClassId: number | null;
  onSelect: (classId: number) => void;
  onCreate: (name: string) => Promise<void>;
  onRename: (classId: number, name: string) => Promise<void>;
  onDelete: (classId: number) => Promise<void>;
}

export default function ClassList({
  classes,
  selectedClassId,
  onSelect,
  onCreate,
  onRename,
  onDelete,
}: ClassListProps) {
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [renamingId, setRenamingId] = useState<number | null>(null);
  const [renameValue, setRenameValue] = useState("");
  const [actionError, setActionError] = useState<string | null>(null);

  function startRename(cls: ClassDTO) {
    setRenamingId(cls.id);
    setRenameValue(cls.name);
  }

  async function commitRename(classId: number) {
    const trimmed = renameValue.trim();
    setRenamingId(null);
    if (trimmed) {
      setActionError(null);
      try {
        await onRename(classId, trimmed);
      } catch (err) {
        setActionError((err as Error).message);
      }
    }
  }

  async function handleDelete(classId: number) {
    setActionError(null);
    try {
      await onDelete(classId);
    } catch (err) {
      setActionError((err as Error).message);
    }
  }

  const globalClasses = classes.filter(isGlobalClass);
  const campaignClasses = classes.filter((cls) => !isGlobalClass(cls));

  // Global (SRD) classes are shared across campaigns and read-only: their
  // rows are selectable but carry no rename/delete actions.
  function renderRow(cls: ClassDTO, editable: boolean) {
    return (
      <div
        key={cls.id}
        data-class-id={cls.id}
        data-selected={cls.id === selectedClassId}
        onClick={() => onSelect(cls.id)}
        className={cn(
          "group flex cursor-pointer items-center gap-1 px-4 py-2 text-sm tracking-wide transition",
          cls.id === selectedClassId
            ? "bg-[#1E1E1E] text-[#EDEDED]"
            : "text-gray-500 hover:bg-[#161616] hover:text-gray-300",
        )}
      >
        {renamingId === cls.id ? (
          <input
            autoFocus
            value={renameValue}
            onChange={(e) => setRenameValue(e.target.value)}
            onClick={(e) => e.stopPropagation()}
            onBlur={() => commitRename(cls.id)}
            onKeyDown={(e) => {
              if (e.key === "Enter") commitRename(cls.id);
            }}
            className="w-full border border-[#2A2A2A] bg-[#111111] px-1 text-sm text-[#EDEDED] focus:outline-none"
          />
        ) : (
          <span className="flex-1 truncate">{cls.name}</span>
        )}
        {editable && (
          <>
            <button
              aria-label={`Rename ${cls.name}`}
              onClick={(e) => {
                e.stopPropagation();
                startRename(cls);
              }}
              className="hidden shrink-0 group-hover:block"
            >
              <Pencil className="size-3 text-gray-400 hover:text-[#EDEDED]" />
            </button>
            <button
              aria-label={`Delete ${cls.name}`}
              onClick={(e) => {
                e.stopPropagation();
                if (
                  window.confirm(
                    `Delete "${cls.name}" and every Feature/Action/Damage under it?`,
                  )
                ) {
                  handleDelete(cls.id);
                }
              }}
              className="hidden shrink-0 group-hover:block"
            >
              <Trash2 className="size-3 text-gray-400 hover:text-red-400" />
            </button>
          </>
        )}
      </div>
    );
  }

  return (
    <div className="w-64 shrink-0 border-r border-[#1E1E1E] py-4">
      {actionError && (
        <p className="px-4 pb-2 text-xs text-red-500">{actionError}</p>
      )}
      {globalClasses.length > 0 && (
        <section aria-labelledby="srd-classes-heading" className="mb-4">
          <h2
            id="srd-classes-heading"
            className="px-4 pb-2 text-xs uppercase tracking-widest text-gray-500"
          >
            SRD classes
          </h2>
          {globalClasses.map((cls) => renderRow(cls, false))}
        </section>
      )}

      <section aria-labelledby="campaign-classes-heading">
        <h2
          id="campaign-classes-heading"
          className="px-4 pb-2 text-xs uppercase tracking-widest text-gray-500"
        >
          Campaign classes
        </h2>
        {campaignClasses.map((cls) => renderRow(cls, true))}
      </section>

      <button
        onClick={() => setShowCreateModal(true)}
        className="mt-2 w-full px-4 py-2 text-left text-sm tracking-wide text-gray-400 transition hover:bg-[#161616] hover:text-gray-300"
      >
        + New Class
      </button>

      {showCreateModal && (
        <CreateClassModal
          onClose={() => setShowCreateModal(false)}
          onCreate={onCreate}
        />
      )}
    </div>
  );
}

interface CreateClassModalProps {
  onClose: () => void;
  onCreate: (name: string) => Promise<void>;
}

function CreateClassModal({ onClose, onCreate }: CreateClassModalProps) {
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
        <h2 className="text-lg tracking-wide text-[#EDEDED]">New Class</h2>
        <button
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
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
