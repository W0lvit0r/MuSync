import { GrantedSpell, Spellbook, SpellbookClass, SpellbookEntry } from "@/types/CharacterSheetTypes";
import { SPELL_ACCESS_TYPE_LABELS } from "@/types/ClassesTypes";
import { formatSpellLevel } from "@/types/SpellsTypes";
import { grantedCounterKey } from "@/hooks/useUseState";
import { UseCounterActions } from "@/pages/CharacterSheet/BattleView/AbilityRow";
import UseHexagons from "@/pages/CharacterSheet/BattleView/UseHexagons";
import SpellRow, { SpellRowAction } from "@/pages/CharacterSheet/Spells/SpellRow";
import {
  actionLabel,
  alwaysPreparedGranted,
  applyFilters,
  budgetCounters,
  BudgetCounterValue,
  bucketByLevel,
  canPrepare,
  chosenHeading,
  duplicatePrepareMessage,
  entryKey,
  expandedListSpellIds,
  grantedRowKey,
  isLinkedToClass,
  preparedThroughOtherClass,
  selectionGroups,
  spellcastingFor,
  SpellFilters as SpellFiltersValue,
  spellLevelHeading,
} from "@/pages/CharacterSheet/Spells/spellsUtils";

export interface SpellSelectionViewProps {
  spellbook: Spellbook;
  filters: SpellFiltersValue;
  selectedClassId: number | null;
  onSelectClass: (classId: number) => void;
  expandedIds: ReadonlySet<string>;
  onToggleExpand: (key: string) => void;
  onPrepare: (spellId: number, classId: number) => void;
  // A2: classId is the entry's own, including null for a legacy row -- the
  // service sends it verbatim.
  onUnprepare: (spellId: number, classId: number | null) => void;
  pendingSpellId: number | null;
  // E2 sheet-parity Task 9: BattleView's ONE useUseState instance, threaded
  // down through SpellsModal -- drives a LIMITED granted row's Use button in
  // the Granted section below. Optional (existing tests/callers that don't
  // care about granted counters keep compiling); without it a LIMITED row
  // still shows its hexagons (maxUses/used come straight off the granted
  // row itself) but no spendable Use button.
  counters?: UseCounterActions;
}

// R2: worded without "prepare" -- this reason can render on a Sorcerer's
// screen (the not-linked group shows regardless of the selected class), and
// R4 forbids that word there.
const UNLINKED_REASON = "This spell isn't linked to one of your classes, so it can't be added from here.";

// --- Module-level pieces (never declared inside a render body) ----------------

type ActionFor = (entry: SpellbookEntry) => SpellRowAction;

interface LevelSegmentsProps {
  entries: SpellbookEntry[];
  spellbook: Spellbook;
  expandedIds: ReadonlySet<string>;
  onToggleExpand: (key: string) => void;
  actionFor: ActionFor;
  // Task 9: the "Expanded list" badge on an Available-list row whose spell
  // is also granted via an EXPANDED_LIST spell effect. Optional -- the
  // Chosen column never passes one, so a prepared entry never carries it.
  badgeFor?: (entry: SpellbookEntry) => string | undefined;
}

// One group's entries, bucketed by level. Takes already-filtered entries;
// renders nothing at all when there are none.
function LevelSegments({ entries, spellbook, expandedIds, onToggleExpand, actionFor, badgeFor }: LevelSegmentsProps) {
  return (
    <>
      {bucketByLevel(entries).map((bucket) => (
        <section key={bucket.level} data-testid="spell-level-segment">
          <h4 className="text-xs font-semibold uppercase tracking-wide text-gray-500">
            {spellLevelHeading(bucket.level)}
          </h4>
          <div className="mt-2 flex flex-col gap-2">
            {bucket.entries.map((entry) => {
              const key = entryKey(entry);
              return (
                <SpellRow
                  key={key}
                  entry={entry}
                  expanded={expandedIds.has(key)}
                  onToggleExpand={() => onToggleExpand(key)}
                  spellcasting={spellcastingFor(entry, spellbook)}
                  action={actionFor(entry)}
                  unlinked={!isLinkedToClass(entry, spellbook)}
                  badge={badgeFor?.(entry)}
                  // R2: showCast/showUse stay unset -- no Cast/Use in this pane.
                />
              );
            })}
          </div>
        </section>
      ))}
    </>
  );
}

interface ClassSwitchProps {
  classes: SpellbookClass[];
  selectedClassId: number | null;
  onSelectClass: (classId: number) => void;
}

