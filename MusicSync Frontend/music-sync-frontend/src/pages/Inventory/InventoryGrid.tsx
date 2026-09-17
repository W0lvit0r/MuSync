import { ReactNode, useState } from "react";
import { InventoryItemDTO, MAX_ATTUNED_ITEMS } from "@/types/InventoryTypes";
import AttuneToggle from "./AttuneToggle";
import { AttunementBadge, RarityBadge } from "./ItemBadges";
import ItemFilterBar from "./ItemFilterBar";
import { EMPTY_ITEM_FILTERS, filterEntries } from "./itemFilters";
import {
  formatArmorSummary,
  formatGp,
  formatWeaponSummary,
  formatWeight,
  itemKindLabel,
} from "./itemFormat";

interface Attunement {
  count: number;
  onToggle: (entryId: number, attuned: boolean) => Promise<void>;
}

interface InventoryGridProps {
  entries: InventoryItemDTO[];
  emptyMessage: string;
  // Set for character inventories: shows "x/3 attuned" and the toggles.
  attunement?: Attunement;
  error?: string | null;
  renderRowAction?: (entry: InventoryItemDTO) => ReactNode;
  onOpenDetails: (entry: InventoryItemDTO) => void;
}

export default function InventoryGrid({
  entries,
  emptyMessage,
  attunement,
  error,
  renderRowAction,
  onOpenDetails,
}: InventoryGridProps) {
  const [filters, setFilters] = useState(EMPTY_ITEM_FILTERS);
  const visible = filterEntries(entries, filters);

  return (
    <div>
      <div className="border-b border-[#1E1E1E] px-8 py-3">
        <ItemFilterBar filters={filters} onChange={setFilters} showSearch />
      </div>
      {attunement && (
        <p className="px-8 pt-4 text-sm text-gray-400">
          {`${attunement.count}/${MAX_ATTUNED_ITEMS} attuned`}
        </p>
      )}
      {error && (
        <p role="alert" className="px-8 pt-4 text-sm text-red-500">
          {error}
        </p>
      )}
      <div className="px-8 py-6">
        {visible.length === 0 ? (
          <p className="text-sm text-gray-500">{emptyMessage}</p>
        ) : (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
            {visible.map((entry) => (
              <EntryCard
                key={entry.id}
                entry={entry}
                attunement={attunement}
                renderRowAction={renderRowAction}
                onOpenDetails={onOpenDetails}
              />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

interface EntryCardProps {
  entry: InventoryItemDTO;
  attunement?: Attunement;
  renderRowAction?: (entry: InventoryItemDTO) => ReactNode;
  onOpenDetails: (entry: InventoryItemDTO) => void;
}

function EntryCard({ entry, attunement, renderRowAction, onOpenDetails }: EntryCardProps) {
  const item = entry.catalogItem;
  const facts = [formatGp(item.value), formatWeight(item.weight)].filter(
    (fact): fact is string => fact !== null,
  );
  const stats = item.armor
    ? formatArmorSummary(item.armor)
    : item.weapon
      ? formatWeaponSummary(item.weapon)
      : null;
  const canAttune = item.isAttunable && entry.characterId !== null;
  // Copies of attunable items hold one piece each; only stacks show a quantity.
  const showQuantity = !item.isAttunable || entry.quantity > 1;

  return (
    <article
      aria-label={item.name}
      className="flex flex-col justify-between border border-[#1E1E1E] bg-[#111111] p-4 shadow-[inset_0_2px_4px_rgba(0,0,0,0.6)]"
    >
      <div>
        <div className="mb-1 flex items-start justify-between gap-2">
          <button
            type="button"
            onClick={() => onOpenDetails(entry)}
            className="text-left text-sm font-medium tracking-wide text-[#EDEDED] hover:underline"
          >
            {item.name}
          </button>
          <RarityBadge rarity={item.rarity} />
        </div>
        <p className="text-xs text-gray-600">{itemKindLabel(item)}</p>
        {item.isAttunable && (
          <div className="mt-1">
            <AttunementBadge />
          </div>
        )}
        {stats && <p className="mt-2 text-xs text-gray-400">{stats}</p>}
        {facts.length > 0 && <p className="mt-1 text-xs text-gray-600">{facts.join(" · ")}</p>}
      </div>
      <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-[#1E1E1E] pt-3">
        {attunement && canAttune ? (
          <AttuneToggle entry={entry} attunedCount={attunement.count} onChange={attunement.onToggle} />
        ) : showQuantity ? (
          <span className="text-xs text-gray-500">
            Qty: <span className="text-[#EDEDED]">{entry.quantity}</span>
          </span>
        ) : (
          <span />
        )}
        {renderRowAction?.(entry)}
      </div>
    </article>
  );
}
