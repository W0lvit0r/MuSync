import { useEffect, useState } from "react";
import { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import { SkillDefinitionDTO, SpellSummaryDTO } from "@/types/ClassesTypes";
import {
  BackgroundDTO,
  BackgroundItemDTO,
  BackgroundRequestDTO,
  isReadOnlyBackground,
} from "@/types/BackgroundsTypes";
import type { BackgroundTreeApi } from "@/hooks/useBackgroundsData";
import BackgroundEquipmentEditor from "./BackgroundEquipmentEditor";
import FeatureFormModal from "./FeatureFormModal";
import FeatureTree from "./FeatureTree";
import {
  EquipmentDraftRow,
  equipmentKey,
  toEquipmentDrafts,
  toEquipmentRequest,
  validateEquipment,
} from "./backgroundEquipment";

export interface BackgroundDetailProps {
  background: BackgroundDTO;
  // The catalogue items an equipment row can offer.
  items: BackgroundItemDTO[];
  itemsError: string | null;
  onSave: (dto: BackgroundRequestDTO) => Promise<void>;
  onDelete: () => Promise<void>;
  api: BackgroundTreeApi;
  proficiencyLabels: ProficiencyLabelsDTO | null;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
}

const BUTTON =
  "border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40";
const INPUT =
  "mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none";

export default function BackgroundDetail({
  background,
  items,
  itemsError,
  onSave,
  onDelete,
  api,
  proficiencyLabels,
  skillDefinitions,
  spells,
  referenceError,
}: BackgroundDetailProps) {
  const readOnly = isReadOnlyBackground(background);
  const [name, setName] = useState(background.name);
  const [description, setDescription] = useState(background.description ?? "");
  const [gold, setGold] = useState(String(background.gold));
  const [equipment, setEquipment] = useState<EquipmentDraftRow[]>(() => toEquipmentDrafts(background.equipment));
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [showCreateModal, setShowCreateModal] = useState(false);

  // Keyed on the saved field values, not the object: a feature-tree mutation
  // replaces the BackgroundDTO without touching these and must not clobber a
  // draft. The equipment key leaves the row ids out: they change on every
  // save and can be null.
  const savedKey = JSON.stringify([
    background.name,
    background.description,
    background.gold,
    equipmentKey(background.equipment),
  ]);
  useEffect(() => {
    setName(background.name);
    setDescription(background.description ?? "");
    setGold(String(background.gold));
    setEquipment(toEquipmentDrafts(background.equipment));
  }, [savedKey]);

  async function handleSave() {
    const trimmed = name.trim();
    if (!trimmed) {
      setError("Name is required.");
      return;
    }
    if (trimmed.length > 120) {
      setError("Name must be at most 120 characters.");
      return;
    }
    const goldValue = Number(gold);
    if (gold.trim() === "" || !Number.isInteger(goldValue) || goldValue < 0) {
      setError("Gold must be a whole number of 0 or more.");
      return;
    }
    const equipmentError = validateEquipment(equipment);
    if (equipmentError) {
      setError(equipmentError);
      return;
    }
    setError(null);
    setSaving(true);
    try {
      // A PUT replaces the equipment: gold and the whole list always travel.
      await onSave({
        name: trimmed,
        description: description.trim() === "" ? null : description,
        gold: goldValue,
        equipment: toEquipmentRequest(equipment),
      });
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSaving(false);
    }
  }

  async function handleDelete() {
    if (!window.confirm(`Delete "${background.name}" and every part under it?`)) return;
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
          <h2 className="text-xl tracking-wide">{background.name}</h2>
          {readOnly && (
            <span className="border border-[#2A2A2A] px-2 py-0.5 text-xs tracking-wide text-gray-500">
              SRD background (read-only)
            </span>
          )}
        </div>
        {!readOnly && (
          <div className="flex gap-3">
            <button
              onClick={handleDelete}
              disabled={deleting}
              aria-label="Delete background"
              className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A] hover:text-red-400 disabled:cursor-not-allowed disabled:opacity-40"
            >
              Delete
            </button>
            <button onClick={() => setShowCreateModal(true)} className={BUTTON}>
              + Add Feature
            </button>
          </div>
        )}
      </div>

      <div className="mb-6 flex max-w-2xl flex-col gap-3">
        <label className="text-xs tracking-wide text-gray-500">
          Name
          <input
            type="text"
            aria-label="Background name"
            disabled={readOnly}
            value={name}
            onChange={(e) => setName(e.target.value)}
            className={INPUT}
          />
        </label>
        <label className="text-xs tracking-wide text-gray-500">
          Description
          <textarea
            aria-label="Background description"
            disabled={readOnly}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            rows={3}
            className={INPUT}
          />
        </label>
        <label className="text-xs tracking-wide text-gray-500">
          Gold (gold pieces)
          <input
            type="number"
            min={0}
            aria-label="Gold"
            disabled={readOnly}
            value={gold}
            onChange={(e) => setGold(e.target.value)}
            className={`${INPUT} w-32`}
          />
        </label>
        <div className="text-xs tracking-wide text-gray-500">
          Starting equipment
          <div className="mt-1">
            <BackgroundEquipmentEditor
              rows={equipment}
              items={items}
              itemsError={itemsError}
              onChange={setEquipment}
              readOnly={readOnly}
            />
          </div>
        </div>
        {!readOnly && (
          <div>
            <button onClick={handleSave} disabled={saving} className={BUTTON}>
              {saving ? "Saving..." : "Save"}
            </button>
          </div>
        )}
      </div>

      {error && <p className="mb-4 text-xs text-red-500">{error}</p>}

      <h3 className="mb-2 text-sm tracking-wide text-[#EDEDED]">Parts</h3>
      <FeatureTree
        features={background.features}
        readOnly={readOnly}
        api={api}
        skillDefinitions={skillDefinitions}
        spells={spells}
        referenceError={referenceError}
        levelless
      />

      {showCreateModal && (
        <FeatureFormModal
          skills={skillDefinitions}
          proficiencyLabels={proficiencyLabels}
          allowedKinds={["GRANTED", "CHOICE"]}
          levelless
          onClose={() => setShowCreateModal(false)}
          onSubmit={(dto) => api.createFeature(dto)}
        />
      )}
    </div>
  );
}