// R7: a combobox for a multiclass character, static text for a single class.
// The parent owns the selection and its default.
function ClassSwitch({ classes, selectedClassId, onSelectClass }: ClassSwitchProps) {
  if (classes.length > 1) {
    return (
      <label className="flex items-center gap-2 text-xs uppercase tracking-wide text-gray-500">
        Class
        <select
          value={selectedClassId ?? ""}
          onChange={(e) => onSelectClass(Number(e.target.value))}
          className="border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm normal-case tracking-normal text-[#EDEDED]"
        >
          {selectedClassId === null && <option value="" disabled />}
          {classes.map((cls) => (
            <option key={cls.classId} value={cls.classId}>
              {cls.className}
            </option>
          ))}
        </select>
      </label>
    );
  }
  if (classes.length === 1) {
    return (
      <p data-testid="selection-class" className="text-sm font-semibold text-[#EDEDED]">
        {classes[0].className}
      </p>
    );
  }
  return null;
}

interface CounterProps {
  testId: string;
  label: string;
  counter: BudgetCounterValue;
}

// Counters inform, they don't enforce: over budget warns, nothing is blocked.
// Review F2 (WCAG 1.4.1): the warning is amber AND visible text -- colour
// alone gives a colour-blind player nothing, and a screen reader nothing
// either. Worded "Over budget", never "prepared" (R4).
function Counter({ testId, label, counter }: CounterProps) {
  return (
    <div
      data-testid={testId}
      className={`flex items-baseline gap-2 text-sm ${counter.over ? "text-amber-400" : "text-gray-300"}`}
    >
      <span className="text-xs uppercase tracking-wide text-gray-500">{label}</span>
      <span>{counter.value}</span>
      {counter.over && <span className="text-xs font-semibold">Over budget</span>}
    </div>
  );
}

function BudgetCounterDisplay({ cls }: { cls: SpellbookClass }) {
  const counters = budgetCounters(cls);
  return (
    <div data-testid="budget-counters" className="flex flex-wrap items-baseline gap-4">
      {counters.caption && (
        <span className="text-xs font-semibold uppercase tracking-wide text-gray-400">{counters.caption}</span>
      )}
      <Counter testId="counter-cantrips" label="Cantrips" counter={counters.cantrips} />
      <Counter testId="counter-spells" label="Spells" counter={counters.spells} />
    </div>
  );
}

// --- Granted spells (E2 sheet-parity Task 9) ----------------------------------

// Only ALWAYS_PREPARED and EXPANDED_LIST carry a badge -- PERMANENT and
// LIMITED grants are shown (LIMITED with its own use counter, below) without
// one; there's no meaningful pill for "this is just how you have it".
const GRANTED_BADGE_ACCESS_TYPES: readonly GrantedSpell["accessType"][] = ["ALWAYS_PREPARED", "EXPANDED_LIST"];

function GrantedBadge({ accessType, atWill }: { accessType: GrantedSpell["accessType"]; atWill: boolean }) {
  // B3a: a picked spell of an at-will choice is PERMANENT on the wire; the
  // flag is what earns it a badge.
  if (!atWill && !GRANTED_BADGE_ACCESS_TYPES.includes(accessType)) return null;
  return (
    <span
      data-testid="granted-badge"
      className="shrink-0 rounded-full border border-[#2A2A2A] px-2 py-0.5 text-[10px] uppercase tracking-wide text-gray-400"
    >
      {atWill ? "At will" : SPELL_ACCESS_TYPE_LABELS[accessType]}
    </span>
  );
}

// "INT · DC 14 · +6 to hit": only the parts the row carries (each of ability,
// DC and attack bonus can be null on its own); null when it has none.
function castingLine(granted: GrantedSpell): string | null {
  const parts: string[] = [];
  if (granted.ability != null) parts.push(granted.ability);
  if (granted.saveDc != null) parts.push(`DC ${granted.saveDc}`);
  if (granted.attackBonus != null) {
    parts.push(`${granted.attackBonus >= 0 ? "+" : "-"}${Math.abs(granted.attackBonus)} to hit`);
  }
  return parts.length > 0 ? parts.join(" · ") : null;
}

interface GrantedSpellRowProps {
  granted: GrantedSpell;
  counters?: UseCounterActions;
}

