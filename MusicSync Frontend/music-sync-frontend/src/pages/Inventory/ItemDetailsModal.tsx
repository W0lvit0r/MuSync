import ModalShell from "@/pages/PotionCraft/ModalShell";
import { EffectLookups } from "@/pages/DmSpace/effectUtils";
import { CatalogItemDTO, InventoryItemDTO } from "@/types/InventoryTypes";
import ItemDetailsBody from "./ItemDetailsBody";

// Party entries can't be attuned, so their attuned group isn't marked.
export function entryAttunedState(entry: InventoryItemDTO): boolean | undefined {
  return entry.characterId === null ? undefined : entry.attuned;
}

interface ItemDetailsModalProps {
  item: CatalogItemDTO;
  attuned?: boolean;
  lookups: EffectLookups;
  onClose: () => void;
}

export default function ItemDetailsModal({ item, attuned, lookups, onClose }: ItemDetailsModalProps) {
  return (
    <ModalShell wide>
      <div className="mb-3 flex items-center justify-between gap-4">
        <h2 className="text-lg tracking-wide text-[#EDEDED]">{item.name}</h2>
        <button
          aria-label="Close"
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          ✕
        </button>
      </div>
      <ItemDetailsBody item={item} attuned={attuned} lookups={lookups} />
    </ModalShell>
  );
}
