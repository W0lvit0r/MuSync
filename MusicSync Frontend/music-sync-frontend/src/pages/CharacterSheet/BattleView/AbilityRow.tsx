import { useState } from "react";
import { ChevronDown, ChevronRight } from "lucide-react";
import { CharacterActionDTO } from "@/types/InventoryTypes";
import { BattleActionNode } from "./battleViewUtils";
import UseHexagons from "./UseHexagons";

interface AbilityRowProps {
  node: BattleActionNode;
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

// A single sub-entry, rendered as an ordinary (non-expandable) row. Reached
// only through an expanded parent -- sub-entries don't nest further, since
// buildActionTree only nests one level.
function SubEntryRow({ row }: { row: CharacterActionDTO }) {
  return (
    <div
      data-testid="ability-row"
      className="flex items-center gap-3 rounded bg-[#151515] px-3 py-2 text-[#EDEDED]"
    >
      <IconPlaceholder />
      <span className="flex-1 truncate text-sm">{row.action.name}</span>
      <UseHexagons featureMaxUses={row.featureMaxUses} />
    </div>
  );
}

// One Abilities/Items entry. A plain entry is an icon placeholder and the
// name. An entry with sub-entries ("has sub-entries" means another row in
// the same list names this row's action as its parentActionId --
// buildActionTree already resolved that) is presented without rounded
// corners, with a chevron on the right and no icon -- that contrast is how
// a reader tells a multi-option entry from a simple one. Opening it reveals
// its sub-entries as ordinary rows. Nothing here is clickable except the
// chevron; no use is ever spent.
export default function AbilityRow({ node }: AbilityRowProps) {
  const [expanded, setExpanded] = useState(false);
  const { row, children } = node;
  const hasChildren = children.length > 0;

  if (!hasChildren) {
    return <SubEntryRow row={row} />;
  }

  return (
    <div data-testid="ability-row-expandable" className="border border-[#2A2A2A]">
      <div
        onClick={() => setExpanded((prev) => !prev)}
        className="flex cursor-pointer items-center gap-3 px-3 py-2 text-[#EDEDED] hover:bg-[#141414]"
      >
        <span className="flex-1 truncate text-sm">{row.action.name}</span>
        <UseHexagons featureMaxUses={row.featureMaxUses} />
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
            />
          ))}
        </div>
      )}
    </div>
  );
}
