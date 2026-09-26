import { useMemo, useState } from "react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import {
  ADJUSTABLE_VALUES,
  CONDITION_EFFECT_MODES,
  CONDITIONS,
  EFFECT_TYPES,
  EffectDTO,
  EffectRequestDTO,
  MAIN_ABILITIES,
  MODIFICATION_TARGET_TYPES,
  MODIFICATION_TYPES,
  REGAIN_AT_OPTIONS,
  SENSE_TYPES,
  SkillDefinitionDTO,
  SPEED_TYPES,
  SPELL_ACCESS_TYPE_LABELS,
  SPELL_ACCESS_TYPES,
  SpellSummaryDTO,
  VALUE_SOURCES,
} from "@/types/ClassesTypes";
import {
  defaultEffectFormState,
  effectToFormState,
  EffectFormState,
  formStateToRequest,
  validateEffectForm,
} from "./effectUtils";

export interface EffectFormModalProps {
  initial?: EffectDTO;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
  onClose: () => void;
  onSubmit: (dto: EffectRequestDTO) => Promise<void>;
}

const inputClass =
  "mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none";
const labelClass = "flex-1 text-xs tracking-wide text-gray-500";

interface EnumSelectProps<T extends string> {
  label: string;
  value: T;
  options: readonly T[];
  disabled?: boolean;
  // Display text per option; falls back to the raw enum value when absent
  // or when an option has no entry.
  labels?: Partial<Record<T, string>>;
  // Per-option hover tooltip (e.g. clarifying what a value means in context).
  optionTitle?: (value: T) => string | undefined;
  onChange: (value: T) => void;
}

function EnumSelect<T extends string>({
  label,
  value,
  options,
  disabled,
  labels,
  optionTitle,
  onChange,
}: EnumSelectProps<T>) {
  return (
    <label className={labelClass}>
      {label}
      <select
        value={value}
        disabled={disabled}
        onChange={(e) => onChange(e.target.value as T)}
        className={inputClass}
      >
        {options.map((option) => (
          <option key={option} value={option} title={optionTitle?.(option)}>
            {labels?.[option] ?? option}
          </option>
        ))}
      </select>
    </label>
  );
}

function spellOptionLabel(spell: SpellSummaryDTO): string {
  const homebrew = spell.campaignId !== null ? ", homebrew" : "";
  return `${spell.name} (level ${spell.level}${homebrew})`;
}

