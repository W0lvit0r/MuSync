import { useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { useCharacterList } from "@/hooks/useCharacterList";
import CharacterImportPanel from "./CharacterImportPanel";
import { buildMulticlassLine } from "./abilitiesSavingThrowsUtils";

export default function CharacterSelectorView() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();
  const navigate = useNavigate();
  const { characters, loading, error, importing, importError, importCharacter } =
    useCharacterList(Number(campaignId));
  const [showImport, setShowImport] = useState(false);

  const base = `/charactersheet/${campaignId}/${isOwner}`;

  async function handleImport(file: File) {
    const imported = await importCharacter(file);
    if (imported) navigate(`${base}/${imported.id}`);
  }

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Characters</h1>
          <p className="mt-0.5 text-sm text-gray-500">Campaign #{campaignId}</p>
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
      ) : (
        <div className="flex flex-1 flex-col items-center gap-8 px-8 py-10">
          {characters.length === 0 ? (
            <p className="text-gray-500">No characters yet.</p>
          ) : (
            <div className="flex flex-wrap justify-center gap-6">
              {characters.map((c) => (
                <button
                  key={c.id}
                  onClick={() => navigate(`${base}/${c.id}`)}
                  className="flex h-32 w-56 flex-col items-center justify-center gap-1 border border-black bg-[#151515] px-3 text-center text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.05),inset_0_-2px_0_rgba(0,0,0,0.7)] transition hover:bg-[#1E1E1E] hover:shadow-[inset_0_1px_0_rgba(255,255,255,0.08)]"
                >
                  <span className="text-lg tracking-wide">{c.name}</span>
                  <span className="text-sm text-gray-400">{c.species}</span>
                  <span className="text-sm text-gray-500">
                    {buildMulticlassLine(c.classes)}
                  </span>
                  <span className="text-xs text-gray-600">
                    Level {c.classes.reduce((sum, k) => sum + k.level, 0)}
                  </span>
                </button>
              ))}
            </div>
          )}

          <div className="flex gap-3">
            <button
              onClick={() => setShowImport((v) => !v)}
              className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
            >
              Import
            </button>
            <button
              onClick={() => navigate(`${base}/new`)}
              className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
            >
              Create
            </button>
          </div>

          {showImport && (
            <CharacterImportPanel
              importing={importing}
              importError={importError}
              onImport={handleImport}
            />
          )}
        </div>
      )}
    </div>
  );
}
