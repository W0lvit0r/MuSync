import { useState } from "react";
import type { CatalogSpell, DraftFieldError } from "@/types/CharacterEditorTypes";
import { SPELL_SCHOOL_LABELS, SPELL_SCHOOLS } from "@/types/SpellsTypes";
import type { SpellDetail, SpellDetails } from "@/hooks/useSpellDetail";
import { FieldError, inputClass } from "./editorFields";
import { errorFor } from "./validateDraft";
import {
  abilityLabel, addProblem, availableSpells, spellCounts, storedWarning, type SpellBlock,
} from "./classSpells";
import {
  formatAreaOfEffect, formatCastingTime, formatComponents, formatDuration, formatRange,
} from "@/pages/DmSpace/Spells/spellFormat";

const BUTTON_CLASS =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]";
const TAG_CLASS = "text-xs text-gray-500";
const WARNING_CLASS = "text-xs text-amber-400";

// A spell of a list: the member list's entry, or only its id when the list
// does not hold it ("Spell #id").
interface Item {
  id: number;
  spell?: CatalogSpell;
}

const nameOf = ({ id, spell }: Item) => spell?.name ?? `Spell #${id}`;

function byLevelThenName(a: Item, b: Item): number {
  // A spell the list does not know goes last.
  const level = (a.spell?.level ?? 99) - (b.spell?.level ?? 99);
  return level !== 0 ? level : nameOf(a).localeCompare(nameOf(b)) || a.id - b.id;
}

function groupByLevel(items: Item[]): { level: number | null; items: Item[] }[] {
  const groups: { level: number | null; items: Item[] }[] = [];
  for (const item of items) {
    const level = item.spell?.level ?? null;
    const last = groups[groups.length - 1];
    if (last && last.level === level) last.items.push(item);
    else groups.push({ level, items: [item] });
  }
  return groups;
}

const levelHeading = (level: number | null) =>
  level === null ? "Unknown spells" : level === 0 ? "Cantrips" : `Level ${level}`;

