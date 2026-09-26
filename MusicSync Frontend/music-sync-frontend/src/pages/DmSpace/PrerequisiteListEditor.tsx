import { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import { MAIN_ABILITIES } from "@/types/ClassesTypes";
import {
  FeatPrerequisiteDTO,
  FeatSummaryDTO,
  PREREQUISITE_TYPES,
  PREREQUISITE_TYPE_LABELS,
  PREREQUISITE_PROFICIENCY_CATEGORIES,
  PROFICIENCY_CATEGORY_LABELS,
  PrerequisiteType,
  ProficiencyCategory,
  toggleInOrder,
} from "@/types/FeatsTypes";
import { emptyPrerequisite, proficiencyChoices } from "./featPrerequisites";

export interface PrerequisiteListEditorProps {
  value: FeatPrerequisiteDTO[];
  onChange: (value: FeatPrerequisiteDTO[]) => void;
  // Candidates for a FEAT prerequisite: every other feat the campaign sees.
  feats: FeatSummaryDTO[];
  proficiencyLabels: ProficiencyLabelsDTO | null;
  disabled?: boolean;
}

const INPUT =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none disabled:opacity-40";

function numberOrNull(raw: string): number | null {
  return raw === "" ? null : Number(raw);
}

// Feats D9: an ordered list; all prerequisites must hold. Changing a row's
// type starts that row over.
export default function PrerequisiteListEditor({
  value,
  onChange,
  feats,
  proficiencyLabels,
  disabled = false,
}: PrerequisiteListEditorProps) {
  function update(index: number, next: FeatPrerequisiteDTO) {
    onChange(value.map((p, i) => (i === index ? next : p)));
  }

  function inputsFor(p: FeatPrerequisiteDTO, index: number) {
    const n = index + 1;
    switch (p.type) {
      case "MIN_LEVEL":
        return (
          <label>
            level at least
            <input
              type="number"
              min={1}
              max={20}
              aria-label={`Prerequisite ${n} level`}
              value={p.value ?? ""}
              onChange={(e) => update(index, { ...p, value: numberOrNull(e.target.value) })}
              className={`ml-1 w-16 ${INPUT}`}
            />
          </label>
        );
      case "MIN_ABILITY":
        return (
          <>
            {MAIN_ABILITIES.map((ability) => (
              <label key={ability} className="flex items-center gap-1">
                <input
                  type="checkbox"
                  aria-label={`Prerequisite ${n} ${ability}`}
                  checked={p.abilities.includes(ability)}
                  onChange={() => update(index, { ...p, abilities: toggleInOrder(MAIN_ABILITIES, p.abilities, ability) })}
                />
                {ability}
              </label>
            ))}
            <label>
              score at least
              <input
                type="number"
                min={1}
                max={30}
                aria-label={`Prerequisite ${n} score`}
                value={p.value ?? ""}
                onChange={(e) => update(index, { ...p, value: numberOrNull(e.target.value) })}
                className={`ml-1 w-16 ${INPUT}`}
              />
            </label>
          </>
        );
      case "SPELLCASTING":
        return <span>The character can cast spells.</span>;
      case "PROFICIENCY": {
        const category = p.proficiencyCategory ?? "ARMOR";
        const choices = proficiencyChoices(category, proficiencyLabels);
        const missing = p.proficiencyValue !== null && !choices.some((c) => c.value === p.proficiencyValue);
        return (
          <>
            <select
              aria-label={`Prerequisite ${n} category`}
              value={category}
              onChange={(e) =>
                update(index, { ...p, proficiencyCategory: e.target.value as ProficiencyCategory, proficiencyValue: null })
              }
              className={INPUT}
            >
              {/* Feat prerequisites keep ARMOR/WEAPON/TOOL; SKILL/LANGUAGE exist for Proficiency Selections */}
              {PREREQUISITE_PROFICIENCY_CATEGORIES.map((c) => (
                <option key={c} value={c}>
                  {PROFICIENCY_CATEGORY_LABELS[c]}
                </option>
              ))}
            </select>
            <select
              aria-label={`Prerequisite ${n} proficiency`}
              value={p.proficiencyValue ?? ""}
              onChange={(e) =>
                update(index, {
                  ...p,
                  proficiencyCategory: category,
                  proficiencyValue: e.target.value === "" ? null : e.target.value,
                })
              }
              className={INPUT}
            >
              <option value="">—</option>
              {choices.map((c) => (
                <option key={c.value} value={c.value}>
                  {c.label}
                </option>
              ))}
              {missing && <option value={p.proficiencyValue!}>{p.proficiencyValue}</option>}
            </select>
          </>
        );
      }
      case "FEAT": {
        const missing = p.requiredFeatId !== null && !feats.some((f) => f.id === p.requiredFeatId);
        return (
          <select
            aria-label={`Prerequisite ${n} feat`}
            value={p.requiredFeatId ?? ""}
            onChange={(e) =>
              update(index, { ...p, requiredFeatId: e.target.value === "" ? null : Number(e.target.value) })
            }
            className={INPUT}
          >
            <option value="">—</option>
            {feats.map((f) => (
              <option key={f.id} value={f.id}>
                {f.name}
              </option>
            ))}
            {missing && (
              <option value={p.requiredFeatId!}>{p.requiredFeatName ?? `Feat #${p.requiredFeatId}`}</option>
            )}
          </select>
        );
      }
      case "TEXT":
        return (
          <input
            type="text"
            aria-label={`Prerequisite ${n} text`}
            value={p.text ?? ""}
            onChange={(e) => update(index, { ...p, text: e.target.value })}
            className={`flex-1 ${INPUT}`}
          />
        );
    }
  }

  return (
    <fieldset disabled={disabled} className="flex flex-col gap-2">
      <legend className="mb-1 text-xs tracking-wide text-gray-500">Prerequisites (all must hold)</legend>
      {value.length === 0 && <p className="text-xs text-gray-500">No prerequisites.</p>}
      {value.map((p, index) => (
        <div key={index} className="flex flex-wrap items-center gap-2 text-xs text-gray-400">
          <select
            aria-label={`Prerequisite ${index + 1} type`}
            value={p.type}
            onChange={(e) => update(index, emptyPrerequisite(e.target.value as PrerequisiteType))}
            className={INPUT}
          >
            {PREREQUISITE_TYPES.map((t) => (
              <option key={t} value={t}>
                {PREREQUISITE_TYPE_LABELS[t]}
              </option>
            ))}
          </select>
          {inputsFor(p, index)}
          <button
            type="button"
            aria-label={`Remove prerequisite ${index + 1}`}
            onClick={() => onChange(value.filter((_, i) => i !== index))}
            className="text-gray-500 hover:text-red-400"
          >
            Remove
          </button>
        </div>
      ))}
      <button
        type="button"
        onClick={() => onChange([...value, emptyPrerequisite("MIN_LEVEL")])}
        className="self-start text-xs text-gray-400 hover:text-[#EDEDED]"
      >
        + Add prerequisite
      </button>
    </fieldset>
  );
}
