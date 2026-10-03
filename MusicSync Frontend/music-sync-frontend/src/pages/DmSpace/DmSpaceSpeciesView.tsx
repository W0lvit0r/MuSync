import { useState } from "react";
import { Navigate, useNavigate, useParams } from "react-router-dom";
import { useSpeciesData } from "@/hooks/useSpeciesData";
import { useSpeciesEntries } from "@/hooks/useSpeciesEntries";
import { SpeciesDTO } from "@/types/SpeciesTypes";
import SpeciesList from "./SpeciesList";
import SpeciesDetail from "./SpeciesDetail";
import CreateSpeciesModal from "./CreateSpeciesModal";
import SpeciesAssignment from "./SpeciesAssignment";

// The selected species and its parent's name, wherever it sits in the tree.
function findInTree(tree: SpeciesDTO[], id: number | null): { species: SpeciesDTO; parentName: string | null } | null {
  if (id === null) return null;
  for (const top of tree) {
    if (top.id === id) return { species: top, parentName: null };
    const sub = top.subspecies.find((s) => s.id === id);
    if (sub) return { species: sub, parentName: top.name };
  }
  return null;
}

export default function DmSpaceSpeciesView() {
  const { campaignId, isOwner } = useParams<{ campaignId: string; isOwner: string }>();
  const navigate = useNavigate();
  const {
    species, loading, error, createSpecies, updateSpecies, deleteSpecies, treeApiFor,
    skillDefinitions, spells, spellClasses, referenceError,
  } = useSpeciesData(Number(campaignId));
  const { entries, loading: entriesLoading, error: entriesError, assign } = useSpeciesEntries(Number(campaignId));
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [showCreateModal, setShowCreateModal] = useState(false);

  if (isOwner !== "1") {
    return <Navigate to={`/homepage/${campaignId}/${isOwner}`} replace />;
  }

  const selected = findInTree(species, selectedId);

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Species</h1>
          <p className="mt-0.5 text-sm text-gray-500">Campaign #{campaignId} &middot; DM-Space</p>
        </div>
        <button
          onClick={() => navigate(`/dm-space/${campaignId}/${isOwner}`)}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Back
        </button>
      </div>

      {!loading && (
        <SpeciesAssignment
          entries={entries}
          species={species}
          onAssign={assign}
          loading={entriesLoading}
          error={entriesError}
        />
      )}

      {loading ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-gray-600">Loading...</p>
        </div>
      ) : error && species.length === 0 ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-red-500">{error}</p>
        </div>
      ) : (
        <div className="flex flex-1">
          <SpeciesList
            species={species}
            selectedId={selectedId}
            onSelect={setSelectedId}
            onCreate={() => setShowCreateModal(true)}
          />
          <div className="flex-1">
            {error && <p className="px-8 pt-4 text-xs text-red-500">{error}</p>}
            {selected ? (
              <SpeciesDetail
                key={selected.species.id}
                species={selected.species}
                parentName={selected.parentName}
                onSave={(dto) => updateSpecies(selected.species.id, dto)}
                onDelete={async () => {
                  await deleteSpecies(selected.species.id);
                  setSelectedId(null);
                }}
                onSelectSubspecies={setSelectedId}
                api={treeApiFor(selected.species.id)}
                skillDefinitions={skillDefinitions}
                spells={spells}
                spellClasses={spellClasses}
                referenceError={referenceError}
              />
            ) : (
              <p className="px-8 py-6 text-sm text-gray-500">Select a species, or create one.</p>
            )}
          </div>
        </div>
      )}

      {showCreateModal && (
        <CreateSpeciesModal
          species={species}
          initialParentId={selected && !selected.parentName ? selected.species.id : null}
          onClose={() => setShowCreateModal(false)}
          onSubmit={async (dto) => {
            const created = await createSpecies(dto);
            setSelectedId(created.id);
          }}
        />
      )}
    </div>
  );
}
