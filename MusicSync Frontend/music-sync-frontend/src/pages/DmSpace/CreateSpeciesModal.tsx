import { useState } from "react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import { SpeciesDTO, SpeciesRequestDTO } from "@/types/SpeciesTypes";
import SpeciesFieldsEditor, { SpeciesFieldsValue } from "./SpeciesFieldsEditor";

export interface CreateSpeciesModalProps {
  species: SpeciesDTO[];
  initialParentId: number | null;
  onClose: () => void;
  onSubmit: (dto: SpeciesRequestDTO) => Promise<void>;
}

// D2/D4: only top-level species can be parents, and a global one only if it
// already is a parent. A homebrew leaf with features or characters is still
// listed; the server answers 409 with a message (D3).
export function validParents(tree: SpeciesDTO[]): SpeciesDTO[] {
  return tree.filter((s) => s.campaignId !== null || !s.leaf);
}

const EMPTY: SpeciesFieldsValue = { sizes: [], creatureType: null, spellcastingAbilities: [], description: "" };

export default function CreateSpeciesModal({ species, initialParentId, onClose, onSubmit }: CreateSpeciesModalProps) {
  const parents = validParents(species);
  const [parentId, setParentId] = useState<number | null>(
    parents.some((p) => p.id === initialParentId) ? initialParentId : null,
  );
  const [name, setName] = useState("");
  const [fields, setFields] = useState<SpeciesFieldsValue>(() => {
    const parent = parents.find((p) => p.id === initialParentId);
    return parent ? { ...EMPTY, sizes: parent.sizes, creatureType: parent.creatureType, spellcastingAbilities: parent.spellcastingAbilities } : EMPTY;
  });
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // D6: picking a parent prefills its values; the DM can still change them.
  function changeParent(value: string) {
    const id = value === "" ? null : Number(value);
    setParentId(id);
    const parent = parents.find((p) => p.id === id);
    if (parent) {
      setFields({
        ...fields,
        sizes: parent.sizes,
        creatureType: parent.creatureType,
        spellcastingAbilities: parent.spellcastingAbilities,
      });
    }
  }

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
      // sizes and spellcastingAbilities are explicit, never null: what the
      // DM sees is what is saved. creatureType is the exception: sent as
      // null with a parent, the backend copies it from the parent (A6).
      await onSubmit({
        name: trimmed,
        parentId,
        description: fields.description.trim() === "" ? null : fields.description,
        sizes: fields.sizes,
        creatureType: fields.creatureType,
        spellcastingAbilities: fields.spellcastingAbilities,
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
        <h2 className="text-lg tracking-wide text-[#EDEDED]">New Species</h2>
        <button onClick={onClose} className="text-gray-500 transition hover:text-[#EDEDED]">
          ✕
        </button>
      </div>

      <label className="mt-4 block text-xs tracking-wide text-gray-500">
        Parent
        <select
          aria-label="Parent"
          value={parentId ?? ""}
          onChange={(e) => changeParent(e.target.value)}
          className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
        >
          <option value="">None (top-level species)</option>
          {parents.map((p) => (
            <option key={p.id} value={p.id}>
              {p.name}
            </option>
          ))}
        </select>
      </label>

      <label className="mt-3 block text-xs tracking-wide text-gray-500">
        Name
        <input
          type="text"
          aria-label="Name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
        />
      </label>

      <div className="mt-3">
        <SpeciesFieldsEditor value={fields} onChange={setFields} />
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
          {submitting ? "Creating..." : "Create"}
        </button>
      </div>
    </ModalShell>
  );
}