// A granted row is NOT a SpellbookEntry -- it carries a spell name/level but
// no full SpellDTO (no description, damages, casting time...), so it can't
// go through SpellRow. Only a LIMITED row is spendable (spec: EXPANDED_LIST/
// PERMANENT/ALWAYS_PREPARED rows are "never castable/preparable from the
// sheet") -- its hexagons/Use button wire through the SAME useUseState
// instance every other counter on the sheet uses, keyed by
// grantedCounterKey (Task 8's key scheme, extended for this task and, in B3a,
// for picked spells, whose counter belongs to the pick).
function GrantedSpellRow({ granted, counters }: GrantedSpellRowProps) {
  const isLimited = granted.accessType === "LIMITED";
  const key = grantedCounterKey(granted);
  // F3: without a counters context (or before this key is seeded in it),
  // fall back to the granted row's OWN `used` from the wire rather than a
  // hardcoded 0 -- a caller that renders this row without wiring counters
  // (or hasn't seeded it yet) would otherwise always show a fresh/unspent
  // counter regardless of what the server actually has recorded.
  const used = counters?.usedFor(key) ?? granted.used ?? 0;
  // `used` can exceed `maxUses` when the DM lowered the uses afterwards.
  const remaining = granted.maxUses === null ? Infinity : Math.max(0, granted.maxUses - used);
  const belowCost = remaining < granted.useCost;
  const disabled = belowCost || !!counters?.busy;

  const source = granted.featureName ? `${granted.sourceName} · ${granted.featureName}` : granted.sourceName;
  const casting = castingLine(granted);

  return (
    <div data-testid="granted-row" className="flex flex-col gap-1 rounded bg-[#151515] px-3 py-2 text-[#EDEDED]">
      <div className="flex items-center gap-2">
        <span className="flex-1 truncate text-sm">
          {granted.spellName}
          <span className="ml-2 text-xs text-gray-500">{formatSpellLevel(granted.spellLevel)}</span>
        </span>
        <GrantedBadge accessType={granted.accessType} atWill={granted.atWill === true} />
        {isLimited && (
          <>
            <UseHexagons max={granted.maxUses} used={used} />
            {counters && (
              <button
                type="button"
                data-testid="granted-use"
                disabled={disabled}
                title={belowCost ? `needs ${granted.useCost} uses` : undefined}
                onClick={() => counters.spend(key, granted.useCost)}
                className="shrink-0 border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40 disabled:hover:bg-[#111111]"
              >
                Use
              </button>
            )}
          </>
        )}
      </div>
      <p data-testid="granted-source" className="text-xs text-gray-500">
        {source}
      </p>
      {casting && (
        <p data-testid="granted-casting" className="text-xs text-gray-500">
          {casting}
        </p>
      )}
    </div>
  );
}

export interface GrantedSectionProps {
  granted: GrantedSpell[];
  counters?: UseCounterActions;
}

// Lists EVERY granted row (spec: "a Granted section lists all granted
// rows"), regardless of the selected class -- a granted spell has no classId
// to filter by, unlike the class-scoped Available/Chosen columns above.
//
// I1: exported so SpellView (the default/read-only pane) can reuse it too --
// a non-caster with only granted spells (Tiefling-Barbarian/Magic-Initiate)
// otherwise had nowhere on the sheet to see or spend a LIMITED grant.
export function GrantedSection({ granted, counters }: GrantedSectionProps) {
  if (granted.length === 0) return null;
  return (
    <section data-testid="selection-granted" className="flex flex-col gap-3 border-t border-[#2A2A2A] pt-3">
      <h3 className="text-sm font-semibold uppercase tracking-wide text-gray-500">Granted</h3>
      <div className="flex flex-col gap-2">
        {granted.map((row) => (
          <GrantedSpellRow key={grantedRowKey(row)} granted={row} counters={counters} />
        ))}
      </div>
    </section>
  );
}

// --- The pane ---------------------------------------------------------------------

