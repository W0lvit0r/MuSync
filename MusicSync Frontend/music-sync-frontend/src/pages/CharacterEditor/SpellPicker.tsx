import { useState } from "react";
import type { CatalogSpell } from "@/types/CharacterEditorTypes";
import type { FeatureDTO } from "@/types/ClassesTypes";
import { SPELL_SCHOOL_LABELS } from "@/types/SpellsTypes";
import type { PickContext } from "./editorFields";
import { isPickable, pickCount, pickOf, togglePick, type OpenChoice } from "./picks";
import { spellsById, spellsFor } from "./spells";
import { ABILITY_LABELS } from "./AbilitiesTab";

const ROW_CLASS = "flex items-start gap-2 text-sm text-[#EDEDED]";
const NOTE_CLASS = "text-xs text-gray-500";

// B3a: the line that stands in for a one-ability spellcasting choice. The
// server picks that ability itself, so the pick block shows nothing to pick.
export function isOneAbilitySpellcasting(feature: FeatureDTO): boolean {
  return feature.kind === "CHOICE" && feature.selectionType === "ABILITY"
    && feature.abilityPurpose === "SPELLCASTING" && (feature.abilities ?? []).length <= 1;
}

export function SpellcastingAbilityLine({ feature }: { feature: FeatureDTO }) {
  const abilities = feature.abilities ?? [];
  if (!isOneAbilitySpellcasting(feature) || abilities.length !== 1 || isPickable(feature)) return null;
  return <p className="text-sm text-[#EDEDED]">Spellcasting ability: {ABILITY_LABELS[abilities[0]]}</p>;
}

const LOAD_FAILED = "Could not load the spell list. Reload the page to pick or check spells.";

// The body of a SPELLS pick block: a search box and the spells that fit the
// choice (the picked ones first), as checkboxes, or radios for a single pick.
// A spell the member list does not hold stays visible as "Spell #id" so it
// can be unpicked. The field error is the pick block's own.
export default function SpellPicker({ choice, context, idPrefix = "pick" }: {
  choice: OpenChoice;
  context: PickContext;
  idPrefix?: string;
}) {
  const [search, setSearch] = useState("");
  const { feature, allowed } = choice;
  const entry = pickOf(context.picks, feature.id);
  const pickedIds = [...new Set(entry.spellIds)];
  // The spells that lead the list: the ones picked when the picker mounted or
  // the search text last changed. A toggle does not reorder the rows, so the
  // row under the cursor (arrow keys in a radio group) stays where it is.
  const [leadingIds, setLeadingIds] = useState<number[]>(pickedIds);
  const single = allowed === 1;
  const full = pickCount(entry) >= allowed;
  const groupId = `${idPrefix}-${feature.id}`;

  // The editor opens once the load has settled, so a null list here is a
  // failed load. The picked spells stay listed (as "Spell #id") to unpick.
  const unavailable = context.spells === null;
  const known = spellsById(context.spells) ?? new Map<number, CatalogSpell>();
  const fitting = context.spells === null ? [] : spellsFor(feature, context.spells);
  const fittingIds = new Set(fitting.map((spell) => spell.id));
  // A leading spell that was unpicked and does not fit goes; a picked spell
  // that is neither leading nor fitting (picked elsewhere) is listed last.
  const leading = leadingIds.filter((id) => pickedIds.includes(id) || fittingIds.has(id));
  const rows: { id: number; spell?: CatalogSpell }[] = [
    ...leading.map((id) => ({ id, spell: known.get(id) })),
    ...fitting.filter((spell) => !leading.includes(spell.id)).map((spell) => ({ id: spell.id, spell })),
    ...pickedIds.filter((id) => !leading.includes(id) && !fittingIds.has(id))
      .map((id) => ({ id, spell: known.get(id) })),
  ];
  if (unavailable && rows.length === 0) return <p className={NOTE_CLASS}>{LOAD_FAILED}</p>;
  if (rows.length === 0) return <p className={NOTE_CLASS}>No spell fits this choice.</p>;

  const needle = search.trim().toLowerCase();
  const shown = rows.filter(({ id, spell }) => (spell?.name ?? `Spell #${id}`).toLowerCase().includes(needle));
  const toggle = (spellId: number) => context.onChange(togglePick(context.picks, choice, { spellId }));

  return (
    <div className="space-y-1">
      {unavailable && <p className={NOTE_CLASS}>{LOAD_FAILED}</p>}
      <input
        type="search"
        aria-label="Search spells"
        placeholder="Search spells"
        value={search}
        onChange={(e) => {
          setSearch(e.target.value);
          setLeadingIds(pickedIds);
        }}
        className="w-full border border-[#2A2A2A] bg-transparent p-1 text-sm text-[#EDEDED]"
      />
      <div className="max-h-64 space-y-1 overflow-y-auto">
        {shown.map(({ id, spell }) => {
          const checked = pickedIds.includes(id);
          const inputId = `${groupId}-spell-${id}`;
          return (
            <div key={id} className={ROW_CLASS}>
              <input
                id={inputId}
                type={single ? "radio" : "checkbox"}
                name={single ? groupId : undefined}
                checked={checked}
                disabled={!checked && !single && full}
                onChange={() => toggle(id)}
                // A radio fires no change on the checked item, so a single
                // pick clears through click instead (as in ChoicePicker).
                onClick={single && checked ? () => toggle(id) : undefined}
                className="mt-1"
              />
              <label htmlFor={inputId}>{spell?.name ?? `Spell #${id}`}</label>
              {spell && <span className="text-xs text-gray-400">{SPELL_SCHOOL_LABELS[spell.school]}</span>}
              {spell?.ritual && <span className="text-xs text-gray-500">ritual</span>}
            </div>
          );
        })}
        {shown.length === 0 && <p className={NOTE_CLASS}>No spell matches.</p>}
      </div>
    </div>
  );
}
