import { useEffect, useState } from "react";
import { X } from "lucide-react";
import { UseSpellbookResult } from "@/hooks/useSpellbook";
import { UseCounterActions } from "@/pages/CharacterSheet/BattleView/AbilityRow";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import SpellFilters from "@/pages/CharacterSheet/Spells/SpellFilters";
import SpellSelectionView from "@/pages/CharacterSheet/Spells/SpellSelectionView";
import SpellView from "@/pages/CharacterSheet/Spells/SpellView";
import {
  EMPTY_SPELL_FILTERS,
  emptyClassMessage,
  resolveSelectedClassId,
  SpellFilters as SpellFiltersValue,
} from "@/pages/CharacterSheet/Spells/spellsUtils";
import { CastingTime } from "@/types/SpellsTypes";

export interface SpellsModalProps {
  // R1: the ONE useSpellbook instance, owned by BattleView. The modal never
  // calls the hook itself -- a second instance would mean a second fetch and
  // a second copy of prepared state that could disagree with the first.
  book: UseSpellbookResult;
  // The clicked segment's casting time; null (Free Action) opens unfiltered.
  initialCastingTime: CastingTime | null;
  onClose: () => void;
  // E2 sheet-parity Task 9: BattleView's ONE useUseState instance, threaded
  // through to the Selection view's Granted section for a LIMITED grant's
  // Use button. Optional so existing tests that only exercise prepare/
  // unprepare keep compiling.
  counters?: UseCounterActions;
}

type Pane = "view" | "selection";

interface PaneSwitchProps {
  pane: Pane;
  onChange: (pane: Pane) => void;
}

const paneButtonClass =
  "border border-[#2A2A2A] px-3 py-1 text-xs tracking-wide transition aria-pressed:bg-[#1E1E1E] aria-pressed:text-[#EDEDED] text-gray-400 hover:bg-[#1A1A1A]";

// R9: the "Button-Switch" AC -- two toggle buttons, aria-pressed on the
// active one.
function PaneSwitch({ pane, onChange }: PaneSwitchProps) {
  return (
    <div className="flex" role="group" aria-label="Spells pane">
      <button type="button" aria-pressed={pane === "view"} onClick={() => onChange("view")} className={paneButtonClass}>
        Spell View
      </button>
      <button
        type="button"
        aria-pressed={pane === "selection"}
        onClick={() => onChange("selection")}
        className={paneButtonClass}
      >
        Spell Selection
      </button>
    </div>
  );
}

// spells-e4 Task 6: the modal the battle view's four Spells buttons open. It
// switches between the Spell View and the Spell Selection view, and owns the
// state both share -- the filters, the expanded rows and the selected class
// -- so neither pane loses it on a switch.
//
// Mounted per open (BattleView renders it only while open), so the filters
// are seeded from `initialCastingTime` exactly once, on mount (R9).
export default function SpellsModal({ book, initialCastingTime, onClose, counters }: SpellsModalProps) {
  const { spellbook, loading, error } = book;

  const [pane, setPane] = useState<Pane>("view");
  const [filters, setFilters] = useState<SpellFiltersValue>(() => ({
    ...EMPTY_SPELL_FILTERS,
    castingTime: initialCastingTime,
  }));
  // R5: keyed by entryKey -- one spell prepared through two classes is two
  // rows, each expanding on its own.
  const [expandedIds, setExpandedIds] = useState<ReadonlySet<string>>(() => new Set());
  // R6: defaults to the first class and stays valid across reloads.
  const [selectedClassId, setSelectedClassId] = useState<number | null>(() =>
    resolveSelectedClassId(spellbook, null),
  );

  useEffect(() => {
    setSelectedClassId((current) => resolveSelectedClassId(spellbook, current));
  }, [spellbook]);

  const toggleExpand = (key: string) =>
    setExpandedIds((current) => {
      const next = new Set(current);
      if (next.has(key)) {
        next.delete(key);
      } else {
        next.add(key);
      }
      return next;
    });

  // The hook catches its own write failures (rollback + `error`), so these
  // promises never reject -- nothing to await here.
  const handlePrepare = (spellId: number, classId: number) => {
    void book.prepareSpell(spellId, classId);
  };
  const handleUnprepare = (spellId: number, classId: number | null) => {
    void book.unprepareSpell(spellId, classId);
  };

  // Rendered through the resolver too, so the frame between a reload and the
  // effect above never passes a stale class to the Selection view.
  const classId = resolveSelectedClassId(spellbook, selectedClassId);
  const emptyMessage = spellbook ? emptyClassMessage(spellbook, classId) : null;

  return (
    <ModalShell xl>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <h2 className="text-lg tracking-wide text-[#EDEDED]">Spells</h2>
        <div className="flex items-center gap-4">
          <PaneSwitch pane={pane} onChange={setPane} />
          <button aria-label="Close" onClick={onClose} className="text-gray-500 transition hover:text-[#EDEDED]">
            <X className="size-4" />
          </button>
        </div>
      </div>

      <div className="mt-4 flex flex-col gap-4">
        {/* R8: shown above whatever loaded -- a failed write leaves the
            (rolled-back) spellbook usable, so it stays on screen. */}
        {error && (
          <div data-testid="spells-error" className="flex items-center gap-3">
            <p className="text-sm text-red-500">{error}</p>
            <button
              type="button"
              onClick={() => void book.reload()}
              className="border border-[#2A2A2A] bg-[#111111] px-3 py-1 text-xs tracking-wide text-gray-300 transition hover:bg-[#1A1A1A]"
            >
              Retry
            </button>
          </div>
        )}

        {spellbook === null ? (
          loading && <p className="text-sm text-gray-500">Loading spells...</p>
        ) : (
          <>
            {/* Shared by both panes: its state is the modal's `filters`. */}
            <SpellFilters value={filters} onChange={setFilters} />

            {pane === "view" ? (
              <SpellView
                spellbook={spellbook}
                filters={filters}
                expandedIds={expandedIds}
                onToggleExpand={toggleExpand}
                counters={counters}
              />
            ) : (
              <>
                {/* R7: checked against the unfiltered payload; the pane
                    still renders below it (chosen / not-linked groups can
                    have content even then). */}
                {emptyMessage && (
                  <p data-testid="selection-empty" className="text-sm text-gray-400">
                    {emptyMessage}
                  </p>
                )}
                <SpellSelectionView
                  spellbook={spellbook}
                  filters={filters}
                  selectedClassId={classId}
                  onSelectClass={setSelectedClassId}
                  expandedIds={expandedIds}
                  onToggleExpand={toggleExpand}
                  onPrepare={handlePrepare}
                  onUnprepare={handleUnprepare}
                  pendingSpellId={book.pendingSpellId}
                  counters={counters}
                />
              </>
            )}
          </>
        )}
      </div>
    </ModalShell>
  );
}
