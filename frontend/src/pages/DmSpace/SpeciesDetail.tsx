import { useEffect, useState } from "react";
import type { SelectionClassOption } from "@/types/FeatsTypes";
import { SkillDefinitionDTO, SpellSummaryDTO } from "@/types/ClassesTypes";
import { SpeciesDTO, SpeciesRequestDTO, isReadOnlySpecies } from "@/types/SpeciesTypes";
import type { SpeciesTreeApi } from "@/hooks/useSpeciesData";
import { useProficiencyLabels } from "@/hooks/useProficiencyLabels";
import FeatureFormModal from "./FeatureFormModal";
import FeatureTree from "./FeatureTree";
import SpeciesFieldsEditor, { SpeciesFieldsValue } from "./SpeciesFieldsEditor";

export interface SpeciesDetailProps {
  species: SpeciesDTO;
  parentName: string | null;
  onSave: (dto: SpeciesRequestDTO) => Promise<void>;
  onDelete: () => Promise<void>;
  onSelectSubspecies: (speciesId: number) => void;
  api: SpeciesTreeApi;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  // The classes a SPELLS Selection can name.
  spellClasses?: SelectionClassOption[];
  referenceError: string | null;
}

function fieldsOf(species: SpeciesDTO): SpeciesFieldsValue {
  return {
    sizes: species.sizes,
    creatureType: species.creatureType,
    spellcastingAbilities: species.spellcastingAbilities,
    description: species.description ?? "",
  };
}

const BUTTON =
  "border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40";

export default function SpeciesDetail({
  species,
  parentName,
  onSave,
  onDelete,
  onSelectSubspecies,
  api,
  skillDefinitions,
  spells,
  spellClasses,
  referenceError,
}: SpeciesDetailProps) {
  const { labels: proficiencyLabels } = useProficiencyLabels();
  const readOnly = isReadOnlySpecies(species);
  const [name, setName] = useState(species.name);
  const [fields, setFields] = useState<SpeciesFieldsValue>(fieldsOf(species));
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [showCreateModal, setShowCreateModal] = useState(false);

  // Field values, not the species object itself: a feature-tree mutation
  // (replaceInTree) gives every species in the tree a new object identity
  // even when its own fields are untouched, and that must not clobber an
  // in-progress edit.
  useEffect(() => {
    setName(species.name);
    setFields(fieldsOf(species));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [
    species.name,
    species.description,
    species.creatureType,
    species.sizes.join(),
    species.spellcastingAbilities.join(),
  ]);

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
    setError(null);
    setSaving(true);
    try {
      // A5: a full replace, both lists always sent.
      await onSave({
        name: trimmed,
        parentId: species.parentId,
        description: fields.description.trim() === "" ? null : fields.description,
        sizes: fields.sizes,
        creatureType: fields.creatureType,
        spellcastingAbilities: fields.spellcastingAbilities,
      });
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSaving(false);
    }
  }

  async function handleDelete() {
    if (!window.confirm(`Delete "${species.name}" and every feature under it?`)) return;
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
        <div>
          <div className="flex items-center gap-3">
            <h2 className="text-xl tracking-wide">{species.name}</h2>
            {readOnly && (
              <span className="border border-[#2A2A2A] px-2 py-0.5 text-xs tracking-wide text-gray-500">
                SRD species (read-only)
              </span>
            )}
          </div>
          {parentName && <p className="mt-0.5 text-xs text-gray-500">Subspecies of {parentName}</p>}
        </div>
        {!readOnly && (
          <div className="flex gap-3">
            <button
              onClick={handleDelete}
              disabled={deleting}
              aria-label="Delete species"
              className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A] hover:text-red-400 disabled:cursor-not-allowed disabled:opacity-40"
            >
              Delete
            </button>
            {species.leaf && (
              <button onClick={() => setShowCreateModal(true)} className={BUTTON}>
                + Add Feature
              </button>
            )}
          </div>
        )}
      </div>

      <div className="mb-6 flex max-w-xl flex-col gap-3">
        <label className="text-xs tracking-wide text-gray-500">
          Name
          <input
            type="text"
            aria-label="Species name"
            disabled={readOnly}
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
        </label>
        {!species.leaf && (
          <p className="text-xs text-gray-500">
            A parent species grants nothing itself. Its fields are the starting values for new subspecies.
          </p>
        )}
        <SpeciesFieldsEditor value={fields} onChange={setFields} disabled={readOnly} />
        {!readOnly && (
          <div>
            <button onClick={handleSave} disabled={saving} className={BUTTON}>
              {saving ? "Saving..." : "Save"}
            </button>
          </div>
        )}
      </div>

      {error && <p className="mb-4 text-xs text-red-500">{error}</p>}

      {species.leaf ? (
        <FeatureTree
          features={species.features}
          readOnly={readOnly}
          api={api}
          skillDefinitions={skillDefinitions}
          spells={spells}
          referenceError={referenceError}
          levelLabel="Character level"
          spellClasses={spellClasses}
        />
      ) : (
        <div>
          <h3 className="mb-2 text-sm tracking-wide text-[#EDEDED]">Subspecies</h3>
          <div className="flex flex-col gap-1">
            {species.subspecies.map((sub) => (
              <button
                key={sub.id}
                onClick={() => onSelectSubspecies(sub.id)}
                className="w-fit text-left text-sm text-gray-400 transition hover:text-[#EDEDED]"
              >
                {sub.name}
              </button>
            ))}
          </div>
        </div>
      )}

      {showCreateModal && (
        <FeatureFormModal
          skills={skillDefinitions}
          proficiencyLabels={proficiencyLabels}
          spellClasses={spellClasses}
          allowedKinds={["GRANTED", "CHOICE"]}
          levelLabel="Character level"
          onClose={() => setShowCreateModal(false)}
          onSubmit={(dto) => api.createFeature(dto)}
        />
      )}
    </div>
  );
}
