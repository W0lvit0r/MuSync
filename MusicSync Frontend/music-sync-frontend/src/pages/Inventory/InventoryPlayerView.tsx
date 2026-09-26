import { useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useInventoryData } from "@/hooks/useInventoryData";
import { buildEffectLookups } from "@/pages/DmSpace/effectUtils";
import { InventoryItemDTO, selectionKey } from "@/types/InventoryTypes";
import AddItemToInventoryModal from "./AddItemToInventoryModal";
import EntryQuantityControl from "./EntryQuantityControl";
import InventoryGrid from "./InventoryGrid";
import InventorySidebar from "./InventorySidebar";
import ItemDetailsModal, { entryAttunedState } from "./ItemDetailsModal";

interface InventoryPlayerViewProps {
  campaignId: number;
  isOwner: string;
}

export default function InventoryPlayerView({ campaignId, isOwner }: InventoryPlayerViewProps) {
  const navigate = useNavigate();
  const inventory = useInventoryData(campaignId, { autoSelectFirst: true });
  const [detailsEntry, setDetailsEntry] = useState<InventoryItemDTO | null>(null);
  const [showAddModal, setShowAddModal] = useState(false);
  // Players have no spell/skill reference data; effect summaries fall back to ids.
  const lookups = useMemo(() => buildEffectLookups([], []), []);
  const { selection } = inventory;

  async function handleOpenAdd() {
    try {
      await inventory.loadCatalog();
      setShowAddModal(true);
    } catch {
      // loadCatalog already put the message into mutationError.
    }
  }

  function renderContent() {
    if (selection === null) return null;
    if (inventory.entriesError) {
      return <p className="px-8 py-6 text-sm text-red-500">{inventory.entriesError}</p>;
    }
    if (inventory.entriesLoading) {
      return <p className="px-8 py-6 text-sm text-gray-500">Loading inventory...</p>;
    }
    const isCharacter = selection.kind === "character";
    return (
      <InventoryGrid
        key={selectionKey(selection)}
        entries={inventory.entries}
        emptyMessage={isCharacter ? "This character has no items." : "The party inventory is empty."}
        attunement={
          isCharacter
            ? { count: inventory.attunedCount, onToggle: inventory.setAttunement }
            : undefined
        }
        error={inventory.mutationError}
        onOpenDetails={setDetailsEntry}
        renderRowAction={
          isCharacter && inventory.isOwnerOfSelected
            ? (entry) => (
                <EntryQuantityControl
                  entry={entry}
                  label="Move to Party"
                  tone="accent"
                  onSubmit={inventory.moveToParty}
                />
              )
            : undefined
        }
      />
    );
  }

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Inventory</h1>
          <p className="mt-0.5 text-sm text-gray-500">Campaign #{campaignId}</p>
        </div>
        <div className="flex gap-3">
          {selection?.kind === "character" && (
            <button
              onClick={handleOpenAdd}
              className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
            >
              + Add Item
            </button>
          )}
          <button
            onClick={() => navigate(`/homepage/${campaignId}/${isOwner}`)}
            className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
          >
            Back
          </button>
        </div>
      </div>

      {inventory.loading ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-gray-600">Loading...</p>
        </div>
      ) : (
        <div className="flex flex-1">
          <InventorySidebar
            characters={inventory.characters}
            selection={selection}
            onSelect={inventory.select}
            showCatalog={false}
            emptyCharactersText="No character in this campaign yet."
          />
          <div className="flex flex-1 flex-col">
            {inventory.loadError && (
              <p className="px-8 pt-4 text-sm text-red-500">{inventory.loadError}</p>
            )}
            {renderContent()}
          </div>
        </div>
      )}

      {showAddModal && (
        <AddItemToInventoryModal
          catalog={inventory.catalog}
          onClose={() => setShowAddModal(false)}
          onAdd={inventory.addItem}
        />
      )}

      {detailsEntry && (
        <ItemDetailsModal
          item={detailsEntry.catalogItem}
          attuned={entryAttunedState(detailsEntry)}
          lookups={lookups}
          onClose={() => setDetailsEntry(null)}
        />
      )}
    </div>
  );
}
