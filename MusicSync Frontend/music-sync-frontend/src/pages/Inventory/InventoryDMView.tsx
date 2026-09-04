import { useNavigate } from "react-router-dom";
import { useState } from "react";
import { useInventoryDMData } from "@/hooks/useInventoryDMData";
import InventoryGrid from "./InventoryGrid";
import { ItemCategory } from "@/types/InventoryTypes";

interface InventoryDMViewProps {
  campaignId: number;
  isOwner: string;
}

type FilterCategory = ItemCategory | "ALL";

export default function InventoryDMView({
  campaignId,
  isOwner,
}: InventoryDMViewProps) {
  const navigate = useNavigate();
  const {
    players,
    selectedUserId,
    items,
    loading,
    itemsLoading,
    error,
    selectPlayer,
  } = useInventoryDMData(campaignId);
  const [filter, setFilter] = useState<FilterCategory>("ALL");

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Inventory</h1>
          <p className="mt-0.5 text-sm text-gray-500">
            Campaign #{campaignId} &middot; DM view
          </p>
        </div>
        <button
          onClick={() => navigate(`/homepage/${campaignId}/${isOwner}`)}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Back
        </button>
      </div>

      {loading ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-gray-600">Loading...</p>
        </div>
      ) : error && players.length === 0 ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-red-500">{error}</p>
        </div>
      ) : (
        <div className="flex flex-1">
          <div className="w-56 shrink-0 border-r border-[#1E1E1E] py-4">
            {players.map((player) => (
              <button
                key={player.userId}
                onClick={() => selectPlayer(player.userId)}
                className={`block w-full px-6 py-2 text-left text-sm tracking-wide transition ${
                  selectedUserId === player.userId
                    ? "bg-[#1E1E1E] text-[#EDEDED]"
                    : "text-gray-500 hover:bg-[#161616] hover:text-gray-300"
                }`}
              >
                {player.label}
              </button>
            ))}
          </div>

          <div className="flex-1">
            {selectedUserId === null ? (
              <p className="px-8 py-6 text-sm text-gray-500">
                Select a player or the Party Inventory to view its items.
              </p>
            ) : (
              <>
                {error && (
                  <p className="px-8 pt-4 text-sm text-red-400">{error}</p>
                )}
                {itemsLoading ? (
                  <p className="px-8 py-6 text-sm text-gray-500">
                    Loading inventory...
                  </p>
                ) : (
                  <InventoryGrid
                    items={items}
                    filter={filter}
                    onFilterChange={setFilter}
                    emptyMessage="No items in this category."
                  />
                )}
              </>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
