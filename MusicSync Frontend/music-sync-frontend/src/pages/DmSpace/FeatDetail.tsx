import { useEffect, useMemo, useState } from "react";
import { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import { SkillDefinitionDTO, SpellSummaryDTO } from "@/types/ClassesTypes";
import {
  FeatDTO,
  FeatPrerequisiteDTO,
  FeatRequestDTO,
  FeatSummaryDTO,
  FeatTreeContext,
  SelectionClassOption,
  isReadOnlyFeat,
} from "@/types/FeatsTypes";
import type { FeatTreeApi } from "@/hooks/useFeatsData";
import FeatureFormModal from "./FeatureFormModal";
import FeatureTree from "./FeatureTree";
import PrerequisiteListEditor from "./PrerequisiteListEditor";
import { toPrerequisiteRequest, validatePrerequisites } from "./featPrerequisites";

export interface FeatDetailProps {
  feat: FeatDTO;
  // Every other feat the campaign sees: the FEAT prerequisite's choices.
  otherFeats: FeatSummaryDTO[];
  onSave: (dto: FeatRequestDTO) => Promise<void>;
  onDelete: () => Promise<void>;
  api: FeatTreeApi;
  classes: SelectionClassOption[];
  proficiencyLabels: ProficiencyLabelsDTO | null;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
}

const BUTTON =
  "border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40";
const INPUT =
  "mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none";

export default function FeatDetail({
  feat,
  otherFeats,
  onSave,
  onDelete,
  api,
  classes,
  proficiencyLabels,
  skillDefinitions,
  spells,
  referenceError,
}: FeatDetailProps) {
  const readOnly = isReadOnlyFeat(feat);
  const [name, setName] = useState(feat.name);
  const [description, setDescription] = useState(feat.description ?? "");
  const [repeatable, setRepeatable] = useState(feat.repeatable);
  const [prerequisites, setPrerequisites] = useState<FeatPrerequisiteDTO[]>(feat.prerequisites);
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [showCreateModal, setShowCreateModal] = useState(false);
  const featMode = useMemo<FeatTreeContext>(() => ({ classes }), [classes]);

  // Keyed on the saved field values, not the object: a feature-tree mutation
  // replaces the FeatDTO without touching these and must not clobber a draft
  // (the species fix-wave lesson).
  const savedKey = JSON.stringify([feat.name, feat.description, feat.repeatable, feat.prerequisites]);
  useEffect(() => {
    setName(feat.name);
    setDescription(feat.description ?? "");
    setRepeatable(feat.repeatable);
    setPrerequisites(feat.prerequisites);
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
    const prerequisiteError = validatePrerequisites(prerequisites);
    if (prerequisiteError) {
      setError(prerequisiteError);
      return;
    }
    setError(null);
    setSaving(true);
    try {
      // D22: the PUT always carries the whole prerequisite list.
      await onSave({
        name: trimmed,
        description: description.trim() === "" ? null : description,
        repeatable,
        prerequisites: prerequisites.map(toPrerequisiteRequest),
      });
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSaving(false);
    }
  }

  async function handleDelete() {
    if (!window.confirm(`Delete "${feat.name}" and every part under it?`)) return;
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
          <h2 className="text-xl tracking-wide">{feat.name}</h2>
          {readOnly && (
            <span className="border border-[#2A2A2A] px-2 py-0.5 text-xs tracking-wide text-gray-500">
              SRD feat (read-only)
            </span>
          )}
        </div>
        {!readOnly && (
          <div className="flex gap-3">
            <button
              onClick={handleDelete}
              disabled={deleting}
              aria-label="Delete feat"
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
            aria-label="Feat name"
            disabled={readOnly}
            value={name}
            onChange={(e) => setName(e.target.value)}
            className={INPUT}
          />
        </label>
        <label className="text-xs tracking-wide text-gray-500">
          Description
          <textarea
            aria-label="Feat description"
            disabled={readOnly}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            rows={3}
            className={INPUT}
          />
        </label>
        <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
          <input
            type="checkbox"
            aria-label="Repeatable"
            disabled={readOnly}
            checked={repeatable}
            onChange={(e) => setRepeatable(e.target.checked)}
          />
          Repeatable (a character can take it more than once)
        </label>
        <PrerequisiteListEditor
          value={prerequisites}
          onChange={setPrerequisites}
          feats={otherFeats}
          proficiencyLabels={proficiencyLabels}
          disabled={readOnly}
        />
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
        features={feat.features}
        readOnly={readOnly}
        api={api}
        skillDefinitions={skillDefinitions}
        spells={spells}
        referenceError={referenceError}
        featMode={featMode}
      />

      {showCreateModal && (
        <FeatureFormModal
          skills={skillDefinitions}
          proficiencyLabels={proficiencyLabels}
          allowedKinds={["GRANTED", "CHOICE"]}
          featMode={featMode}
          onClose={() => setShowCreateModal(false)}
          onSubmit={(dto) => api.createFeature(dto)}
        />
      )}
    </div>
  );
}