// B3b (T9, T14): one casting class entry's spell choice -- the numbers, the
// chosen spells and the class list to add from. It decides nothing itself:
// whether a spell can be added is classSpells.addProblem's answer, a tag on a
// stored spell is storedWarning's. Only Add and Remove change the list.
export default function ClassSpellBlock({
  block, blocks, spells, spellMap, chosenElsewhere, level, errors, details, onChange,
}: {
  block: SpellBlock;
  // Every block of the draft: another entry may already have the spell.
  blocks: SpellBlock[];
  // The member spell list; null when it could not be loaded.
  spells: CatalogSpell[] | null;
  // The same list by id (built once by the tab); null with it.
  spellMap: Map<number, CatalogSpell> | null;
  chosenElsewhere: Record<number, string>;
  // The entry's class level.
  level: number;
  errors: DraftFieldError[];
  details: SpellDetails;
  onChange: (spellIds: number[]) => void;
}) {
  const [name, setName] = useState("");
  const [levelFilter, setLevelFilter] = useState("");
  const [school, setSchool] = useState("");
  const [open, setOpen] = useState<Set<number>>(new Set());

  const known = spellMap;
  const chosenIds = [...new Set(block.chosen)];
  const chosenItems: Item[] = chosenIds.map((id) => ({ id, spell: known?.get(id) })).sort(byLevelThenName);

  // What the block can choose from (classSpells.availableSpells: the class
  // list up to the castable level plus the stored spells), without what is
  // chosen.
  const offered: Item[] = (spells === null ? [] : availableSpells(block, spells))
    .filter((spell) => !chosenIds.includes(spell.id))
    .map((spell) => ({ id: spell.id, spell }));
  const offeredLevels = [...new Set(offered.map(({ spell }) => spell?.level ?? 0))].sort((a, b) => a - b);
  // A filter on a level with nothing left to offer (its last spell was just
  // added) is no filter, and the select says "All levels".
  const activeLevel = offeredLevels.some((l) => String(l) === levelFilter) ? levelFilter : "";
  const needle = name.trim().toLowerCase();
  const shown = offered.filter(({ spell }) => spell !== undefined
    && spell.name.toLowerCase().includes(needle)
    && (activeLevel === "" || spell.level === Number(activeLevel))
    && (school === "" || spell.school === school));

  const counts = known ? spellCounts(block, known) : { cantrips: 0, spells: 0 };
  const over = (block.maxCantrips != null && counts.cantrips > block.maxCantrips)
    || (block.maxSpells != null && counts.spells > block.maxSpells);
  const headerErrors = errors.filter((e) => e.field === `classes[${block.index}].spells`);

  function toggle(spellId: number) {
    const next = new Set(open);
    if (next.has(spellId)) {
      next.delete(spellId);
    } else {
      next.add(spellId);
      details.load(spellId);
    }
    setOpen(next);
  }

  function renderRow(item: Item, kind: "add" | "remove") {
    const { id, spell } = item;
    const label = nameOf(item);
    const reason = kind === "add" && spell && known
      ? addProblem(block, spell, blocks, known, chosenElsewhere)
      : null;
    const warning = kind === "remove" && spell && block.stored.includes(id) ? storedWarning(block, spell) : null;
    const rowError = kind === "remove" ? errorFor(errors, `classes[${block.index}].spells[${id}]`) : undefined;
    const detailsId = `spell-${block.index}-${kind}-${id}-details`;
    return (
      <li key={id} className="py-1">
        <div className="flex flex-wrap items-center gap-2 text-sm text-[#EDEDED]">
          {spell ? (
            <button
              type="button"
              aria-expanded={open.has(id)}
              aria-controls={detailsId}
              onClick={() => toggle(id)}
              className="text-left transition hover:text-white"
            >
              {label}
            </button>
          ) : (
            <span>{label}</span>
          )}
          {spell && <span className="text-xs text-gray-400">{SPELL_SCHOOL_LABELS[spell.school]}</span>}
          {spell?.ritual && <span className={TAG_CLASS}>ritual</span>}
          {spell?.concentration && <span className={TAG_CLASS}>concentration</span>}
          {warning && <span className={WARNING_CLASS}>{warning}</span>}
          {kind === "remove" ? (
            <button
              type="button"
              aria-label={`Remove ${label}`}
              onClick={() => onChange(block.chosen.filter((other) => other !== id))}
              className={`ml-auto ${BUTTON_CLASS}`}
            >
              Remove
            </button>
          ) : (
            <button
              type="button"
              aria-label={`Add ${label}`}
              aria-disabled={reason ? "true" : undefined}
              aria-describedby={reason ? `${detailsId}-reason` : undefined}
              onClick={() => {
                if (!reason) onChange([...block.chosen, id]);
              }}
              className={`ml-auto ${BUTTON_CLASS} aria-disabled:cursor-not-allowed aria-disabled:opacity-50`}
            >
              Add
            </button>
          )}
        </div>
        {reason && <p id={`${detailsId}-reason`} className={TAG_CLASS}>{reason}</p>}
        <FieldError id={`spell-${block.index}-${id}`} error={rowError} />
        {open.has(id) && spell && (
          <div id={detailsId}>
            <SpellText detail={details.detail(id)} />
          </div>
        )}
      </li>
    );
  }

  const list = (items: Item[], kind: "add" | "remove") =>
    groupByLevel(items).map((group) => (
      <div key={group.level ?? "unknown"} className="mt-2">
        <h4 className="text-xs uppercase tracking-wide text-gray-500">{levelHeading(group.level)}</h4>
        <ul className="divide-y divide-[#1E1E1E]">{group.items.map((item) => renderRow(item, kind))}</ul>
      </div>
    ));

  return (
    <section aria-label={`${block.className} spells`} className="border border-[#2A2A2A] p-3">
      <div data-testid="spell-block-header">
        <div className="flex flex-wrap items-baseline gap-x-4 gap-y-1">
          <h3 className="font-medium text-[#EDEDED]">{`${block.className} ${level}`}</h3>
          {spells !== null && (block.maxCantrips !== 0 || counts.cantrips > 0) && (
            <span className="text-sm text-gray-300">{counter("Cantrips", counts.cantrips, block.maxCantrips)}</span>
          )}
          {spells !== null && (block.maxSpells !== null || block.maxSpellLevel > 0 || counts.spells > 0) && (
            <span className="text-sm text-gray-300">
              {counter(block.prepared ? "Prepared" : "Known", counts.spells, block.maxSpells)}
            </span>
          )}
          {block.ability && <span className="text-xs text-gray-500">{`Spellcasting: ${abilityLabel(block.ability)}`}</span>}
          {block.formulaText && <span className="text-xs text-gray-500">{block.formulaText}</span>}
          {over && <span className={WARNING_CLASS}>Over the limit</span>}
        </div>
        {headerErrors.map((error) => (
          <p key={error.message} className="mt-1 text-xs text-red-500">{error.message}</p>
        ))}
      </div>

      <div className={spells === null ? "mt-3" : "mt-3 grid gap-4 md:grid-cols-2"}>
        <section aria-label="Chosen spells">
          <h4 className="text-sm text-[#EDEDED]">Chosen</h4>
          <div className="max-h-96 overflow-y-auto">
            {chosenItems.length === 0 ? <p className={`mt-2 ${TAG_CLASS}`}>Nothing chosen yet.</p> : list(chosenItems, "remove")}
          </div>
        </section>

        {spells !== null && (
          <section aria-label="Available spells">
            <h4 className="text-sm text-[#EDEDED]">Available</h4>
            <div className="mt-1 flex flex-wrap gap-2">
              <input
                type="search"
                aria-label="Filter by name"
                placeholder="Name"
                value={name}
                onChange={(e) => setName(e.target.value)}
                className={`${inputClass(undefined)} w-32`}
              />
              <select
                aria-label="Filter by level"
                value={activeLevel}
                onChange={(e) => setLevelFilter(e.target.value)}
                className={inputClass(undefined)}
              >
                <option value="">All levels</option>
                {offeredLevels.map((l) => (
                  <option key={l} value={l}>{l === 0 ? "Cantrips" : `Level ${l}`}</option>
                ))}
              </select>
              <select
                aria-label="Filter by school"
                value={school}
                onChange={(e) => setSchool(e.target.value)}
                className={inputClass(undefined)}
              >
                <option value="">All schools</option>
                {SPELL_SCHOOLS.map((s) => <option key={s} value={s}>{SPELL_SCHOOL_LABELS[s]}</option>)}
              </select>
            </div>
            <div className="max-h-96 overflow-y-auto">
              {shown.length === 0
                ? <p className={`mt-2 ${TAG_CLASS}`}>{offered.length === 0 ? "No spell can be added." : "No spell matches."}</p>
                : list(shown, "add")}
            </div>
          </section>
        )}
      </div>
    </section>
  );
}

