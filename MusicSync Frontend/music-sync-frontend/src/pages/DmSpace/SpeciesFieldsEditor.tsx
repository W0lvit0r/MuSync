import { Ability, SizeEnum } from "@/types/CharacterSheetTypes";
import { ABILITIES, CREATURE_TYPES, CreatureType, SIZES } from "@/types/SpeciesTypes";

export interface SpeciesFieldsValue {
  sizes: SizeEnum[];
  creatureType: CreatureType | null;
  spellcastingAbilities: Ability[];
  description: string;
}

export interface SpeciesFieldsEditorProps {
  value: SpeciesFieldsValue;
  onChange: (value: SpeciesFieldsValue) => void;
  disabled?: boolean;
}

// Toggles an item, keeping the canonical order of `all`.
function toggle<T>(all: T[], selected: T[], item: T): T[] {
  const next = selected.includes(item) ? selected.filter((s) => s !== item) : [...selected, item];
  return all.filter((a) => next.includes(a));
}

const CHECKBOX_ROW = "flex flex-wrap gap-3 text-xs text-gray-400";

// A species' own fields (D6). An empty size set means "no size rule" (A7);
// an empty ability set means the species grants no spellcasting ability.
export default function SpeciesFieldsEditor({ value, onChange, disabled = false }: SpeciesFieldsEditorProps) {
  return (
    <div className="flex flex-col gap-3">
      <fieldset disabled={disabled}>
        <legend className="mb-1 text-xs tracking-wide text-gray-500">Sizes</legend>
        <div className={CHECKBOX_ROW}>
          {SIZES.map((size) => (
            <label key={size} className="flex items-center gap-1">
              <input
                type="checkbox"
                aria-label={size}
                checked={value.sizes.includes(size)}
                onChange={() => onChange({ ...value, sizes: toggle(SIZES, value.sizes, size) })}
              />
              {size}
            </label>
          ))}
        </div>
      </fieldset>

      <label className="text-xs tracking-wide text-gray-500">
        Creature type
        <select
          aria-label="Creature type"
          disabled={disabled}
          value={value.creatureType ?? ""}
          onChange={(e) =>
            onChange({ ...value, creatureType: e.target.value === "" ? null : (e.target.value as CreatureType) })
          }
          className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
        >
          <option value="">—</option>
          {CREATURE_TYPES.map((type) => (
            <option key={type} value={type}>
              {type}
            </option>
          ))}
        </select>
      </label>

      <fieldset disabled={disabled}>
        <legend className="mb-1 text-xs tracking-wide text-gray-500">
          Spellcasting abilities (the highest is chosen when a character is linked)
        </legend>
        <div className={CHECKBOX_ROW}>
          {ABILITIES.map((ability) => (
            <label key={ability} className="flex items-center gap-1">
              <input
                type="checkbox"
                aria-label={ability}
                checked={value.spellcastingAbilities.includes(ability)}
                onChange={() =>
                  onChange({
                    ...value,
                    spellcastingAbilities: toggle(ABILITIES, value.spellcastingAbilities, ability),
                  })
                }
              />
              {ability}
            </label>
          ))}
        </div>
      </fieldset>

      <label className="text-xs tracking-wide text-gray-500">
        Description
        <textarea
          aria-label="Description"
          disabled={disabled}
          value={value.description}
          onChange={(e) => onChange({ ...value, description: e.target.value })}
          rows={3}
          className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
        />
      </label>
    </div>
  );
}
