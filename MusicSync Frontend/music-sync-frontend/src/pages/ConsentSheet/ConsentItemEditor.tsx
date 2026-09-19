import { useState } from "react";
import { useConsentItemsData } from "@/hooks/useConsentItemsData";

interface ConsentItemEditorProps {
  campaignId: number;
  // Fires after any successful edit. Deleting an item destroys the answers
  // for it, so the summary below this editor has to be refetched.
  onItemsChanged: () => void;
}

export default function ConsentItemEditor({
  campaignId,
  onItemsChanged,
}: ConsentItemEditorProps) {
  const {
    items,
    loading,
    error,
    actionError,
    clearActionError,
    addItem,
    renameItem,
    removeItem,
  } = useConsentItemsData(campaignId);

  const [adding, setAdding] = useState(false);
  const [newName, setNewName] = useState("");
  const [editingId, setEditingId] = useState<number | null>(null);
  const [editingName, setEditingName] = useState("");
  const [confirmingId, setConfirmingId] = useState<number | null>(null);

  async function submitNew() {
    const ok = await addItem(newName);
    if (ok) {
      setNewName("");
      setAdding(false);
      onItemsChanged();
    }
  }

  function startRename(id: number, currentName: string) {
    clearActionError();
    setEditingId(id);
    setEditingName(currentName);
  }

  async function submitRename(id: number) {
    const ok = await renameItem(id, editingName);
    if (ok) {
      setEditingId(null);
      onItemsChanged();
    }
  }

  async function confirmDelete(id: number) {
    const ok = await removeItem(id);
    setConfirmingId(null);
    if (ok) {
      onItemsChanged();
    }
  }

  if (loading) {
    return (
      <div className="border-b border-[#1E1E1E] px-8 py-6">
        <p className="text-gray-600">Loading topics...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="border-b border-[#1E1E1E] px-8 py-6">
        <p className="text-red-500">{error}</p>
      </div>
    );
  }

  return (
    <div className="border-b border-[#1E1E1E] px-8 py-6">
      <div className="mb-3 flex items-center justify-between">
        <h2 className="text-sm tracking-wide text-[#EDEDED]">Topics</h2>
        {!adding && (
          <button
            onClick={() => {
              clearActionError();
              setAdding(true);
            }}
            className="border border-[#2A2A2A] bg-[#111111] px-3 py-1.5 text-xs tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
          >
            Add topic
          </button>
        )}
      </div>

      {items.length === 0 ? (
        <p className="text-sm text-gray-500">
          No topics yet — add one so your players have something to answer.
        </p>
      ) : (
        <ul>
          {items.map((current) => (
            <li
              key={current.id}
              className="flex items-center justify-between gap-4 border-b border-[#1E1E1E] py-2 last:border-b-0"
            >
              {editingId === current.id ? (
                <input
                  autoFocus
                  value={editingName}
                  onChange={(event) => setEditingName(event.target.value)}
                  onKeyDown={(event) => {
                    if (event.key === "Enter") submitRename(current.id);
                    if (event.key === "Escape") setEditingId(null);
                  }}
                  className="flex-1 border border-[#2A2A2A] bg-[#0B0B0B] px-2 py-1 text-sm text-[#EDEDED] outline-none"
                />
              ) : (
                <span className="text-sm text-[#EDEDED]">{current.name}</span>
              )}

              {confirmingId === current.id ? (
                <div className="flex items-center gap-3">
                  <span className="text-xs text-red-400">
                    Deletes every player&apos;s answer for this topic. This
                    cannot be undone.
                  </span>
                  <button
                    onClick={() => confirmDelete(current.id)}
                    className="border border-red-800 bg-red-900/40 px-3 py-1 text-xs tracking-wide text-red-300 transition hover:bg-red-900/70"
                  >
                    Delete
                  </button>
                  <button
                    onClick={() => setConfirmingId(null)}
                    className="border border-[#2A2A2A] bg-[#111111] px-3 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
                  >
                    Cancel
                  </button>
                </div>
              ) : (
                <div className="flex items-center gap-2">
                  <button
                    aria-label={`Rename ${current.name}`}
                    onClick={() => startRename(current.id, current.name)}
                    className="border border-[#2A2A2A] bg-[#111111] px-3 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
                  >
                    Rename
                  </button>
                  <button
                    aria-label={`Delete ${current.name}`}
                    onClick={() => {
                      clearActionError();
                      setConfirmingId(current.id);
                    }}
                    className="border border-[#2A2A2A] bg-[#111111] px-3 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
                  >
                    Delete
                  </button>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}

      {adding && (
        <div className="mt-3 flex items-center gap-2">
          <input
            autoFocus
            value={newName}
            placeholder="Topic name"
            onChange={(event) => setNewName(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === "Enter") submitNew();
              if (event.key === "Escape") {
                setAdding(false);
                setNewName("");
              }
            }}
            className="flex-1 border border-[#2A2A2A] bg-[#0B0B0B] px-2 py-1 text-sm text-[#EDEDED] outline-none"
          />
          <button
            onClick={submitNew}
            className="border border-[#2A2A2A] bg-[#151515] px-4 py-1 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
          >
            Add
          </button>
          <button
            onClick={() => {
              setAdding(false);
              setNewName("");
              clearActionError();
            }}
            className="border border-[#2A2A2A] bg-[#111111] px-4 py-1 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
          >
            Cancel
          </button>
        </div>
      )}

      {actionError && <p className="mt-2 text-xs text-red-500">{actionError}</p>}
    </div>
  );
}
