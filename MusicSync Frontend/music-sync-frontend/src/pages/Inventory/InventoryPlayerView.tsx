import { useNavigate } from "react-router-dom";
import { useState } from "react";
import { useInventoryPlayerData } from "@/hooks/useInventoryPlayerData";
import InventoryGrid from "./InventoryGrid";
import MoveToPartyControl from "./MoveToPartyControl";
import AddItemToInventoryModal from "./AddItemToInventoryModal";
import { ItemCategory } from "@/types/InventoryTypes";

interface InventoryPlayerViewProps {
  campaignId: number;
  isOwner: string;
}

type FilterCategory = ItemCategory | "ALL";

export default function InventoryPlayerView({
  campaignId,
  isOwner,
}: InventoryPlayerViewProps) {
  const navigate = useNavigate();
  const {
    viewingParty,
    items,
    catalog,
    loading,
    error,
    toggleParty,
    loadCatalog,
    addItem,
    moveItemToParty,
  } = useInventoryPlayerData(campaignId);
  const [filter, setFilter] = useState<FilterCategory>("ALL");
  const [showAddModal, setShowAddModal] = useState(false);

  async function handleOpenAdd() {
    await loadCatalog();
    setShowAddModal(true);
  }

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Inventory</h1>
          <p className="mt-0.5 text-sm text-gray-500">
            Campaign #{campaignId}
          </p>
        </div>
        <div className="flex gap-3">
          {!viewingParty && (
            <button
              onClick={handleOpenAdd}
              className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
            >
              + Add Item
            </button>
          )}
          <button
            onClick={toggleParty}
            className={`border px-4 py-2 text-sm tracking-wide transition ${
              viewingParty
                ? "border-[#3A3A3A] bg-[#1E1E1E] text-[#EDEDED]"
                : "border-[#2A2A2A] bg-[#111111] text-gray-400 hover:bg-[#1A1A1A]"
            }`}
          >
            {viewingParty ? "Viewing: Party" : "Viewing: My Inventory"}
          </button>
          <button
            onClick={() => navigate(`/homepage/${campaignId}/${isOwner}`)}
            className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
          >
            Back
          </button>
        </div>
      </div>

      {loading ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-gray-600">Loading...</p>
        </div>
      ) : error ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-red-500">{error}</p>
        </div>
      ) : (
        <InventoryGrid
          items={items}
          filter={filter}
          onFilterChange={setFilter}
          emptyMessage="No items in this category."
          renderRowAction={
            viewingParty
              ? undefined
              : (item) => (
                  <MoveToPartyControl item={item} onMove={moveItemToParty} />
                )
          }
        />
      )}

      {showAddModal && (
        <AddItemToInventoryModal
          catalog={catalog}
          onClose={() => setShowAddModal(false)}
          onAdd={addItem}
        />
      )}
    </div>
  );
}
