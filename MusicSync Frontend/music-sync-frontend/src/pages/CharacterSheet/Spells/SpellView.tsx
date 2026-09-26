import { Spellbook } from "@/types/CharacterSheetTypes";
import { UseCounterActions } from "@/pages/CharacterSheet/BattleView/AbilityRow";
import { GrantedSection } from "@/pages/CharacterSheet/Spells/SpellSelectionView";
import SpellRow from "./SpellRow";
import {
  applyFilters,
  bucketByLevel,
  cantripHeader,
  entryKey,
  formatSlotCount,
  isLinkedToClass,
  pactMagicLabel,
  spellcastingFor,
  SpellFilters as SpellFiltersValue,
  spellLevelHeading,
} from "./spellsUtils";

export interface SpellViewProps {
  spellbook: Spellbook;
  filters: SpellFiltersValue;
  expandedIds: ReadonlySet<string>;
  onToggleExpand: (key: string) => void;
  // I1: BattleView's ONE useUseState instance, threaded through from
  // SpellsModal so a LIMITED granted row's Use button works from THIS pane
  // too, not only Selection's -- see GrantedSection's own comment for why a
  // non-caster needs it reachable here at all. Optional, same reasoning as
  // SpellSelectionView's own counters prop: existing callers/tests that
  // don't care about granted counters keep compiling.
  counters?: UseCounterActions;
}

// The read-only Spell View: `spellbook.prepared` only, segmented by level,
// with a slot count per levelled segment, a cantrip budget header and a
// separate Pact Magic slot-pool summary (spells-e4 Task 4).
//
// Presentational only -- filters, expandedIds and onToggleExpand all come
// from the parent (SpellsModal, Task 6), same as SpellRow. Lives at module
// level, never inside a render body, per the plan's global constraint.
export default function SpellView({ spellbook, filters, expandedIds, onToggleExpand, counters }: SpellViewProps) {
  // R7: only `prepared` entries, never `available` -- applyFilters runs
  // before bucketByLevel so a level with nothing left after filtering
  // renders no segment at all.
  const buckets = bucketByLevel(applyFilters(spellbook.prepared, filters));
  const pactLabel = pactMagicLabel(spellbook.slots);
  // I1: every granted row (not just ALWAYS_PREPARED), same source
  // SpellSelectionView's own GrantedSection reads -- see that component's
  // comment for why the whole granted array, unfiltered by class.
  const granted = spellbook.granted ?? [];

  return (
    <div className="flex flex-col gap-4" data-testid="spell-view">
      {/* R4: the pact pool is a summary line, shown regardless of the
          filters -- it describes a resource, not a level segment, so it
          isn't narrowed the way the level segments below are. */}
      {pactLabel && (
        <p data-testid="pact-magic-summary" className="text-sm font-semibold text-gray-300">
          {pactLabel}
        </p>
      )}

      {buckets.map((bucket) => {
        const isCantrip = bucket.level === 0;
        // R5: a levelled segment's count comes from slotsByLevel[level - 1];
        // when that's 0 (a pure Warlock has no ordinary slots), the count is
        // omitted entirely rather than rendering "0 slots".
        const slotCount = isCantrip ? null : (spellbook.slots.slotsByLevel[bucket.level - 1] ?? 0);
        const heading = spellLevelHeading(bucket.level);
        const header = isCantrip
          ? cantripHeader(spellbook)
          : slotCount && slotCount > 0
            ? `${heading} · ${formatSlotCount(slotCount)}`
            : heading;

        return (
          <section key={bucket.level} data-testid="spell-level-segment">
            <h3 className="text-sm font-semibold uppercase tracking-wide text-gray-400">{header}</h3>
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
                    // R6: Cast only for a spell cast from a slot -- cantrips
                    // aren't. Use is left unset: nothing in this payload is
                    // a limited-use spell (see spellsUtils' comment).
                    showCast={entry.spell.level > 0}
                    // A9: a row linked to none of the character's classes
                    // counts toward no budget -- the marker says why the
                    // cantrip header's count can be below the row count.
                    unlinked={!isLinkedToClass(entry, spellbook)}
                  />
                );
              })}
            </div>
          </section>
        );
      })}

      <GrantedSection granted={granted} counters={counters} />
    </div>
  );
}
