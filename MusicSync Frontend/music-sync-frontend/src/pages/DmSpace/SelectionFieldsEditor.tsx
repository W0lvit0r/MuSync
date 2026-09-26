import {
  ABILITY_PURPOSES,
  ABILITY_PURPOSE_LABELS,
  AbilityPurpose,
  MAIN_ABILITIES,
  SELECTION_TYPES,
  SELECTION_TYPE_LABELS,
  SelectionType,
} from "@/types/ClassesTypes";
import {
  PROFICIENCY_CATEGORIES,
  PROFICIENCY_CATEGORY_LABELS,
  ProficiencyCategory,
  SelectionClassOption,
  toggleInOrder,
} from "@/types/FeatsTypes";
import { SelectionFieldsValue } from "./selectionFields";

export interface SelectionFieldsEditorProps {
  value: SelectionFieldsValue;
  onChange: (value: SelectionFieldsValue) => void;
  // D7: the type is fixed once the Selection exists.
  typeLocked: boolean;
  classes: SelectionClassOption[];
  // E1 ruling: the backend 400s "spellClassId is only supported on feats for
  // now", so the SPELLS class picker only renders for a feat's Selection. A
  // non-feat SPELLS Selection (once one exists) still gets the spell-level
  // input, just not the class picker.
  featMode: boolean;
}

const FIELD = "mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none";

export default function SelectionFieldsEditor({
  value,
  onChange,
  typeLocked,
  classes,
  featMode,
}: SelectionFieldsEditorProps) {
  const missingClass = value.spellClassId !== null && !classes.some((c) => c.id === value.spellClassId);

  return (
    <div className="flex flex-col gap-3">
      {typeLocked ? (
        <div className="text-xs tracking-wide text-gray-500">
          Selection type
          <p className="mt-1 text-sm text-[#EDEDED]">{SELECTION_TYPE_LABELS[value.selectionType]}</p>
        </div>
      ) : (
        <label className="text-xs tracking-wide text-gray-500">
          Selection type
          <select
            aria-label="Selection type"
            value={value.selectionType}
            onChange={(e) => onChange({ ...value, selectionType: e.target.value as SelectionType })}
            className={FIELD}
          >
            {SELECTION_TYPES.map((t) => (
              <option key={t} value={t}>
                {SELECTION_TYPE_LABELS[t]}
              </option>
            ))}
          </select>
        </label>
      )}

      {value.selectionType === "ABILITY" && (
        <>
          <div className="text-xs tracking-wide text-gray-500">
            Allowed abilities
            <div className="mt-1 flex flex-wrap gap-2">
              {MAIN_ABILITIES.map((ability) => {
                const on = value.abilities.includes(ability);
                return (
                  <button
                    key={ability}
                    type="button"
                    aria-pressed={on}
                    onClick={() =>
                      onChange({ ...value, abilities: toggleInOrder(MAIN_ABILITIES, value.abilities, ability) })
                    }
                    className={`border px-2 py-0.5 text-xs tracking-wide transition ${
                      on
                        ? "border-[#EDEDED] bg-[#1E1E1E] text-[#EDEDED]"
                        : "border-[#2A2A2A] bg-[#111111] text-gray-500 hover:text-[#EDEDED]"
                    }`}
                  >
                    {ability}
                  </button>
                );
              })}
            </div>
          </div>
          <label className="text-xs tracking-wide text-gray-500">
            Purpose
            <select
              aria-label="Purpose"
              value={value.abilityPurpose}
              onChange={(e) => onChange({ ...value, abilityPurpose: e.target.value as AbilityPurpose })}
              className={FIELD}
            >
              {ABILITY_PURPOSES.map((p) => (
                <option key={p} value={p}>
                  {ABILITY_PURPOSE_LABELS[p]}
                </option>
              ))}
            </select>
          </label>
          <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
            <input
              type="checkbox"
              checked={value.allowRepeat}
              onChange={(e) => onChange({ ...value, allowRepeat: e.target.checked })}
            />
            Allow the same ability twice
          </label>
        </>
      )}

      {value.selectionType === "SPELLS" && (
        <>
          <label className="text-xs tracking-wide text-gray-500">
            Spell level (0 = cantrip)
            <input
              type="number"
              min={0}
              max={9}
              aria-label="Spell level"
              value={value.spellLevel}
              onChange={(e) => onChange({ ...value, spellLevel: Number(e.target.value) })}
              className={FIELD}
            />
          </label>
          {featMode && (
            <>
              <label className="text-xs tracking-wide text-gray-500">
                Class
                <select
                  aria-label="Spell class"
                  value={value.spellClassId ?? ""}
                  onChange={(e) =>
                    onChange({ ...value, spellClassId: e.target.value === "" ? null : Number(e.target.value) })
                  }
                  className={FIELD}
                >
                  <option value="">Any class</option>
                  {classes.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                  {missingClass && <option value={value.spellClassId!}>{`Class #${value.spellClassId}`}</option>}
                </select>
              </label>
              <p className="text-xs text-gray-500">
                With a class, a spell qualifies when it is on any of the campaign&apos;s spell lists linked to that
                class.
              </p>
            </>
          )}
        </>
      )}

      {value.selectionType === "PROFICIENCY" && (
        <label className="text-xs tracking-wide text-gray-500">
          Category
          <select
            aria-label="Category"
            value={value.proficiencyCategory ?? ""}
            onChange={(e) => onChange({ ...value, proficiencyCategory: e.target.value as ProficiencyCategory })}
            className={FIELD}
          >
            <option value="" disabled>
              Select a category
            </option>
            {PROFICIENCY_CATEGORIES.map((c) => (
              <option key={c} value={c}>
                {PROFICIENCY_CATEGORY_LABELS[c]}
              </option>
            ))}
          </select>
        </label>
      )}

      {value.selectionType === "FEAT" && <p className="text-xs text-gray-500">The player picks a feat.</p>}
    </div>
  );
}
