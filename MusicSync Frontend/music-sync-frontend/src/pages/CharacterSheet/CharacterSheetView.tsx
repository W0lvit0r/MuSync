import { useNavigate, useParams } from "react-router-dom";
import { useCharacterSheetData } from "@/hooks/useCharacterSheetData";
import CharacterImportPanel from "./CharacterImportPanel";
import AbilitiesSavingThrows from "./AbilitiesSavingThrows";
import DefensesMovement from "./DefensesMovement";

export default function CharacterSheetView() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();
  const navigate = useNavigate();
  const {
    character,
    loading,
    error,
    importing,
    importError,
    importCharacter,
  } = useCharacterSheetData(Number(campaignId));

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Character Sheet</h1>
          <p className="mt-0.5 text-sm text-gray-500">
            Campaign #{campaignId}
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
      ) : error ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-red-500">{error}</p>
        </div>
      ) : character === null ? (
        <CharacterImportPanel
          importing={importing}
          importError={importError}
          onImport={importCharacter}
        />
      ) : (
        <div className="flex flex-1 flex-col items-center gap-6 overflow-y-auto px-8 py-8">
          <AbilitiesSavingThrows character={character} />
          <DefensesMovement character={character} />
          <div className="flex h-32 w-full max-w-md items-center justify-center border-2 border-black bg-[#1E1E1E] text-lg tracking-wide text-gray-500 shadow-[inset_0_-1px_0_rgba(0,0,0,0.8)]">
            Skill panels coming soon
          </div>
        </div>
      )}
    </div>
  );
}