// The Selection view (spells-e4 Task 5): one class at a time, available on
// the left, chosen through that class on the right, the per-class budget
// counters above them, and two extra groups for entries outside the usual
// model -- unlisted (A3) and not linked to a class (A4).
//
// Presentational only: the selected class, filters, expansion and the
// writes all belong to the parent (SpellsModal, Task 6). Every rule it
// applies lives in spellsUtils.
export default function SpellSelectionView({
  spellbook,
  filters,
  selectedClassId,
  onSelectClass,
  expandedIds,
  onToggleExpand,
  onPrepare,
  onUnprepare,
  pendingSpellId,
  counters,
}: SpellSelectionViewProps) {
  const selectedClass = spellbook.classes.find((cls) => cls.classId === selectedClassId) ?? null;
  const budget = selectedClass?.budget ?? null;

  // R1: selectionGroups already places every entry in exactly one group --
  // used as-is, only narrowed by the shared filter state.
  const groups = selectionGroups(spellbook, selectedClassId);
  const listed = applyFilters(groups.listed, filters);
  const unlisted = applyFilters(groups.unlisted, filters);
  const prepared = applyFilters(groups.prepared, filters);
  const other = applyFilters(groups.other, filters);

  // Task 9: the "Expanded list" badge on an Available-list row (listed AND
  // unlisted -- an EXPANDED_LIST grant doesn't care which sub-group its
  // spell landed in) whose spell is also granted via an EXPANDED_LIST spell
  // effect. Unfiltered by the selected class, same as the grant itself.
  const expandedIdsBySpellId = expandedListSpellIds(spellbook);
  const expandedBadge = (entry: SpellbookEntry) =>
    expandedIdsBySpellId.has(entry.spell.id) ? SPELL_ACCESS_TYPE_LABELS.EXPANDED_LIST : undefined;

  // Task 9: ALWAYS_PREPARED grants sit alongside the ordinary prepared list
  // in the Chosen column (spec: "also shown in the prepared list"), badged,
  // and never touch preparedCantrips/preparedSpells (those are the server's
  // own counts, computed above this component -- see alwaysPreparedGranted's
  // own comment for why that's automatic here, not something to guard
  // against).
  const alwaysPrepared = alwaysPreparedGranted(spellbook);
  const granted = spellbook.granted ?? [];

  const handlePrepare = (entry: SpellbookEntry) => {
    // Unreachable for listed/unlisted rows (selectionGroups only puts
    // class-linked entries there), but it keeps the type honest.
    if (entry.classId === null) return;
    const duplicate = preparedThroughOtherClass(spellbook, entry.spell.id, entry.classId);
    if (duplicate && !window.confirm(duplicatePrepareMessage(duplicate, budget))) return;
    onPrepare(entry.spell.id, entry.classId);
  };

  // R2: pendingSpellId is spell-level, so every row of that spell is pending.
  const prepareAction: ActionFor = (entry) => ({
    direction: "prepare",
    pending: pendingSpellId === entry.spell.id,
    onClick: () => handlePrepare(entry),
    label: actionLabel(budget, "prepare", entry.spell.name),
  });

  const unprepareAction: ActionFor = (entry) => ({
    direction: "unprepare",
    pending: pendingSpellId === entry.spell.id,
    onClick: () => onUnprepare(entry.spell.id, entry.classId),
    label: actionLabel(budget, "unprepare", entry.spell.name),
  });

  // R2: a prepared not-linked entry can be unprepared; an unprepared one
  // can't be prepared (canPrepare is false for all of them), so its arrow
  // explains why instead of doing nothing silently.
  const otherAction: ActionFor = (entry) => {
    if (entry.prepared) return unprepareAction(entry);
    const action = prepareAction(entry);
    return canPrepare(entry, spellbook) ? action : { ...action, disabledReason: UNLINKED_REASON };
  };

  const segmentProps = { spellbook, expandedIds, onToggleExpand };

  return (
    <div className="flex flex-col gap-4" data-testid="spell-selection-view">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <ClassSwitch classes={spellbook.classes} selectedClassId={selectedClassId} onSelectClass={onSelectClass} />
        {selectedClass && <BudgetCounterDisplay cls={selectedClass} />}
      </div>

      {/* Stacks below md; the arrows keep their direction either way -- they
          describe the move, not a place on screen. */}
      <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
        <section data-testid="selection-available" className="flex flex-col gap-3">
          <h3 className="text-sm font-semibold uppercase tracking-wide text-gray-400">Available</h3>
          <LevelSegments entries={listed} actionFor={prepareAction} badgeFor={expandedBadge} {...segmentProps} />

          {unlisted.length > 0 && (
            <section
              data-testid="selection-unlisted"
              className="mt-2 flex flex-col gap-3 border-t border-dashed border-[#2A2A2A] pt-3"
            >
              <h3 className="text-sm font-semibold uppercase tracking-wide text-gray-500">Not on any spell list</h3>
              <LevelSegments entries={unlisted} actionFor={prepareAction} badgeFor={expandedBadge} {...segmentProps} />
            </section>
          )}
        </section>

        <section data-testid="selection-chosen" className="flex flex-col gap-3">
          {/* R4: follows the class kind, so a known caster reads "Known". */}
          <h3 className="text-sm font-semibold uppercase tracking-wide text-gray-400">{chosenHeading(budget)}</h3>
          <LevelSegments entries={prepared} actionFor={unprepareAction} {...segmentProps} />

          {/* Task 9: ALWAYS_PREPARED grants alongside the ordinary prepared
              list -- badged, not a SpellbookEntry (see GrantedSpellRow), and
              never counted by BudgetCounterDisplay above (that reads the
              server's own preparedCantrips/preparedSpells, never these
              rows). */}
          {alwaysPrepared.length > 0 && (
            <div className="flex flex-col gap-2">
              {alwaysPrepared.map((row) => (
                <GrantedSpellRow key={grantedRowKey(row)} granted={row} counters={counters} />
              ))}
            </div>
          )}
        </section>
      </div>

      {/* A4: shown regardless of the selected class. */}
      {other.length > 0 && (
        <section data-testid="selection-other" className="flex flex-col gap-3 border-t border-[#2A2A2A] pt-3">
          <h3 className="text-sm font-semibold uppercase tracking-wide text-gray-500">Not linked to a class</h3>
          <LevelSegments entries={other} actionFor={otherAction} {...segmentProps} />
        </section>
      )}

      <GrantedSection granted={granted} counters={counters} />
    </div>
  );
}
