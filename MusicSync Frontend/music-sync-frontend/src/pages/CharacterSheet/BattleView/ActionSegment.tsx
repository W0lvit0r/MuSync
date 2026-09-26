import { useState } from "react";
import { ChevronDown, ChevronRight } from "lucide-react";
import { castingTimeFor } from "@/pages/CharacterSheet/Spells/spellsUtils";
import { ACTION_TYPE_LABELS } from "@/pages/Inventory/itemFormat";
import { CastingTime } from "@/types/SpellsTypes";
import { ClassDTO } from "@/types/CharacterSheetTypes";
import { CharacterActionDTO, InventoryItemDTO } from "@/types/InventoryTypes";
import { featureCounterKey } from "@/hooks/useUseState";
import { levelBasisFor } from "./useFormula";
import AbilityRow, { NO_USE_COUNTERS, UseCounterActions, UseCounterContext, UseCounterInfo } from "./AbilityRow";
import AttackRow from "./AttackRow";
import { BattleViewSegment, resolveWeaponForAttackRow, rowKey, selectFeatureUseCounterRows } from "./battleViewUtils";

interface ActionSegmentProps {
  segment: BattleViewSegment;
  // Action starts expanded, the other three collapsed -- BattleView decides
  // this per segment; this component only owns the toggle once mounted.
  defaultExpanded: boolean;
  entriesById: Map<number, InventoryItemDTO>;
  // True when the character has class entries but none of them resolved to
  // a linked campaign class -- most characters, since campaign classes are
  // homebrew. Shown as a one-line hint in place of a bare-blank Abilities
  // list, in every segment (a character with no linked class has no
  // Feature actions anywhere, not just in this one segment).
  showAbilitiesHint: boolean;
  // spells-e4 Task 6 R3: whether to render the Spells button at all.
  // BattleView computes it (showSpellsButton) from the server's caster flag.
  // Named showSpells rather than isCaster because it's also true when the
  // spellbook failed to load -- caster status is unknown then, but the
  // button stays so the player can reach the error and its Retry.
  showSpells: boolean;
  // Opens the Spells modal pre-filtered to this segment's casting time (null
  // for Free Action). Optional (R4): without it the button renders inert.
  onOpenSpells?: (castingTime: CastingTime | null) => void;
  // E2 sheet-parity Task 8. Every Feature's resolved max uses, keyed by
  // featureCounterKey -- computed once in BattleView (resolveFeatureMaxUsesByKey
  // needs the character's classes/level/ability scores, none of which this
  // component owns) and handed down. Optional so existing call sites/tests
  // that don't care about use counters keep compiling; an omitted map
  // resolves every row to "no counter", same as before Task 8.
  maxUsesByKey?: Map<string, number | null | undefined>;
  // The live spend/refund/usedFor actions from BattleView's useUseState
  // instance. `infoFor` is deliberately NOT part of what the caller passes --
  // this component computes it itself (it needs abilityCounterRows, which is
  // scoped to THIS segment's abilities tree) and layers it on top.
  counters?: UseCounterActions;
  // E2 sheet-parity Task 9: ingredients for levelBasisFor, needed to resolve
  // an attack's scaling/LEVEL damage rows (itemFormat's formatDamages).
  // Optional, with stable empty/zero defaults, so existing call sites/tests
  // that don't care about scaling keep compiling -- every attack then
  // resolves with levelBasis undefined, i.e. its unscaled base (unchanged
  // from before this task).
  classes?: ClassDTO[];
  totalLevel?: number;
}

function SubsectionHeading({ children, note }: { children: string; note?: string }) {
  return (
    <h4 className="text-xs uppercase tracking-wide text-gray-500">
      {children}
      {note && <span className="ml-2 normal-case">{note}</span>}
    </h4>
  );
}

// A static "attacks remaining this turn" placeholder for the Attacks
// heading. Nothing in this epic tracks turn state, and nothing models
// attacks-per-turn as a number -- Extra Attack is a seeded Feature's
// description string, not data -- so there is no real count to read here.
// This mirrors the use-counter hexagons being drawn all-full: a fixed,
// non-interactive stand-in for a mechanic no backend data supports yet.
// Spelled out with "left" (fix round 2, requester's call) rather than a
// bare "1 / 1" -- a fraction with no unit reads as unfinished on its own.
const ATTACKS_REMAINING_PLACEHOLDER = "1 / 1 left";

// Stable empty default for `maxUsesByKey` -- a fresh `new Map()` on every
// render as a default parameter value would be harmless functionally but
// needless churn; this one's shared and never mutated.
const EMPTY_MAX_USES_BY_KEY: Map<string, number | null | undefined> = new Map();

// Same reasoning as EMPTY_MAX_USES_BY_KEY, for `classes` (Task 9).
const EMPTY_CLASSES: ClassDTO[] = [];

