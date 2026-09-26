import { useState } from "react";
import { ChevronDown, ChevronRight } from "lucide-react";
import { CharacterActionDTO } from "@/types/InventoryTypes";
import { BattleActionNode } from "./battleViewUtils";
import UseHexagons from "./UseHexagons";

// E2 sheet-parity Task 8. A row's resolved use-counter info: the key it
// shares with useUseState's usedFor/spend/refund, the resolved max (see
// UseHexagons for what number/null/undefined each mean), and whether THIS
// row is the one that draws the hexagon pool (a Feature can grant several
// rows off one shared pool -- ActionSegment designates exactly one).
export interface UseCounterInfo {
  key: string;
  max: number | null | undefined;
  showHexagons: boolean;
}

// Everything a row needs to render and drive its own use-counter, without
// knowing anything about how the pool was resolved or where useUseState
// lives -- ActionSegment builds this once and hands it down.
export interface UseCounterContext {
  infoFor: (row: CharacterActionDTO) => UseCounterInfo | undefined;
  usedFor: (key: string) => number | undefined;
  spend: (key: string, cost: number) => void;
  refund: (key: string, cost: number) => void;
  pendingKey: string | null;
  // Review round 2 (Important 2): true while ANY write is in flight
  // (useUseState's own `busy`) -- every Use/refund button disables while
  // this is true, not just the one for the key actually mid-write, since
  // the hook only ever runs one write at a time anyway.
  busy: boolean;
}

// What BattleView's useUseState instance actually provides -- everything in
// UseCounterContext except `infoFor`, which ActionSegment always computes
// itself (it needs abilityCounterRows, scoped to one segment's abilities
// tree) and layers on top. useUseState's own return type (UseUseStateResult)
// structurally satisfies this -- it just carries a couple of fields (rest,
// error) this type doesn't ask for.
export type UseCounterActions = Omit<UseCounterContext, "infoFor">;

// The default when a caller doesn't pass a counters context (e.g. most
// existing tests, and Items rows which are never Feature-sourced): every row
// resolves to "no counter", same as before Task 8. Exported so ActionSegment
// (and its tests) can use the same default rather than redefining it.
export const NO_USE_COUNTERS: UseCounterContext = {
  infoFor: () => undefined,
  usedFor: () => undefined,
  spend: () => {},
  refund: () => {},
  pendingKey: null,
  busy: false,
};

interface AbilityRowProps {
  node: BattleActionNode;
  useCounters?: UseCounterContext;
}

// A placeholder for the real icon this epic doesn't draw yet -- fixed size,
// no artwork. Simple entries get one; an expandable entry (with sub-entries)
// does not, per the design spec.
function IconPlaceholder() {
  return (
    <div
      aria-hidden="true"
      data-testid="ability-icon-placeholder"
      className="size-6 shrink-0 rounded border border-[#2A2A2A] bg-[#1E1E1E]"
    />
  );
}

// The hexagon pool plus its "+" refund affordance -- only drawn on the one
// row in a Feature's pool that's designated to show it (info.showHexagons).
function UseCounterDisplay({ info, useCounters }: { info: UseCounterInfo; useCounters: UseCounterContext }) {
  // F1: max === 0 used to fall through to a hexagon row that draws zero
  // hexagons (UseHexagons itself already returns null there) but still
  // rendered its wrapping refund "+" button -- permanently disabled (used
  // is always 0 when there's nothing to spend), never usable. Hide the
  // whole row instead, same as the undefined ("no uses concept") case.
  if (!info.showHexagons || info.max === undefined || info.max === 0) return null;
  const used = useCounters.usedFor(info.key) ?? 0;
  // Minor A: refunding at 0 used is a no-op (the hook itself already skips
  // the PUT for it) -- disable rather than invite a click that does
  // nothing. Also disabled for the whole duration of ANY in-flight write
  // (Important 2), not just one already targeting this key.
  const disabled = used === 0 || useCounters.busy;

  return (
    <div className="flex items-center gap-1">
      <UseHexagons max={info.max} used={used} />
      <button
        type="button"
        data-testid="use-refund"
        disabled={disabled}
        title="Refund a use"
        aria-label="Refund a use"
        onClick={(e) => {
          e.stopPropagation();
          useCounters.refund(info.key, 1);
        }}
        className="px-1 text-sm text-gray-500 transition hover:text-gray-300 disabled:cursor-not-allowed disabled:opacity-40 disabled:hover:text-gray-500"
      >
        +
      </button>
    </div>
  );
}

