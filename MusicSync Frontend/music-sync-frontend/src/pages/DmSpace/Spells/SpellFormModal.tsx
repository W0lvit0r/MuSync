import { ReactNode, useId, useState } from "react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import {
  AOE_SHAPES,
  AOE_SHAPE_LABELS,
  CASTING_TIMES,
  CASTING_TIME_LABELS,
  RANGE_TYPES,
  RANGE_TYPE_LABELS,
  SPELL_DURATION_UNITS,
  SPELL_DURATION_UNIT_LABELS,
  SPELL_LEVELS,
  SPELL_SCHOOLS,
  SPELL_SCHOOL_LABELS,
  SpellDTO,
  SpellRequestDTO,
  SpellUpcastRow,
} from "@/types/SpellsTypes";
import {
  EMPTY_SPELL_FORM,
  SpellFormMode,
  SpellFormState,
  buildSpellRequest,
  spellFormFromSpell,
  spellFormVisibility,
  validateSpellForm,
} from "./spellForm";
import UpcastTableEditor from "./UpcastTableEditor";
import { initialUpcastRows } from "./upcastUtils";

export interface SpellFormModalProps {
  mode: SpellFormMode;
  initial?: SpellDTO;
  onClose: () => void;
  onSubmit: (dto: SpellRequestDTO) => Promise<void>;
}

const TITLES: Record<SpellFormMode, string> = {
  create: "New Spell",
  edit: "Edit Spell",
  copy: "Copy as Homebrew",
};
const SUBMIT_LABELS: Record<SpellFormMode, string> = {
  create: "Create",
  edit: "Save",
  copy: "Create copy",
};

const labelClass = "text-xs tracking-wide text-gray-500";
const controlClass =
  "w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none";

function Field({ label, children }: { label: string; children: (id: string) => ReactNode }) {
  const id = useId();
  return (
    <div className="flex flex-col gap-1">
      <label htmlFor={id} className={labelClass}>
        {label}
      </label>
      {children(id)}
    </div>
  );
}

function NumberField({
  label,
  value,
  min,
  onChange,
}: {
  label: string;
  value: number;
  min: number;
  onChange: (value: number) => void;
}) {
  return (
    <Field label={label}>
      {(id) => (
        <input
          id={id}
          type="number"
          min={min}
          value={value}
          onChange={(e) => onChange(e.target.value === "" ? 0 : Number(e.target.value))}
          className={controlClass}
        />
      )}
    </Field>
  );
}

function SelectField<T extends string>({
  label,
  value,
  options,
  labels,
  onChange,
}: {
  label: string;
  value: T;
  options: T[];
  labels: Record<T, string>;
  onChange: (value: T) => void;
}) {
  return (
    <Field label={label}>
      {(id) => (
        <select
          id={id}
          value={value}
          onChange={(e) => onChange(e.target.value as T)}
          className={controlClass}
        >
          {options.map((option) => (
            <option key={option} value={option}>
              {labels[option]}
            </option>
          ))}
        </select>
      )}
    </Field>
  );
}

function CheckboxField({
  label,
  checked,
  onChange,
}: {
  label: string;
  checked: boolean;
  onChange: (checked: boolean) => void;
}) {
  return (
    <label className="flex items-center gap-2 text-xs tracking-wide text-gray-400">
      <input type="checkbox" checked={checked} onChange={(e) => onChange(e.target.checked)} />
      {label}
    </label>
  );
}

