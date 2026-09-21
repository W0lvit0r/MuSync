import { Spellbook, SpellbookClass, SpellbookEntry } from "@/types/CharacterSheetTypes";
import SpellRow, { SpellRowAction } from "@/pages/CharacterSheet/Spells/SpellRow";
import {
  actionLabel,
  applyFilters,
  budgetCounters,
  BudgetCounterValue,
  bucketByLevel,
  canPrepare,
  chosenHeading,
  duplicatePrepareMessage,
  entryKey,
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
}

// One group's entries, bucketed by level. Takes already-filtered entries;
// renders nothing at all when there are none.
function LevelSegments({ entries, spellbook, expandedIds, onToggleExpand, actionFor }: LevelSegmentsProps) {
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
          <LevelSegments entries={listed} actionFor={prepareAction} {...segmentProps} />

          {unlisted.length > 0 && (
            <section
              data-testid="selection-unlisted"
              className="mt-2 flex flex-col gap-3 border-t border-dashed border-[#2A2A2A] pt-3"
            >
              <h3 className="text-sm font-semibold uppercase tracking-wide text-gray-500">Not on any spell list</h3>
              <LevelSegments entries={unlisted} actionFor={prepareAction} {...segmentProps} />
            </section>
          )}
        </section>

        <section data-testid="selection-chosen" className="flex flex-col gap-3">
          {/* R4: follows the class kind, so a known caster reads "Known". */}
          <h3 className="text-sm font-semibold uppercase tracking-wide text-gray-400">{chosenHeading(budget)}</h3>
          <LevelSegments entries={prepared} actionFor={unprepareAction} {...segmentProps} />
        </section>
      </div>

      {/* A4: shown regardless of the selected class. */}
      {other.length > 0 && (
        <section data-testid="selection-other" className="flex flex-col gap-3 border-t border-[#2A2A2A] pt-3">
          <h3 className="text-sm font-semibold uppercase tracking-wide text-gray-500">Not linked to a class</h3>
          <LevelSegments entries={other} actionFor={otherAction} {...segmentProps} />
        </section>
      )}
    </div>
  );
}
