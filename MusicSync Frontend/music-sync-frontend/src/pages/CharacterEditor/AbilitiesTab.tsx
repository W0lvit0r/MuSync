import type { CharacterDraft } from "@/types/CharacterEditorTypes";
import type { Ability } from "@/types/CharacterSheetTypes";
import { abilityModifier, formatModifier } from "@/pages/CharacterSheet/abilitiesSavingThrowsUtils";
import { ABILITIES, errorFor } from "./validateDraft";
import { EditorTabProps, FieldError, inputClass, invalidProps, LABEL_CLASS } from "./editorFields";

export const ABILITY_LABELS: Record<Ability, string> = {
  STR: "Strength",
  DEX: "Dexterity",
  CON: "Constitution",
  INT: "Intelligence",
  WIS: "Wisdom",
  CHA: "Charisma",
};

// Whole numbers only; anything unparsable counts as "no score".
function parseScore(value: string): number | null {
  const n = Number.parseInt(value, 10);
  return Number.isNaN(n) ? null : n;
}

export default function AbilitiesTab({ draft, errors, onChange }: EditorTabProps<Partial<CharacterDraft>>) {
  return (
    <div className="grid max-w-3xl grid-cols-2 gap-4 sm:grid-cols-3">
      {ABILITIES.map((ability) => {
        const id = `draft-ability-${ability}`;
        const score = draft.abilities?.[ability] ?? null;
        const error = errorFor(errors, `abilities.${ability}`);
        return (
          <div key={ability}>
            <label htmlFor={id} className={LABEL_CLASS}>
              {ABILITY_LABELS[ability]}
            </label>
            <div className="flex items-center gap-3">
              <input
                id={id}
                type="number"
                min={1}
                max={20}
                step={1}
                value={score ?? ""}
                onChange={(e) =>
                  onChange({ abilities: { ...draft.abilities, [ability]: parseScore(e.target.value) } })
                }
                className={inputClass(error)}
                {...invalidProps(id, error)}
              />
              <span data-testid={`modifier-${ability}`} className="mt-1 whitespace-nowrap text-sm text-gray-400">
                {score === null ? "—" : `${score} (${formatModifier(abilityModifier(score))})`}
              </span>
            </div>
            <FieldError id={id} error={error} />
          </div>
        );
      })}
    </div>
  );
}