export default function SpellFormModal({ mode, initial, onClose, onSubmit }: SpellFormModalProps) {
  const [form, setForm] = useState<SpellFormState>(() =>
    initial ? spellFormFromSpell(initial, mode) : EMPTY_SPELL_FORM,
  );
  // Held separately from SpellFormState so it never flows through
  // buildSpellRequest (see upcastUtils.ts's initialUpcastRows and
  // SpellRequestDTO.upcastRows). null means "the spell's rows were not
  // loaded" -- render no editor and omit the key entirely on submit, rather
  // than sending [] and deleting the spell's stored upcast table.
  const [upcastRows, setUpcastRows] = useState<SpellUpcastRow[] | null>(() =>
    initialUpcastRows(mode, initial),
  );
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const visible = spellFormVisibility(form);

  function update<K extends keyof SpellFormState>(key: K, value: SpellFormState[K]) {
    setForm((prev) => ({ ...prev, [key]: value }));
  }

  async function handleSubmit() {
    const validationError = validateSpellForm(form);
    if (validationError) {
      setError(validationError);
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const request = buildSpellRequest(form);
      const payload: SpellRequestDTO = upcastRows === null ? request : { ...request, upcastRows };
      await onSubmit(payload);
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
        <h2 className="text-lg tracking-wide text-[#EDEDED]">{TITLES[mode]}</h2>
        <button onClick={onClose} className="text-gray-500 transition hover:text-[#EDEDED]">
          ✕
        </button>
      </div>

      <div className="mt-4 flex max-h-[65vh] flex-col gap-3 overflow-y-auto pr-1">
        <Field label="Name">
          {(id) => (
            <input
              id={id}
              type="text"
              value={form.name}
              onChange={(e) => update("name", e.target.value)}
              className={controlClass}
            />
          )}
        </Field>

        <div className="grid grid-cols-2 gap-3">
          <Field label="Level">
            {(id) => (
              <select
                id={id}
                value={form.level}
                onChange={(e) => update("level", Number(e.target.value))}
                className={controlClass}
              >
                {SPELL_LEVELS.map((level) => (
                  <option key={level} value={level}>
                    {level === 0 ? "Cantrip" : `Level ${level}`}
                  </option>
                ))}
              </select>
            )}
          </Field>
          <SelectField
            label="School"
            value={form.school}
            options={SPELL_SCHOOLS}
            labels={SPELL_SCHOOL_LABELS}
            onChange={(value) => update("school", value)}
          />
          <SelectField
            label="Casting time"
            value={form.castingTime}
            options={CASTING_TIMES}
            labels={CASTING_TIME_LABELS}
            onChange={(value) => update("castingTime", value)}
          />
          <NumberField
            label="Casting time amount"
            value={form.castingTimeAmount}
            min={1}
            onChange={(value) => update("castingTimeAmount", value)}
          />
          <SelectField
            label="Range"
            value={form.rangeType}
            options={RANGE_TYPES}
            labels={RANGE_TYPE_LABELS}
            onChange={(value) => update("rangeType", value)}
          />
          {visible.rangeFeet && (
            <NumberField
              label="Range (ft)"
              value={form.rangeFeet}
              min={0}
              onChange={(value) => update("rangeFeet", value)}
            />
          )}
          <SelectField
            label="Area shape"
            value={form.areaOfEffectShape}
            options={AOE_SHAPES}
            labels={AOE_SHAPE_LABELS}
            onChange={(value) => update("areaOfEffectShape", value)}
          />
          {visible.areaOfEffectSize && (
            <NumberField
              label="Area size (ft)"
              value={form.areaOfEffectSize}
              min={0}
              onChange={(value) => update("areaOfEffectSize", value)}
            />
          )}
          {visible.areaOfEffectSize2 && (
            <NumberField
              label="Line width (ft)"
              value={form.areaOfEffectSize2}
              min={0}
              onChange={(value) => update("areaOfEffectSize2", value)}
            />
          )}
        </div>

        <div className="flex flex-wrap gap-4">
          <CheckboxField
            label="Verbal (V)"
            checked={form.verbalComponent}
            onChange={(value) => update("verbalComponent", value)}
          />
          <CheckboxField
            label="Somatic (S)"
            checked={form.somaticComponent}
            onChange={(value) => update("somaticComponent", value)}
          />
          <CheckboxField
            label="Material (M)"
            checked={form.materialComponent}
            onChange={(value) => update("materialComponent", value)}
          />
        </div>
        {visible.materialDescription && (
          <Field label="Material description">
            {(id) => (
              <input
                id={id}
                type="text"
                value={form.materialDescription}
                onChange={(e) => update("materialDescription", e.target.value)}
                className={controlClass}
              />
            )}
          </Field>
        )}

        <div className="flex flex-wrap gap-4">
          <CheckboxField
            label="Concentration"
            checked={form.concentration}
            onChange={(value) => update("concentration", value)}
          />
          <CheckboxField
            label="Ritual"
            checked={form.ritual}
            onChange={(value) => update("ritual", value)}
          />
        </div>

        <div className="grid grid-cols-2 gap-3">
          <SelectField
            label="Duration unit"
            value={form.durationUnit}
            options={SPELL_DURATION_UNITS}
            labels={SPELL_DURATION_UNIT_LABELS}
            onChange={(value) => update("durationUnit", value)}
          />
          {visible.duration && (
            <NumberField
              label="Duration"
              value={form.duration}
              min={0}
              onChange={(value) => update("duration", value)}
            />
          )}
        </div>

        <Field label="Description">
          {(id) => (
            <textarea
              id={id}
              rows={5}
              value={form.description}
              onChange={(e) => update("description", e.target.value)}
              className={controlClass}
            />
          )}
        </Field>
        <Field label="At higher levels">
          {(id) => (
            <textarea
              id={id}
              rows={3}
              value={form.higherLevelDescription}
              onChange={(e) => update("higherLevelDescription", e.target.value)}
              className={controlClass}
            />
          )}
        </Field>

        {upcastRows !== null && (
          <UpcastTableEditor spellLevel={form.level} rows={upcastRows} onChange={setUpcastRows} />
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
          {submitting ? "Saving..." : SUBMIT_LABELS[mode]}
        </button>
      </div>
    </ModalShell>
  );
}
