import { useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useInventoryData } from "@/hooks/useInventoryData";
import { bindItemHandlers, useItemCatalog } from "@/hooks/useItemCatalog";
import { buildEffectLookups } from "@/pages/DmSpace/effectUtils";
import {
  CatalogItemRequestDTO,
  InventoryItemDTO,
  selectionKey,
} from "@/types/InventoryTypes";
import AddItemToInventoryModal from "./AddItemToInventoryModal";
import CatalogPane from "./CatalogPane";
import EntryQuantityControl from "./EntryQuantityControl";
import InventoryGrid from "./InventoryGrid";
import InventorySidebar from "./InventorySidebar";
import ItemDetailPane from "./ItemDetailPane";
import ItemDetailsModal, { entryAttunedState } from "./ItemDetailsModal";
import ItemFormModal from "./ItemFormModal";

interface InventoryDMViewProps {
  campaignId: number;
  isOwner: string;
}

const headerButton =
  "border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]";

export default function InventoryDMView({ campaignId, isOwner }: InventoryDMViewProps) {
  const navigate = useNavigate();
  const inventory = useInventoryData(campaignId, { autoSelectFirst: false });
  const items = useItemCatalog(campaignId, inventory.userId);
  const [selectedItemId, setSelectedItemId] = useState<number | null>(null);
  const [detailsEntry, setDetailsEntry] = useState<InventoryItemDTO | null>(null);
  const [showAddModal, setShowAddModal] = useState(false);
  const [showCreateModal, setShowCreateModal] = useState(false);
  const lookups = useMemo(
    () => buildEffectLookups(items.skillDefinitions, items.spells),
    [items.skillDefinitions, items.spells],
  );

  const { selection } = inventory;
  const selectedItem = items.catalog.find((i) => i.id === selectedItemId) ?? null;

  // A new item opens in the catalog so the DM can add actions and passives.
  async function handleCreate(dto: CatalogItemRequestDTO) {
    const created = await items.createItem(dto);
    inventory.select({ kind: "catalog" });
    setSelectedItemId(created.id);
  }

  function renderCatalog() {
    return (
      <CatalogPane
        catalog={items.catalog}
        loading={items.loading}
        error={items.error}
        selectedItemId={selectedItemId}
        onSelect={setSelectedItemId}
        detail={
          selectedItem && (
            <ItemDetailPane
              key={selectedItem.id}
              item={selectedItem}
              baseArmors={items.baseArmors}
              baseWeapons={items.baseWeapons}
              skillDefinitions={items.skillDefinitions}
              spells={items.spells}
              referenceError={items.referenceError}
              onUpdateItem={(dto) => items.updateItem(selectedItem.id, dto)}
              onDeleteItem={async () => {
                await items.deleteItem(selectedItem.id);
                setSelectedItemId(null);
              }}
              handlers={bindItemHandlers(items, selectedItem.id)}
            />
          )
        }
      />
    );
  }

  function renderContent() {
    if (selection === null) {
      return (
        <p className="px-8 py-6 text-sm text-gray-500">
          Select a character, the Party Inventory or the Item Catalog.
        </p>
      );
    }
    if (selection.kind === "catalog") return renderCatalog();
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
          isCharacter
            ? (entry) => (
                <div className="flex flex-col items-end gap-1">
                  {inventory.isOwnerOfSelected && (
                    <EntryQuantityControl
                      entry={entry}
                      label="Move to Party"
                      tone="accent"
                      onSubmit={inventory.moveToParty}
                    />
                  )}
                  <EntryQuantityControl
                    entry={entry}
                    label="Remove"
                    tone="danger"
                    onSubmit={inventory.removeEntry}
                  />
                </div>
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
          <p className="mt-0.5 text-sm text-gray-500">
            Campaign #{campaignId} &middot; DM view
          </p>
        </div>
        <div className="flex gap-3">
          <button onClick={() => setShowCreateModal(true)} className={headerButton}>
            + Create Item
          </button>
          {selection?.kind === "character" && (
            <button onClick={() => setShowAddModal(true)} className={headerButton}>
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
            showCatalog
            emptyCharactersText="No characters in this campaign yet."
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
          catalog={items.catalog}
          onClose={() => setShowAddModal(false)}
          onAdd={inventory.addItem}
        />
      )}

      {showCreateModal && (
        <ItemFormModal
          baseArmors={items.baseArmors}
          baseWeapons={items.baseWeapons}
          onClose={() => setShowCreateModal(false)}
          onSubmit={handleCreate}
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
