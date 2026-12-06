import { useState } from "react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import { PassiveDTO, PassiveRequestDTO } from "@/types/ClassesTypes";

export interface PassiveFormModalProps {
  initial?: PassiveDTO;
  onClose: () => void;
  onSubmit: (dto: PassiveRequestDTO) => Promise<void>;
  // Copied into the request when defined (item passives); class passives
  // leave it out.
  requiresAttunement?: boolean;
}

// Effects are never part of this body -- the BE rejects a non-empty
// `effects` array here; they're managed one at a time via EffectFormModal.
export default function PassiveFormModal({
  initial,
  onClose,
  onSubmit,
  requiresAttunement,
}: PassiveFormModalProps) {
  const [name, setName] = useState(initial?.name ?? "");
  const [description, setDescription] = useState(initial?.description ?? "");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit() {
    if (!name.trim()) {
      setError("Name is required.");
      return;
    }
    if (!description.trim()) {
      setError("Description is required.");
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await onSubmit({
        name: name.trim(),
        description: description.trim(),
        ...(requiresAttunement !== undefined && { requiresAttunement }),
      });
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
        <h2 className="text-lg tracking-wide text-[#EDEDED]">
          {initial ? "Edit Passive" : "New Passive"}
        </h2>
        <button
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          ✕
        </button>
      </div>

      <div className="mt-4 flex flex-col gap-3">
        <label className="text-xs tracking-wide text-gray-500">
          Name
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
        </label>

        <label className="text-xs tracking-wide text-gray-500">
          Description
          <textarea
            rows={3}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="mt-1 w-full resize-y border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
        </label>
      </div>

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
          {submitting ? "Saving..." : "Save"}
        </button>
      </div>
    </ModalShell>
  );
}
