import { useState } from "react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import {
  FeatureDTO,
  FeatureRequestDTO,
  REGAIN_AT_OPTIONS,
  RegainAt,
} from "@/types/ClassesTypes";

export interface FeatureFormModalProps {
  initial?: FeatureDTO;
  onClose: () => void;
  onSubmit: (dto: FeatureRequestDTO) => Promise<void>;
}

export default function FeatureFormModal({
  initial,
  onClose,
  onSubmit,
}: FeatureFormModalProps) {
  const [name, setName] = useState(initial?.name ?? "");
  const [level, setLevel] = useState(initial?.level ?? 1);
  const [description, setDescription] = useState(initial?.description ?? "");
  const [limitedUse, setLimitedUse] = useState(initial?.maxUses != null);
  const [maxUses, setMaxUses] = useState(initial?.maxUses ?? 1);
  const [regainAt, setRegainAt] = useState<RegainAt>(
    initial?.regainAt ?? "LONG_REST",
  );
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit() {
    if (!name.trim()) {
      setError("Name is required.");
      return;
    }
    if (name.trim().length > 120) {
      setError("Name must be at most 120 characters.");
      return;
    }
    if (!description.trim()) {
      setError("Description is required.");
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const dto: FeatureRequestDTO = limitedUse
        ? { level, name: name.trim(), description: description.trim(), maxUses, regainAt }
        : { level, name: name.trim(), description: description.trim() };
      await onSubmit(dto);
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
          {initial ? "Edit Feature" : "New Feature"}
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
          Level
          <input
            type="number"
            min={1}
            value={level}
            onChange={(e) => setLevel(Number(e.target.value))}
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
        </label>

        <label className="text-xs tracking-wide text-gray-500">
          Description
          <input
            type="text"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
        </label>

        <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
          <input
            type="checkbox"
            checked={limitedUse}
            onChange={(e) => setLimitedUse(e.target.checked)}
          />
          Limited use?
        </label>

        {limitedUse && (
          <div className="flex gap-3">
            <label className="flex-1 text-xs tracking-wide text-gray-500">
              Max uses
              <input
                type="number"
                min={1}
                value={maxUses}
                onChange={(e) => setMaxUses(Number(e.target.value))}
                className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
              />
            </label>
            <label className="flex-1 text-xs tracking-wide text-gray-500">
              Regains at
              <select
                value={regainAt}
                onChange={(e) => setRegainAt(e.target.value as RegainAt)}
                className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
              >
                {REGAIN_AT_OPTIONS.map((option) => (
                  <option key={option} value={option}>
                    {option}
                  </option>
                ))}
              </select>
            </label>
          </div>
        )}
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
