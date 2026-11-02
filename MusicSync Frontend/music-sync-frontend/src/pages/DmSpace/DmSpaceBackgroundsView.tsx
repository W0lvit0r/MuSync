import { useState } from "react";
import { Navigate, useNavigate, useParams } from "react-router-dom";
import { useBackgroundsData } from "@/hooks/useBackgroundsData";
import BackgroundList from "./BackgroundList";
import BackgroundDetail from "./BackgroundDetail";
import CreateBackgroundModal from "./CreateBackgroundModal";

export default function DmSpaceBackgroundsView() {
  const { campaignId, isOwner } = useParams<{ campaignId: string; isOwner: string }>();
  const navigate = useNavigate();
  const {
    backgrounds, loading, error, selected, selectedLoading, selectedError, selectBackground,
    createBackground, updateBackground, deleteBackground, treeApiFor,
    items, itemsError, proficiencyLabels, skillDefinitions, spells, referenceError,
  } = useBackgroundsData(Number(campaignId));
  const [showCreateModal, setShowCreateModal] = useState(false);

  if (isOwner !== "1") {
    return <Navigate to={`/homepage/${campaignId}/${isOwner}`} replace />;
  }

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Backgrounds</h1>
          <p className="mt-0.5 text-sm text-gray-500">Campaign #{campaignId} &middot; DM-Space</p>
        </div>
        <button
          onClick={() => navigate(`/dm-space/${campaignId}/${isOwner}`)}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Back
        </button>
      </div>

      {loading ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-gray-600">Loading...</p>
        </div>
      ) : error && backgrounds.length === 0 ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-red-500">{error}</p>
        </div>
      ) : (
        <div className="flex flex-1">
          <BackgroundList
            backgrounds={backgrounds}
            selectedId={selected?.id ?? null}
            onSelect={(id) => {
              void selectBackground(id);
            }}
            onCreate={() => setShowCreateModal(true)}
          />
          <div className="flex-1">
            {error && <p className="px-8 pt-4 text-xs text-red-500">{error}</p>}
            {selectedLoading ? (
              <p className="px-8 py-6 text-sm text-gray-600">Loading...</p>
            ) : selectedError ? (
              <p className="px-8 py-6 text-xs text-red-500">{selectedError}</p>
            ) : selected ? (
              <BackgroundDetail
                key={selected.id}
                background={selected}
                items={items}
                itemsError={itemsError}
                onSave={(dto) => updateBackground(selected.id, dto)}
                onDelete={() => deleteBackground(selected.id)}
                api={treeApiFor(selected.id)}
                proficiencyLabels={proficiencyLabels}
                skillDefinitions={skillDefinitions}
                spells={spells}
                referenceError={referenceError}
              />
            ) : (
              <p className="px-8 py-6 text-sm text-gray-500">Select a background, or create one.</p>
            )}
          </div>
        </div>
      )}

      {showCreateModal && (
        <CreateBackgroundModal
          onClose={() => setShowCreateModal(false)}
          onSubmit={async (dto) => {
            await createBackground(dto);
          }}
        />
      )}
    </div>
  );
}