export default function EffectFormModal({
  initial,
  skillDefinitions,
  spells,
  referenceError,
  onClose,
  onSubmit,
}: EffectFormModalProps) {
  const [form, setForm] = useState<EffectFormState>(() =>
    initial ? effectToFormState(initial) : defaultEffectFormState(),
  );
  const [spellQuery, setSpellQuery] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  function update(fields: Partial<EffectFormState>) {
    setForm((prev) => ({ ...prev, ...fields }));
  }

  // GET /{campaignId}/spells already returns global + this campaign's
  // homebrew, so filtering the loaded list client-side is equivalent to
  // its `name` filter. The selected spell always stays in the list so the
  // <select> never silently shows a different value than the form holds.
  const visibleSpells = useMemo(() => {
    const query = spellQuery.trim().toLowerCase();
    return spells.filter(
      (s) => s.id === form.spellId || !query || s.name.toLowerCase().includes(query),
    );
  }, [spells, spellQuery, form.spellId]);

  async function handleSubmit() {
    const validationError = validateEffectForm(form);
    if (validationError) {
      setError(validationError);
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await onSubmit(formStateToRequest(form));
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
        <h2 className="text-lg tracking-wide text-[#EDEDED]">
          {initial ? "Edit Effect" : "New Effect"}
        </h2>
        <button
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          ✕
        </button>
      </div>

      {referenceError && (
        <p className="mt-2 text-xs text-yellow-500">{referenceError}</p>
      )}

      <div className="mt-4 flex max-h-[70vh] flex-col gap-3 overflow-y-auto">
        {/* The PUT route is typed by effectType, so an existing Effect can't change shape. */}
        <EnumSelect
          label="Effect type"
          value={form.effectType}
          options={EFFECT_TYPES}
          disabled={initial !== undefined}
          onChange={(effectType) => update({ effectType })}
        />

        {form.effectType === "MODIFICATION" && (
          <>
            <div className="flex gap-3">
              <EnumSelect
                label="Target type"
                value={form.targetType}
                options={MODIFICATION_TARGET_TYPES}
                onChange={(targetType) => update({ targetType })}
              />
              {form.targetType === "ADJUSTABLE_VALUE" && (
                <EnumSelect
                  label="Adjustable value"
                  value={form.adjustableValue}
                  options={ADJUSTABLE_VALUES}
                  onChange={(adjustableValue) => update({ adjustableValue })}
                />
              )}
              {form.targetType === "SKILL" && (
                <label className={labelClass}>
                  Skill
                  <select
                    value={form.skillDefinitionId ?? ""}
                    onChange={(e) =>
                      update({
                        skillDefinitionId:
                          e.target.value === "" ? null : Number(e.target.value),
                      })
                    }
                    className={inputClass}
                  >
                    <option value="">Select a skill…</option>
                    {skillDefinitions.map((skill) => (
                      <option key={skill.id} value={skill.id}>
                        {`${skill.name} (${skill.mainAbility})`}
                      </option>
                    ))}
                  </select>
                </label>
              )}
              {form.targetType === "SAVING_THROW" && (
                <EnumSelect
                  label="Saving throw ability"
                  value={form.savingThrowAbility}
                  options={MAIN_ABILITIES}
                  onChange={(savingThrowAbility) => update({ savingThrowAbility })}
                />
              )}
              {form.targetType === "SPEED" && (
                <EnumSelect
                  label="Speed type"
                  value={form.speedType}
                  options={SPEED_TYPES}
                  onChange={(speedType) => update({ speedType })}
                />
              )}
              {form.targetType === "SENSE" && (
                <EnumSelect
                  label="Sense type"
                  value={form.senseType}
                  options={SENSE_TYPES}
                  onChange={(senseType) => update({ senseType })}
                />
              )}
            </div>

            <div className="flex gap-3">
              <EnumSelect
                label="Modification type"
                value={form.type}
                options={MODIFICATION_TYPES}
                onChange={(type) => update({ type })}
              />
              <EnumSelect
                label="Value source"
                value={form.valueSource}
                options={VALUE_SOURCES}
                optionTitle={(source) =>
                  source === "LEVEL"
                    ? "the owning root's level — class level for class features, total level otherwise"
                    : undefined
                }
                onChange={(valueSource) => update({ valueSource })}
              />
            </div>

            {form.valueSource === "FLAT" && (
              <label className={labelClass}>
                Flat value
                <input
                  type="number"
                  value={form.flatValue}
                  onChange={(e) => update({ flatValue: Number(e.target.value) })}
                  className={inputClass}
                />
              </label>
            )}
            {form.valueSource === "ABILITY_MODIFIER" && (
              <EnumSelect
                label="Source ability"
                value={form.sourceAbility}
                options={MAIN_ABILITIES}
                onChange={(sourceAbility) => update({ sourceAbility })}
              />
            )}

            <label className={labelClass}>
              Label
              <input
                type="text"
                value={form.label}
                placeholder="Shown on the character sheet, e.g. Unarmored Defense (DEX)"
                onChange={(e) => update({ label: e.target.value })}
                className={inputClass}
              />
            </label>
          </>
        )}

        {form.effectType === "CONDITION" && (
          <div className="flex gap-3">
            <EnumSelect
              label="Condition"
              value={form.condition}
              options={CONDITIONS}
              onChange={(condition) => update({ condition })}
            />
            <EnumSelect
              label="Mode"
              value={form.mode}
              options={CONDITION_EFFECT_MODES}
              onChange={(mode) => update({ mode })}
            />
          </div>
        )}

        {form.effectType === "SPELL" && (
          <>
            <label className={labelClass}>
              Search spells
              <input
                type="search"
                value={spellQuery}
                onChange={(e) => setSpellQuery(e.target.value)}
                className={inputClass}
              />
            </label>
            <label className={labelClass}>
              Spell
              <select
                value={form.spellId ?? ""}
                onChange={(e) =>
                  update({
                    spellId: e.target.value === "" ? null : Number(e.target.value),
                  })
                }
                className={inputClass}
              >
                <option value="">
                  {visibleSpells.length === 0 ? "No matching spells" : "Select a spell…"}
                </option>
                {visibleSpells.map((spell) => (
                  <option key={spell.id} value={spell.id}>
                    {spellOptionLabel(spell)}
                  </option>
                ))}
              </select>
            </label>

            <EnumSelect
              label="Access type"
              value={form.accessType}
              options={SPELL_ACCESS_TYPES}
              labels={SPELL_ACCESS_TYPE_LABELS}
              onChange={(accessType) => update({ accessType })}
            />
            {form.accessType === "LIMITED" && (
              <div className="flex gap-3">
                <label className={labelClass}>
                  Max uses
                  <input
                    type="number"
                    min={1}
                    value={form.maxUses}
                    onChange={(e) => update({ maxUses: Number(e.target.value) })}
                    className={inputClass}
                  />
                </label>
                <EnumSelect
                  label="Regains at"
                  value={form.regainAt}
                  options={REGAIN_AT_OPTIONS}
                  onChange={(regainAt) => update({ regainAt })}
                />
                <label className={labelClass}>
                  Use cost
                  <input
                    type="number"
                    min={1}
                    value={form.useCost}
                    onChange={(e) => update({ useCost: Number(e.target.value) })}
                    className={inputClass}
                  />
                </label>
              </div>
            )}
          </>
        )}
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
          {submitting ? "Saving..." : "Save"}
        </button>
      </div>
    </ModalShell>
  );
}
