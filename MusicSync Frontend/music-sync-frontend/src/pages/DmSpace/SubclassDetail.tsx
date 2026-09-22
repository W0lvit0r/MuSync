import { useEffect, useState } from "react";
import {
  SkillDefinitionDTO,
  SpellSummaryDTO,
  SubclassDTO,
  isReadOnlySubclass,
} from "@/types/ClassesTypes";
import type { SubclassTreeApi } from "@/hooks/useSubclassesData";
import FeatureFormModal from "./FeatureFormModal";
import FeatureTree from "./FeatureTree";

export interface SubclassDetailProps {
  // The occurrence selected in the list: its `inherited` flag is the one
  // of the group it was picked from.
  subclass: SubclassDTO;
  // The group's selection level, a hint for the create and edit modals. The backend
  // minimum can be higher; its 400 message shows inline in the modal.
  selectionLevel: number;
  onRename: (name: string) => Promise<void>;
  onDelete: () => Promise<void>;
  api: SubclassTreeApi;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
}

export default function SubclassDetail({
  subclass,
  selectionLevel,
  onRename,
  onDelete,
  api,
  skillDefinitions,
  spells,
  referenceError,
}: SubclassDetailProps) {
  const readOnly = isReadOnlySubclass(subclass);
  const [nameValue, setNameValue] = useState(subclass.name);
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [showCreateModal, setShowCreateModal] = useState(false);

  useEffect(() => {
    setNameValue(subclass.name);
  }, [subclass.name]);

  async function handleRename() {
    const trimmed = nameValue.trim();
    if (!trimmed) {
      setError("Name is required.");
      return;
    }
    if (trimmed.length > 120) {
      setError("Name must be at most 120 characters.");
      return;
    }
    setError(null);
    setSaving(true);
    try {
      await onRename(trimmed);
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSaving(false);
    }
  }

  async function handleDelete() {
    if (!window.confirm(`Delete "${subclass.name}" and every feature under it?`)) return;
    setError(null);
    setDeleting(true);
    try {
      await onDelete();
    } catch (err) {
      setError((err as Error).message);
      setDeleting(false);
    }
  }

  return (
    <div className="flex-1 px-8 py-6">
      <div className="mb-4 flex items-center justify-between">
        <div className="flex items-center gap-3">
          <h2 className="text-xl tracking-wide">{subclass.name}</h2>
          {readOnly && (
            <span className="border border-[#2A2A2A] px-2 py-0.5 text-xs tracking-wide text-gray-500">
              {subclass.inherited
                ? `Inherited from ${subclass.className} (read-only)`
                : "SRD subclass (read-only)"}
            </span>
          )}
        </div>
        {!readOnly && (
          <div className="flex gap-3">
            <button
              onClick={handleDelete}
              disabled={deleting}
              aria-label="Delete subclass"
              className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A] hover:text-red-400 disabled:cursor-not-allowed disabled:opacity-40"
            >
              Delete
            </button>
            <button
              onClick={() => setShowCreateModal(true)}
              className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
            >
              + Add Feature
            </button>
          </div>
        )}
      </div>

      {!readOnly && (
        <div className="mb-4 flex items-center gap-2">
          <input
            type="text"
            aria-label="Subclass name"
            value={nameValue}
            onChange={(e) => setNameValue(e.target.value)}
            className="w-72 border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
          <button
            onClick={handleRename}
            disabled={saving || nameValue.trim() === subclass.name}
            aria-label="Save name"
            className="border border-[#2A2A2A] bg-[#151515] px-3 py-1 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
          >
            {saving ? "Saving..." : "Save"}
          </button>
        </div>
      )}

      {error && <p className="mb-4 text-xs text-red-500">{error}</p>}

      <FeatureTree
        features={subclass.features}
        readOnly={readOnly}
        api={api}
        skillDefinitions={skillDefinitions}
        spells={spells}
        referenceError={referenceError}
        minLevel={selectionLevel}
      />

      {showCreateModal && (
        <FeatureFormModal
          allowedKinds={["GRANTED", "CHOICE"]}
          minLevel={selectionLevel}
          onClose={() => setShowCreateModal(false)}
          onSubmit={(dto) => api.createFeature(dto)}
        />
      )}
    </div>
  );
}