// "Cantrips 2 / 3", or the count alone while the number is unknown.
function counter(label: string, count: number, max: number | null): string {
  return max === null ? `${label} ${count}` : `${label} ${count} / ${max}`;
}

// The full text of an expanded spell, laid out with the DM space's helpers.
function SpellText({ detail }: { detail: SpellDetail | undefined }) {
  if (detail === undefined || detail === "loading") return <p className={`mt-1 ${TAG_CLASS}`}>Loading…</p>;
  if (detail === "error") return <p className="mt-1 text-xs text-red-500">Could not load this spell.</p>;
  const area = formatAreaOfEffect(detail);
  const rows: [string, string][] = [
    ["Casting time", formatCastingTime(detail)],
    ["Range", formatRange(detail)],
    ...(area ? [["Area", area] as [string, string]] : []),
    ["Components", formatComponents(detail)],
    ["Duration", formatDuration(detail)],
  ];
  return (
    <div className="mt-1 space-y-2 border-t border-[#1E1E1E] pt-2">
      <dl className="grid grid-cols-[max-content_1fr] gap-x-4 gap-y-0.5 text-xs">
        {rows.map(([label, value]) => (
          <div key={label} className="contents">
            <dt className="text-gray-500">{label}</dt>
            <dd className="text-gray-300">{value}</dd>
          </div>
        ))}
      </dl>
      <p className="whitespace-pre-line text-xs leading-relaxed text-gray-300">{detail.description}</p>
      {detail.higherLevelDescription && (
        <p className="whitespace-pre-line text-xs leading-relaxed text-gray-300">{detail.higherLevelDescription}</p>
      )}
    </div>
  );
}
