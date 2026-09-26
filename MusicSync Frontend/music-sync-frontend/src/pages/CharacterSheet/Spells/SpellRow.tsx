import { useId } from "react";
import { ArrowLeft, ArrowRight } from "lucide-react";
import { SpellbookEntry, SpellcastingValues } from "@/types/CharacterSheetTypes";
import { CASTING_TIME_LABELS, SPELL_SCHOOL_LABELS } from "@/types/SpellsTypes";
import { formatCastingTimeShort, formatDamage, formatMechanics, trailLabel } from "./spellsUtils";

// Widened past the brief (ruling R2): some entries can be unprepared but not
// prepared -- a classId of null, or a class the character doesn't cast
// through (see spellsUtils.canPrepare). `disabledReason` lets the parent say
// why instead of leaving a dead button with no explanation. Task 5 decides
// the reason; this component only renders it.
export interface SpellRowAction {
  direction: "prepare" | "unprepare";
  pending: boolean;
  onClick: () => void;
  disabledReason?: string;
  // spells-e4 Task 5 ruling R4: the button's accessible name, chosen by the
  // parent from the class kind ("Learn Shield" for a known caster, who must
  // never hear "prepare"). Falls back to "Prepare"/"Unprepare" when unset.
  label?: string;
}

interface SpellRowProps {
  entry: SpellbookEntry;
  expanded: boolean;
  onToggleExpand: () => void;
  // null when the entry's class has no spellcasting block, or isn't one of
  // the character's own classes (A4) -- formatMechanics already degrades
  // gracefully for that case.
  spellcasting: SpellcastingValues | null;
  action?: SpellRowAction;
  // spells-e4 Task 4 ruling R6: the spec shows Cast only "when the spell is
  // cast from a spell slot" (never for cantrips) and Use only for
  // limited-use spells, which never appear in this payload. Both default to
  // false so an inert button only appears where a parent explicitly asks for
  // it -- the Selection view (Task 5) asks for neither.
  showCast?: boolean;
  showUse?: boolean;
  // A9 / Task 5 ruling R6: the entry isn't linked to one of the character's
  // classes (spellsUtils.isLinkedToClass is false), so it counts toward no
  // budget. The parent decides; this component only shows the marker.
  unlinked?: boolean;
  // E2 sheet-parity Task 9: an "Expanded list" pill next to the name, for an
  // Available-list entry whose spell is also granted via an EXPANDED_LIST
  // spell effect (spellsUtils.expandedListSpellIds). The parent decides
  // whether it applies; this component only renders it. Undefined renders
  // nothing, same as before this task.
  badge?: string;
}

