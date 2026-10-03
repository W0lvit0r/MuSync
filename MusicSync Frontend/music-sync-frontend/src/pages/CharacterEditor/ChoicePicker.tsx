import { useState } from "react";
import type { FeatureDTO } from "@/types/ClassesTypes";
import { proficiencyLabelsFor } from "@/pages/DmSpace/effectUtils";
import { proficiencyLabel } from "@/pages/CharacterSheet/specialProficienciesUtils";
import { errorFor } from "./validateDraft";
import { FieldError, type PickContext } from "./editorFields";
import { pickCount, pickOf, setAbilityPick, togglePick, type OpenChoice, type PickValue } from "./picks";
import { ABILITY_LABELS } from "./AbilitiesTab";
import FeatPicker from "./FeatPicker";
import SpellPicker, { isOneAbilitySpellcasting, SpellcastingAbilityLine } from "./SpellPicker";
import type { Ability } from "@/types/CharacterSheetTypes";

const ROW_CLASS = "flex items-start gap-2 text-sm text-[#EDEDED]";

// One pick block: an OPTIONS choice (radios for one pick, checkboxes for
// several), a PROFICIENCY choice (skills, or the values of a category), an
// ABILITY choice or a SPELLS choice (the spell picker).
// Every toggle hands the new picks to context.onChange. idPrefix keeps the
// ids and radio groups apart where one choice is shown more than once (the
// same feat taken twice).
export default function ChoicePicker({ choice, context, idPrefix = "pick" }: {
  choice: OpenChoice;
  context: PickContext;
  idPrefix?: string;
}) {
  const { feature, allowed } = choice;
  const [expanded, setExpanded] = useState(false);
  const entry = pickOf(context.picks, feature.id);
  // A FEAT choice is filled by a feat entry of the draft, not by picks.
  const isFeat = feature.selectionType === "FEAT";
  const picked = isFeat
    ? (context.feats.draft.feats ?? []).filter((feat) => feat?.choiceFeatureId === feature.id).length
    : pickCount(entry);
  const full = picked >= allowed;
  const single = allowed === 1;
  const error = errorFor(context.errors, `picks[${feature.id}]`);
  const errorId = `${idPrefix}-${feature.id}`;
  const inputType = single ? "radio" : "checkbox";

  const toggle = (value: PickValue) => context.onChange(togglePick(context.picks, choice, value));

  function row(key: string | number, label: string, checked: boolean, value: PickValue, description?: string) {
    return (
      <div key={key} className={ROW_CLASS}>
        <input
          id={`${errorId}-${key}`}
          type={inputType}
          name={single ? errorId : undefined}
          checked={checked}
          disabled={!checked && !single && full}
          onChange={() => toggle(value)}
          // A radio fires no change on the checked item (click or Space), so
          // a single-pick choice clears through click instead.
          onClick={single && checked ? () => toggle(value) : undefined}
          className="mt-1"
        />
        <div>
          <label htmlFor={`${errorId}-${key}`}>{label}</label>
          {description && <p className="whitespace-pre-wrap text-xs text-gray-400">{description}</p>}
        </div>
      </div>
    );
  }

  const options = (feature.options ?? []).filter((option) => option.kind === "OPTION");

  function body() {
    if (isFeat) return <FeatPicker choice={choice} pickContext={context} />;
    if ((feature.selectionType ?? "OPTIONS") === "OPTIONS") {
      return options.map((option) => (
        <div key={option.id}>
          {row(option.id, option.name, entry.optionIds.includes(option.id), { optionId: option.id }, option.description)}
          {entry.optionIds.includes(option.id) && nestedChoices(option)}
        </div>
      ));
    }
    if (feature.selectionType === "SPELLS") return <SpellPicker choice={choice} context={context} idPrefix={idPrefix} />;
    if (feature.selectionType === "ABILITY") return feature.allowRepeat ? abilityDropdowns() : abilityRows();
    if (feature.secondProficiencyCategory != null) return twoCategoryRows();
    if (feature.proficiencyCategory === "SKILL") return skillRows();
    return valueRows();
  }

  const abilityList = (): Ability[] => feature.abilities ?? [];

  // A repeat is allowed (+2 is one ability twice): one dropdown per pick.
  function abilityDropdowns() {
    return Array.from({ length: allowed }, (_, i) => {
      const id = `${errorId}-ability-${i}`;
      return (
        <div key={i} className={`${ROW_CLASS} items-center`}>
          <span aria-hidden="true">+1 to</span>
          <select
            id={id}
            aria-label={`+1 to (pick ${i + 1})`}
            value={entry.abilities[i] ?? ""}
            onChange={(e) =>
              context.onChange(setAbilityPick(context.picks, choice, i, (e.target.value || null) as Ability | null))
            }
            className="border border-[#2A2A2A] bg-transparent p-1"
          >
            <option value="">—</option>
            {abilityList().map((ability) => (
              <option key={ability} value={ability}>{ABILITY_LABELS[ability]}</option>
            ))}
          </select>
        </div>
      );
    });
  }

  function abilityRows() {
    return abilityList().map((ability) =>
      row(ability, ABILITY_LABELS[ability], entry.abilities.includes(ability), { ability }));
  }

  function nestedChoices(option: FeatureDTO) {
    const nested = (option.options ?? []).filter((n) => n.kind === "CHOICE");
    if (nested.length === 0) return null;
    // A nested choice that is not open has no pick block: a feat's one-ability
    // spellcasting choice shows its ability, any other shows nothing.
    const shown = nested.flatMap((n) => {
      const open = context.open.find((c) => c.feature.id === n.id);
      if (open) return [<ChoicePicker key={n.id} choice={open} context={context} idPrefix={idPrefix} />];
      return choice.source.tab === "FEATS" && isOneAbilitySpellcasting(n) && (n.abilities ?? []).length === 1
        ? [<SpellcastingAbilityLine key={n.id} feature={n} />]
        : [];
    });
    if (shown.length === 0) return null;
    return <div className="ml-6 mt-1 space-y-2">{shown}</div>;
  }

  function skillRows() {
    const allowedIds = feature.allowedSkillIds ?? [];
    let skills = context.skills.filter((skill) => allowedIds.length === 0 || allowedIds.includes(skill.id));
    if (feature.proficiencyLevel === "EXPERTISE" && feature.requiresProficiency) {
      const proficient = context.proficient(feature.id);
      skills = skills.filter((skill) => proficient.has(skill.id) || entry.skillIds.includes(skill.id));
      if (skills.length === 0) return <p className="text-xs text-gray-500">No proficient skill to pick yet.</p>;
    }
    return skills.map((skill) => row(skill.id, skill.name, entry.skillIds.includes(skill.id), { skillId: skill.id }));
  }

  function valueRows() {
    const category = feature.proficiencyCategory;
    const labelMap = category ? proficiencyLabelsFor(context.labels, category) : undefined;
    const allowedValues = feature.allowedValues ?? [];
    const values = allowedValues.length > 0 ? allowedValues : Object.keys(labelMap ?? {});
    if (values.length === 0) {
      return context.labels === null ? <p className="text-xs text-gray-500">Loading…</p> : null;
    }
    return values
      .map((value) => ({ value, label: proficiencyLabel(value, labelMap) }))
      .sort((a, b) => a.label.localeCompare(b.label))
      .map(({ value, label }) => row(value, label, entry.values.includes(value), { value }));
  }

  // B2b F9 (Skilled): one group of the skills (when either category is SKILL),
  // then the values of each non-SKILL category; no allowed list (P4).
  function twoCategoryRows() {
    const categories = [feature.proficiencyCategory, feature.secondProficiencyCategory];
    const skills = categories.includes("SKILL")
      ? context.skills.map((skill) => row(skill.id, skill.name, entry.skillIds.includes(skill.id), { skillId: skill.id }))
      : [];
    const values = categories.flatMap((category) => {
      if (category == null || category === "SKILL") return [];
      const labelMap = proficiencyLabelsFor(context.labels, category);
      return Object.keys(labelMap ?? {})
        .map((value) => ({ value, label: proficiencyLabel(value, labelMap) }))
        .sort((a, b) => a.label.localeCompare(b.label))
        .map(({ value, label }) => row(`${category}-${value}`, label, entry.values.includes(value), { value }));
    });
    const loading = context.labels === null && categories.some((c) => c != null && c !== "SKILL");
    return (
      <>
        {skills}
        {values}
        {loading && <p className="text-xs text-gray-500">Loading…</p>}
      </>
    );
  }

  return (
    <fieldset className="border border-[#2A2A2A] p-2" aria-describedby={error ? `${errorId}-error` : undefined}>
      <legend className="px-1 text-sm text-[#EDEDED]">{feature.name}</legend>
      <div className="flex flex-wrap items-center gap-2 text-xs text-gray-500">
        <span>
          {isFeat ? `(${picked}/${allowed})` : `pick ${allowed} (${picked}/${allowed})`}
        </span>
        {feature.description && (
          <button
            type="button"
            aria-expanded={expanded}
            onClick={() => setExpanded((prev) => !prev)}
            className="hover:text-white"
          >
            Description
          </button>
        )}
      </div>
      {expanded && <p className="mt-1 whitespace-pre-wrap text-xs text-gray-400">{feature.description}</p>}
      <FieldError id={errorId} error={error} />
      <div className="mt-2 space-y-1">{body()}</div>
    </fieldset>
  );
}