// One collapsible segment: a header (label, chevron, Spells button) and,
// while expanded, its Attacks/Abilities/Items subsections.
//
// Attacks is gated explicitly on actionType === "ACTION" rather than left
// to simply come out empty for the other three segments. Weapon attacks
// are always actionType ACTION -- CatalogItemValidator only ever generates
// a weapon's attack under ACTION, an enforced backend invariant -- so an
// empty `attacks` array would already happen to be correct for Bonus
// Action / Reaction / Free Action. Gating explicitly says that in the
// code instead of resting on that invariant holding forever elsewhere,
// and it means Free Action never shows an "Attacks" heading with nothing
// under it. Within the Action segment itself, an empty `attacks` array
// also hides the heading -- see the comment at that check below.
export default function ActionSegment({
  segment,
  defaultExpanded,
  entriesById,
  showAbilitiesHint,
  showSpells,
  onOpenSpells,
  maxUsesByKey = EMPTY_MAX_USES_BY_KEY,
  counters = NO_USE_COUNTERS,
  classes = EMPTY_CLASSES,
  totalLevel = 0,
}: ActionSegmentProps) {
  const [expanded, setExpanded] = useState(defaultExpanded);
  const { actionType, attacks, abilities, items } = segment;

  // A Feature can grant several actions off one shared use-pool; this
  // decides which single row among them draws the hexagon counter, so a
  // two-use Feature with three actions still shows as two hexagons, not six
  // (see selectFeatureUseCounterRows / the bug this closes).
  const abilityCounterRows = selectFeatureUseCounterRows(abilities);

  // Task 8: resolves a row's use-counter info -- only FEATURE rows with a
  // featureId carry one; ITEM rows (Items subsection) always resolve to
  // undefined, same as before this row ever had a counter concept.
  function infoFor(row: CharacterActionDTO): UseCounterInfo | undefined {
    if (row.sourceType !== "FEATURE" || row.featureId === null) return undefined;
    const key = featureCounterKey(row.featureId, row.characterFeatId ?? null);
    return { key, max: maxUsesByKey.get(key), showHexagons: abilityCounterRows.has(row) };
  }
  const abilitiesCounters: UseCounterContext = { ...counters, infoFor };

  return (
    <div data-testid={`action-segment-${actionType}`} className="border border-[#1E1E1E]">
      <div
        onClick={() => setExpanded((prev) => !prev)}
        className="flex cursor-pointer items-center gap-2 px-4 py-3 hover:bg-[#141414]"
      >
        {expanded ? (
          <ChevronDown className="size-4 shrink-0" data-testid="segment-chevron" />
        ) : (
          <ChevronRight className="size-4 shrink-0" data-testid="segment-chevron" />
        )}
        <span className="flex-1 text-sm tracking-wide">{ACTION_TYPE_LABELS[actionType]}</span>
        {showSpells && (
          <button
            type="button"
            // stopPropagation is load-bearing: the header row this button
            // sits in has its own click handler, so without it opening the
            // modal would also toggle the segment.
            onClick={(e) => {
              e.stopPropagation();
              onOpenSpells?.(castingTimeFor(actionType));
            }}
            className="border border-[#2A2A2A] bg-[#151515] px-3 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1E1E1E]"
          >
            Spells
          </button>
        )}
      </div>

      {expanded && (
        <div className="flex flex-col gap-4 border-t border-[#1E1E1E] px-4 py-3">
          {/* Fix round 2 (requester's call): Attacks hides entirely -- no
              heading, no count -- when there are no weapon attacks, because
              a dangling "Attacks / 1 / 1 left" over empty space is the
              specific defect being fixed. Abilities and Items below
              deliberately do NOT do this: their empty states keep their
              headings. Do not "fix" this into consistency either way --
              the asymmetry is intentional, not an oversight. */}
          {actionType === "ACTION" && attacks.length > 0 && (
            <div>
              <SubsectionHeading note={ATTACKS_REMAINING_PLACEHOLDER}>Attacks</SubsectionHeading>
              <div className="mt-1 flex flex-col gap-1">
                {attacks.map((row) => (
                  <AttackRow
                    key={`${row.catalogItemId}-${row.action.id}`}
                    row={row}
                    weapon={resolveWeaponForAttackRow(row, entriesById)}
                    levelBasis={levelBasisFor(row, classes, totalLevel)}
                  />
                ))}
              </div>
            </div>
          )}

          <div>
            <SubsectionHeading>Abilities</SubsectionHeading>
            <div className="mt-1 flex flex-col gap-1">
              {abilities.length === 0 && showAbilitiesHint ? (
                <p className="text-xs text-gray-500" data-testid="abilities-hint">
                  No class abilities yet — the campaign has no class matching this
                  character&apos;s class.
                </p>
              ) : (
                abilities.map((node) => (
                  <AbilityRow
                    key={rowKey(node.row)}
                    node={node}
                    useCounters={abilitiesCounters}
                  />
                ))
              )}
            </div>
          </div>

          <div>
            <SubsectionHeading>Items</SubsectionHeading>
            <div className="mt-1 flex flex-col gap-1">
              {items.map((node) => (
                <AbilityRow
                  key={`${node.row.sourceType}-${node.row.inventoryEntryId}-${node.row.action.id}`}
                  node={node}
                />
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