// One expandable spell row, shared by the Spell View and the Selection view.
// Presentational only: expansion and the prepare/unprepare arrow are both
// owned by the parent (SpellsModal, Task 6), so switching panes keeps rows
// expanded and a pending arrow click survives a re-render elsewhere.
//
// Lives at module level, never inside a render body -- see the comment at
// ConditionsModal.tsx:28: a component declared in a render body is a new
// type on every render and remounts its whole subtree, which with a spell
// list's row count means tearing down every row on each keystroke.
export default function SpellRow({
  entry,
  expanded,
  onToggleExpand,
  spellcasting,
  action,
  showCast = false,
  showUse = false,
  unlinked = false,
  badge,
}: SpellRowProps) {
  const { spell } = entry;
  const damage = formatDamage(entry.resolved, spell.damages);
  const mechanics = formatMechanics(spell, spellcasting);
  const trail = trailLabel(entry);
  // A missing higherLevelDescription is null OR an empty string (the DM form
  // can save "") -- both mean "no upcast section", per the plan's
  // render-nothing-where-there-is-nothing rule (R5).
  const hasUpcast = !!spell.higherLevelDescription;

  // F4 (review round 2): ids built from spell.id/classId are unique only as
  // long as no parent ever renders the same entry twice on one screen. A
  // prepared spell sits in BOTH `available` and `prepared` (A1), and
  // keeping the two apart on screen is the parent's job, not this
  // component's -- so identity-derived ids aren't a safe bet. useId() gives
  // every SpellRow instance its own namespace regardless of what entry it's
  // showing.
  const reactId = useId();
  const detailsId = `spell-row-details-${reactId}`;
  const reasonId = `spell-row-reason-${reactId}`;

  return (
    <div data-testid="spell-row" className="flex flex-col gap-1 rounded bg-[#151515] px-3 py-2 text-[#EDEDED]">
      <div className="flex items-center gap-2">
        <button
          type="button"
          onClick={onToggleExpand}
          aria-expanded={expanded}
          aria-controls={detailsId}
          className="flex-1 text-left text-sm text-[#EDEDED] transition hover:text-white"
        >
          {spell.name}
        </button>

        {badge && (
          <span
            data-testid="spell-badge"
            className="shrink-0 rounded-full border border-[#2A2A2A] px-2 py-0.5 text-[10px] uppercase tracking-wide text-gray-400"
          >
            {badge}
          </span>
        )}

        <span
          title={CASTING_TIME_LABELS[spell.castingTime]}
          data-testid="spell-casting-time"
          className="w-10 shrink-0 text-center text-xs text-gray-400"
        >
          {formatCastingTimeShort(spell)}
        </span>

        <span className="w-24 shrink-0 text-xs text-gray-400">{SPELL_SCHOOL_LABELS[spell.school]}</span>

        <span className="flex shrink-0 items-center gap-2 text-xs text-gray-300">
          {mechanics.map((figure, index) => (
            <span key={index} data-testid="spell-mechanic">
              {figure}
            </span>
          ))}
          {damage && <span data-testid="spell-damage">{damage}</span>}
        </span>

        {action && (
          // stopPropagation guards against a click handler on an ANCESTOR of
          // this row -- there isn't one yet (only the name button above
          // toggles expansion today), but Tasks 5-6 put rows inside
          // clickable containers, which is exactly the shape ActionSegment's
          // own "Spells" button guards against (ActionSegment.tsx:87). It
          // does not, and today cannot, stop this row's own name button from
          // toggling, since the two are siblings, not nested.
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              // F1 (review round 2): a disabledReason'd button stays
              // aria-disabled, not natively disabled, so it's still
              // reachable by keyboard and its reason is still announced --
              // see the comment below. The click has to be swallowed here
              // instead.
              if (action.disabledReason) return;
              action.onClick();
            }}
            // Native `disabled` only for `pending`: that's a transient state
            // (the row un-freezes itself on success or rollback), so
            // dropping it from the tab order for a moment is fine.
            // `disabledReason` is a standing state a screen-reader user
            // needs to be able to tab onto and hear explained (R2) -- native
            // `disabled` would remove it from the tab order entirely and
            // silently skip past it, which is exactly the bug this review
            // round caught.
            disabled={action.pending}
            aria-disabled={action.disabledReason ? "true" : undefined}
            aria-label={action.label ?? (action.direction === "prepare" ? "Prepare" : "Unprepare")}
            aria-describedby={action.disabledReason ? reasonId : undefined}
            title={action.disabledReason}
            data-testid="spell-action"
            className="shrink-0 border border-[#2A2A2A] p-1 text-gray-300 transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed aria-disabled:cursor-not-allowed disabled:opacity-50 aria-disabled:opacity-50"
          >
            {action.direction === "prepare" ? (
              <ArrowRight className="size-4" />
            ) : (
              <ArrowLeft className="size-4" />
            )}
          </button>
        )}
      </div>

      {/* R1: the change trail lives in the collapsed row -- it has to be
          visible without expanding, or a player won't notice a spell was
          changed by someone else. Nothing rendered (no empty element, no
          spacer) when trailLabel returns null. */}
      {trail && (
        <p data-testid="spell-trail" className="text-xs text-gray-500">
          {trail}
        </p>
      )}

      {/* A9: explains why a row can sit under a budget header without
          counting toward it. Nothing rendered when the entry is linked. */}
      {unlinked && (
        <p data-testid="spell-unlinked" className="text-xs text-gray-500">
          Not linked to a class
        </p>
      )}

      {action?.disabledReason && (
        <p id={reasonId} data-testid="spell-action-reason" className="text-xs text-gray-500">
          {action.disabledReason}
        </p>
      )}

      {expanded && (
        <div
          id={detailsId}
          className="mt-1 flex flex-col gap-2 border-t border-[#1E1E1E] pt-2"
        >
          <p className="whitespace-pre-line text-xs leading-relaxed text-gray-300">{spell.description}</p>

          {hasUpcast && (
            <div data-testid="spell-upcast">
              <h4 className="text-xs uppercase tracking-wide text-gray-500">At Higher Levels</h4>
              <p className="mt-0.5 whitespace-pre-line text-xs leading-relaxed text-gray-300">
                {spell.higherLevelDescription}
              </p>
            </div>
          )}

          {/* R6: neither button renders by default -- Cast only for a
              parent that asks for it (the Spell View, for a levelled
              spell), Use never in this payload (see spellsUtils/SpellView
              comments on the known gap). No wrapper rendered at all when
              both are withheld, per the plan's no-empty-scaffold rule. */}
          {(showCast || showUse) && (
            <div className="flex gap-2">
              {/* Cast and Use render inert -- no handler beyond stopPropagation,
                  per the epic. They follow the existing inert-button precedent
                  in ActionSegment.tsx:87. The guard protects against a click
                  handler on an ANCESTOR of this row, same as the arrow button
                  above -- it does not, and today cannot, collapse this row,
                  since only the name button toggles expansion and these
                  buttons are its siblings, not its ancestor. */}
              {showCast && (
                <button
                  type="button"
                  onClick={(e) => e.stopPropagation()}
                  data-testid="spell-cast"
                  className="border border-[#2A2A2A] bg-[#111111] px-3 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1E1E1E]"
                >
                  Cast
                </button>
              )}
              {showUse && (
                <button
                  type="button"
                  onClick={(e) => e.stopPropagation()}
                  data-testid="spell-use"
                  className="border border-[#2A2A2A] bg-[#111111] px-3 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1E1E1E]"
                >
                  Use
                </button>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
