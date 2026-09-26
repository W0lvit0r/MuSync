import { SpeciesDTO, isReadOnlySpecies } from "@/types/SpeciesTypes";

export interface SpeciesListProps {
  species: SpeciesDTO[];
  selectedId: number | null;
  onSelect: (speciesId: number) => void;
  onCreate: () => void;
}

function Row({ s, depth, selectedId, onSelect }: { s: SpeciesDTO; depth: number; selectedId: number | null; onSelect: (id: number) => void }) {
  return (
    <button
      onClick={() => onSelect(s.id)}
      // The accessible name is the species' name alone, not "Elf SRD".
      aria-label={s.name}
      className={`flex w-full items-center justify-between py-1.5 pr-3 text-left text-sm transition hover:bg-[#1A1A1A] ${
        selectedId === s.id ? "bg-[#1A1A1A] text-[#EDEDED]" : "text-gray-400"
      }`}
      style={{ paddingLeft: `${12 + depth * 16}px` }}
    >
      <span>{s.name}</span>
      {isReadOnlySpecies(s) && <span className="text-[10px] tracking-wide text-gray-600">SRD</span>}
    </button>
  );
}

// Parents with their subspecies indented, then top-level leaves (A4 order).
export default function SpeciesList({ species, selectedId, onSelect, onCreate }: SpeciesListProps) {
  return (
    <div className="w-72 border-r border-[#1E1E1E] py-4">
      <div className="mb-3 px-3">
        <button
          onClick={onCreate}
          className="w-full border border-[#2A2A2A] bg-[#151515] px-3 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
        >
          + Create Species
        </button>
      </div>
      {species.length === 0 && <p className="px-3 text-xs text-gray-500">No species yet.</p>}
      {species.map((top) => (
        <div key={top.id}>
          <Row s={top} depth={0} selectedId={selectedId} onSelect={onSelect} />
          {top.subspecies.map((sub) => (
            <Row key={sub.id} s={sub} depth={1} selectedId={selectedId} onSelect={onSelect} />
          ))}
        </div>
      ))}
    </div>
  );
}