// The spend mechanism -- appears on EVERY row that shares a Feature's pool
// (not just the designated counter row), since useCost is per-action and
// different rows of the same Feature can cost different amounts.
function UseButton({
  row,
  info,
  useCounters,
}: {
  row: CharacterActionDTO;
  info: UseCounterInfo;
  useCounters: UseCounterContext;
}) {
  // F1: max === 0 means the Feature has a uses formula but resolves to zero
  // uses at this level -- nothing to spend, ever, at this level. The old
  // code rendered the button anyway, permanently disabled (remaining is
  // always < cost); hide it instead, same as the undefined case.
  if (info.max === undefined || info.max === 0) return null;
  const cost = row.action.useCost ?? 1;
  const used = useCounters.usedFor(info.key) ?? 0;
  const remaining = info.max === null ? Infinity : info.max - used;
  const belowCost = remaining < cost;
  // Review round 2 (Important 2): disabled while ANY write is in flight,
  // not just a write already targeting this row's own key -- the hook only
  // ever runs one write at a time, so a second click anywhere would be
  // dropped anyway; disabling here is what actually surfaces that to the
  // player instead of a click that silently does nothing. The tooltip stays
  // scoped to the cost reason specifically -- "needs N uses" would be
  // misleading while the button is merely busy, not actually short of uses.
  const disabled = belowCost || useCounters.busy;

  return (
    <button
      type="button"
      data-testid="use-button"
      disabled={disabled}
      title={belowCost ? `needs ${cost} uses` : undefined}
      onClick={(e) => {
        e.stopPropagation();
        useCounters.spend(info.key, cost);
      }}
      className="shrink-0 border border-[#2A2A2A] bg-[#151515] px-2 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40 disabled:hover:bg-[#151515]"
    >
      Use
    </button>
  );
}

// A single sub-entry, rendered as an ordinary (non-expandable) row. Reached
// only through an expanded parent -- sub-entries don't nest further, since
// buildActionTree only nests one level.
function SubEntryRow({
  row,
  useCounters,
}: {
  row: CharacterActionDTO;
  useCounters: UseCounterContext;
}) {
  const info = useCounters.infoFor(row);

  return (
    <div
      data-testid="ability-row"
      className="flex items-center gap-3 rounded bg-[#151515] px-3 py-2 text-[#EDEDED]"
    >
      <IconPlaceholder />
      <span className="flex-1 truncate text-sm">{row.action.name}</span>
      {info && <UseCounterDisplay info={info} useCounters={useCounters} />}
      {info && <UseButton row={row} info={info} useCounters={useCounters} />}
    </div>
  );
}

// One Abilities/Items entry. A plain entry is an icon placeholder and the
// name. An entry with sub-entries ("has sub-entries" means another row in
// the same list names this row's action as its parentActionId --
// buildActionTree already resolved that) is presented without rounded
// corners, with a chevron on the right and no icon -- that contrast is how
// a reader tells a multi-option entry from a simple one. Opening it reveals
// its sub-entries as ordinary rows.
//
// Task 8: a row (top-level or a sub-entry) can also carry a use-counter --
// hexagons plus a refund "+" on the designated row, and a Use button (the
// actual spend mechanism) on every row that shares the pool. Nothing about
// expand/collapse changes; the Use/refund buttons stopPropagation so they
// don't also toggle the header they sit in.
export default function AbilityRow({ node, useCounters = NO_USE_COUNTERS }: AbilityRowProps) {
  const [expanded, setExpanded] = useState(false);
  const { row, children } = node;
  const hasChildren = children.length > 0;

  if (!hasChildren) {
    return <SubEntryRow row={row} useCounters={useCounters} />;
  }

  const info = useCounters.infoFor(row);

  return (
    <div data-testid="ability-row-expandable" className="border border-[#2A2A2A]">
      <div
        onClick={() => setExpanded((prev) => !prev)}
        className="flex cursor-pointer items-center gap-3 px-3 py-2 text-[#EDEDED] hover:bg-[#141414]"
      >
        <span className="flex-1 truncate text-sm">{row.action.name}</span>
        {info && <UseCounterDisplay info={info} useCounters={useCounters} />}
        {info && <UseButton row={row} info={info} useCounters={useCounters} />}
        {expanded ? (
          <ChevronDown className="size-4 shrink-0 text-gray-400" data-testid="ability-chevron" />
        ) : (
          <ChevronRight className="size-4 shrink-0 text-gray-400" data-testid="ability-chevron" />
        )}
      </div>
      {expanded && (
        <div className="flex flex-col gap-1 border-t border-[#2A2A2A] p-2">
          {children.map((child) => (
            <SubEntryRow
              key={`${child.sourceType}-${child.inventoryEntryId ?? child.featureId}-${child.action.id}`}
              row={child}
              useCounters={useCounters}
            />
          ))}
        </div>
      )}
    </div>
  );
}
