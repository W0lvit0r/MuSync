import { useState } from "react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import {
  CASTER_PROGRESSIONS,
  CASTER_PROGRESSION_LABELS,
  CasterProgression,
  SubclassGroupDTO,
} from "@/types/ClassesTypes";

// The select's sentinel for "no override" (null on the wire) -- distinct
// from every real CasterProgression value, which are all non-empty enum
// names. Same convention as SubclassDetail's own progression select.
const INHERIT_VALUE = "";

export interface CreateSubclassModalProps {
  groups: SubclassGroupDTO[];
  // The ?classId= filter; ignored when no group matches it.
  initialClassId: number | null;
  onClose: () => void;
  onSubmit: (
    classId: number,
    name: string,
    casterProgression: CasterProgression | null,
  ) => Promise<void>;
}

export default function CreateSubclassModal({
  groups,
  initialClassId,
  onClose,
  onSubmit,
}: CreateSubclassModalProps) {
  const [classId, setClassId] = useState<number | null>(() =>
    initialClassId !== null && groups.some((g) => g.classId === initialClassId)
      ? initialClassId
      : groups[0]?.classId ?? null,
  );
  const [name, setName] = useState("");
  const [casterProgression, setCasterProgression] = useState<CasterProgression | null>(null);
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
    if (classId === null) return;
    setSubmitting(true);
    setError(null);
    try {
      await onSubmit(classId, trimmed, casterProgression);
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
        <h2 className="text-lg tracking-wide text-[#EDEDED]">New Subclass</h2>
        <button
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          ✕
        </button>
      </div>

      <label className="mt-4 block text-xs tracking-wide text-gray-500">
        Class
        <select
          aria-label="Class"
          value={classId ?? ""}
          onChange={(e) => setClassId(Number(e.target.value))}
          className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
        >
          {groups.map((group) => (
            <option key={group.classId} value={group.classId}>
              {`${group.className} — Selection at level ${group.selectionLevel}`}
            </option>
          ))}
        </select>
      </label>

      <label className="mt-3 block text-xs tracking-wide text-gray-500">
        Name
        <input
          type="text"
          value={name}
          onChange={(e) => setName(e.target.value)}
          className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
        />
      </label>

      <label className="mt-3 block text-xs tracking-wide text-gray-500">
        Caster progression
        <select
          aria-label="Caster progression"
          value={casterProgression ?? INHERIT_VALUE}
          onChange={(e) =>
            setCasterProgression(
              e.target.value === INHERIT_VALUE ? null : (e.target.value as CasterProgression),
            )
          }
          className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
        >
          <option value={INHERIT_VALUE}>Inherit from class</option>
          {CASTER_PROGRESSIONS.map((p) => (
            <option key={p} value={p}>
              {CASTER_PROGRESSION_LABELS[p]}
            </option>
          ))}
        </select>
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
