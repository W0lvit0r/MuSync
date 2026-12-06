import { useEffect, useState } from "react";
import {
  CASTER_PROGRESSION_LABELS,
  CASTER_PROGRESSIONS,
  CasterProgression,
  ClassDTO,
  HIT_DICE,
  HitDie,
  MAIN_ABILITIES,
  MainAbility,
  UpdateClassRequestDTO,
} from "@/types/ClassesTypes";
import { buildUpdateClassPayload, ClassRulesDraft } from "./classDetailUtils";

export interface ClassRulesEditorProps {
  cls: ClassDTO;
  onSave: (dto: UpdateClassRequestDTO) => Promise<void>;
}

function draftFrom(cls: ClassDTO): ClassRulesDraft {
  return {
    casterProgression: cls.casterProgression,
    hitDie: cls.hitDie,
    mainAbilities: cls.mainAbilities,
    savingThrowProficiencies: cls.savingThrowProficiencies,
    spellcastingAbility: cls.spellcastingAbility,
  };
}

const SELECT_CLASS =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none";

// Hit die, main/saving-throw abilities, spellcasting ability and caster progression of a homebrew class.
// "touched" tracks whether the DM changed anything -- see
// buildUpdateClassPayload for why an untouched save sends only the name.
export default function ClassRulesEditor({ cls, onSave }: ClassRulesEditorProps) {
  const [draft, setDraft] = useState<ClassRulesDraft>(() => draftFrom(cls));
  const [touched, setTouched] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setDraft(draftFrom(cls));
    setTouched(false);
    setError(null);
  }, [cls.id]);

  function change(patch: Partial<ClassRulesDraft>) {
    setDraft((prev) => ({ ...prev, ...patch }));
    setTouched(true);
  }

  function toggleAbility(ability: MainAbility) {
    const selected = draft.mainAbilities.includes(ability)
      ? draft.mainAbilities.filter((a) => a !== ability)
      : [...draft.mainAbilities, ability];
    // Canonical STR..CHA order, independent of click order.
    change({ mainAbilities: MAIN_ABILITIES.filter((a) => selected.includes(a)) });
  }

  function toggleSave(ability: MainAbility) {
    const selected = draft.savingThrowProficiencies.includes(ability)
      ? draft.savingThrowProficiencies.filter((a) => a !== ability)
      : [...draft.savingThrowProficiencies, ability];
    change({ savingThrowProficiencies: MAIN_ABILITIES.filter((a) => selected.includes(a)) });
  }

  async function handleSave() {
    setError(null);
    setSaving(true);
    try {
      await onSave(buildUpdateClassPayload(cls.name, draft, touched));
      setTouched(false);
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="mb-4">
      <div className="flex flex-wrap items-center gap-3">
        <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
          Hit die
          <select
            value={draft.hitDie ?? ""}
            onChange={(e) => change({ hitDie: e.target.value as HitDie })}
            className={SELECT_CLASS}
          >
            {draft.hitDie === null && <option value="">—</option>}
            {HIT_DICE.map((d) => (
              <option key={d} value={d}>
                {d}
              </option>
            ))}
          </select>
        </label>

        <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
          Caster progression
          <select
            value={draft.casterProgression ?? "NONE"}
            onChange={(e) =>
              change({ casterProgression: e.target.value as CasterProgression })
            }
            className={SELECT_CLASS}
          >
            {CASTER_PROGRESSIONS.map((p) => (
              <option key={p} value={p}>
                {CASTER_PROGRESSION_LABELS[p]}
              </option>
            ))}
          </select>
        </label>
      </div>

      <fieldset className="mt-3 flex flex-wrap items-center gap-3">
        <legend className="mb-1 text-xs tracking-wide text-gray-500">Main abilities</legend>
        {MAIN_ABILITIES.map((ability) => (
          <label
            key={ability}
            className="flex items-center gap-1 text-xs tracking-wide text-gray-400"
          >
            <input
              type="checkbox"
              checked={draft.mainAbilities.includes(ability)}
              onChange={() => toggleAbility(ability)}
              className="accent-[#EDEDED]"
            />
            {ability}
          </label>
        ))}
      </fieldset>

      <fieldset className="mt-3 flex flex-wrap items-center gap-3">
        <legend className="mb-1 text-xs tracking-wide text-gray-500">Saving throws (max 2)</legend>
        {MAIN_ABILITIES.map((ability) => {
          const checked = draft.savingThrowProficiencies.includes(ability);
          return (
            <label
              key={ability}
              className="flex items-center gap-1 text-xs tracking-wide text-gray-400"
            >
              <input
                type="checkbox"
                checked={checked}
                disabled={!checked && draft.savingThrowProficiencies.length >= 2}
                onChange={() => toggleSave(ability)}
                className="accent-[#EDEDED]"
              />
              {ability}
            </label>
          );
        })}
      </fieldset>

      <label className="mt-3 flex items-center gap-2 text-xs tracking-wide text-gray-500">
        Spellcasting ability
        <select
          value={draft.spellcastingAbility ?? ""}
          onChange={(e) => change({ spellcastingAbility: e.target.value as MainAbility })}
          className={SELECT_CLASS}
        >
          {draft.spellcastingAbility === null && <option value="">—</option>}
          {MAIN_ABILITIES.map((a) => (
            <option key={a} value={a}>
              {a}
            </option>
          ))}
        </select>
      </label>

      <button
        onClick={handleSave}
        disabled={saving}
        className="mt-3 border border-[#2A2A2A] bg-[#151515] px-3 py-1 text-xs tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
      >
        {saving ? "Saving..." : "Save Rules"}
      </button>
      {error && <p className="mt-2 text-xs text-red-500">{error}</p>}
    </div>
  );
}
