import { useState } from "react";
import { SpeciesDTO, SpeciesEntryDTO, leafSpecies } from "@/types/SpeciesTypes";

export interface SpeciesAssignmentProps {
  entries: SpeciesEntryDTO[];
  species: SpeciesDTO[];
  onAssign: (characterId: number, speciesId: number | null) => Promise<void>;
  loading?: boolean;
  error?: string | null;
}

const SELECT =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none disabled:opacity-40";

// DM-side linking of every character to a leaf species (D9). Saves on
// change, like ClassEntryAssignment. The ability shown was chosen by the
// server when the link was set (D11).
export default function SpeciesAssignment({ entries, species, onAssign, loading, error }: SpeciesAssignmentProps) {
  const [savingId, setSavingId] = useState<number | null>(null);
  const [saveError, setSaveError] = useState<string | null>(null);
  const leaves = leafSpecies(species);

  async function handleChange(characterId: number, value: string) {
    setSaveError(null);
    setSavingId(characterId);
    try {
      await onAssign(characterId, value === "" ? null : Number(value));
    } catch (err) {
      setSaveError((err as Error).message);
    } finally {
      setSavingId(null);
    }
  }

  return (
    <div className="mx-8 mb-6 border border-[#1E1E1E] px-4 py-3">
      <h3 className="mb-2 text-sm tracking-wide text-[#EDEDED]">Character species</h3>
      {loading ? (
        <p className="text-xs text-gray-500">Loading...</p>
      ) : error ? (
        <p className="text-xs text-red-500">{error}</p>
      ) : entries.length === 0 ? (
        <p className="text-xs text-gray-500">No characters in this campaign yet.</p>
      ) : (
        <div className="flex flex-col gap-2">
          {entries.map((entry) => {
            const name = entry.characterName ?? "Unnamed character";
            // A link the tree doesn't list (stale tree) still gets an option.
            const missingLink = entry.speciesId !== null && !leaves.some((l) => l.species.id === entry.speciesId);
            return (
              <div key={entry.characterId} className="flex flex-wrap items-center gap-3 text-sm">
                <span className="w-48 truncate text-gray-400">{name}</span>
                <select
                  aria-label={`Species for ${name}`}
                  value={entry.speciesId ?? ""}
                  disabled={savingId === entry.characterId}
                  onChange={(e) => handleChange(entry.characterId, e.target.value)}
                  className={SELECT}
                >
                  <option value="">— none —</option>
                  {leaves.map(({ species: leaf, label }) => (
                    <option key={leaf.id} value={leaf.id}>
                      {label}
                    </option>
                  ))}
                  {missingLink && (
                    <option value={entry.speciesId!}>{entry.linkedSpeciesName ?? `Species #${entry.speciesId}`}</option>
                  )}
                </select>
                {entry.speciesId === null && entry.species && (
                  <span className="text-xs text-gray-500">Imported: {entry.species}</span>
                )}
                {entry.speciesId !== null && entry.speciesSpellcastingAbility && (
                  <span className="text-xs text-gray-500">Spellcasting: {entry.speciesSpellcastingAbility}</span>
                )}
              </div>
            );
          })}
        </div>
      )}
      {saveError && <p className="mt-2 text-xs text-red-500">{saveError}</p>}
    </div>
  );
}
