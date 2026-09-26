import { useState } from "react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import { FeatRequestDTO } from "@/types/FeatsTypes";

export interface CreateFeatModalProps {
  onClose: () => void;
  onSubmit: (dto: FeatRequestDTO) => Promise<void>;
}

// A new feat starts without prerequisites or parts; both are added in the detail.
export default function CreateFeatModal({ onClose, onSubmit }: CreateFeatModalProps) {
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [repeatable, setRepeatable] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit() {
    const trimmed = name.trim();
    if (!trimmed) {
      setError("Name is required.");
      return;
    }
    if (trimmed.length > 120) {
      setError("Name must be at most 120 characters.");
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await onSubmit({
        name: trimmed,
        description: description.trim() === "" ? null : description,
        repeatable,
        prerequisites: [],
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
        <h2 className="text-lg tracking-wide text-[#EDEDED]">New Feat</h2>
        <button onClick={onClose} className="text-gray-500 transition hover:text-[#EDEDED]">
          ✕
        </button>
      </div>

      <label className="mt-4 block text-xs tracking-wide text-gray-500">
        Name
        <input
          type="text"
          aria-label="Name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
        />
      </label>

      <label className="mt-3 block text-xs tracking-wide text-gray-500">
        Description
        <textarea
          aria-label="Description"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          rows={3}
          className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
        />
      </label>

      <label className="mt-3 flex items-center gap-2 text-xs tracking-wide text-gray-500">
        <input
          type="checkbox"
          aria-label="Repeatable"
          checked={repeatable}
          onChange={(e) => setRepeatable(e.target.checked)}
        />
        Repeatable (a character can take it more than once)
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
