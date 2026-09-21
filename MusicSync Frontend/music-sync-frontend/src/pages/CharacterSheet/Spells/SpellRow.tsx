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
export default function SpellRow({ entry, expanded, onToggleExpand, spellcasting, action }: SpellRowProps) {
  const { spell } = entry;
  const damage = formatDamage(entry.resolved, spell.damages);
  const mechanics = formatMechanics(spell, spellcasting);
  const trail = trailLabel(entry);
  // A missing higherLevelDescription is null OR an empty string (the DM form
  // can save "") -- both mean "no upcast section", per the plan's
  // render-nothing-where-there-is-nothing rule (R5).
  const hasUpcast = !!spell.higherLevelDescription;

  const reasonId = action?.disabledReason ? `spell-action-reason-${spell.id}-${entry.classId ?? "none"}` : undefined;

  return (
    <div data-testid="spell-row" className="flex flex-col gap-1 rounded bg-[#151515] px-3 py-2 text-[#EDEDED]">
      <div className="flex items-center gap-2">
        <button
          type="button"
          onClick={onToggleExpand}
          aria-expanded={expanded}
          className="flex-1 text-left text-sm text-[#EDEDED] transition hover:text-white"
        >
          {spell.name}
        </button>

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
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              action.onClick();
            }}
            disabled={action.pending || !!action.disabledReason}
            aria-label={action.direction === "prepare" ? "Prepare" : "Unprepare"}
            aria-describedby={reasonId}
            title={action.disabledReason}
            data-testid="spell-action"
            className="shrink-0 border border-[#2A2A2A] p-1 text-gray-300 transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-50"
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

      {action?.disabledReason && (
        <p id={reasonId} data-testid="spell-action-reason" className="text-xs text-gray-500">
          {action.disabledReason}
        </p>
      )}

      {expanded && (
        <div className="mt-1 flex flex-col gap-2 border-t border-[#1E1E1E] pt-2">
          <p className="whitespace-pre-line text-xs leading-relaxed text-gray-300">{spell.description}</p>

          {hasUpcast && (
            <div data-testid="spell-upcast">
              <h4 className="text-xs uppercase tracking-wide text-gray-500">At Higher Levels</h4>
              <p className="mt-0.5 whitespace-pre-line text-xs leading-relaxed text-gray-300">
                {spell.higherLevelDescription}
              </p>
            </div>
          )}

          <div className="flex gap-2">
            {/* Cast and Use render inert -- no handler beyond stopPropagation,
                per the epic. They follow the existing inert-button precedent
                in ActionSegment.tsx:87, including the same guard so a click
                doesn't also collapse the row. */}
            <button
              type="button"
              onClick={(e) => e.stopPropagation()}
              data-testid="spell-cast"
              className="border border-[#2A2A2A] bg-[#111111] px-3 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1E1E1E]"
            >
              Cast
            </button>
            <button
              type="button"
              onClick={(e) => e.stopPropagation()}
              data-testid="spell-use"
              className="border border-[#2A2A2A] bg-[#111111] px-3 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1E1E1E]"
            >
              Use
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
