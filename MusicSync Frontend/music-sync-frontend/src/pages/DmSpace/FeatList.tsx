import { FeatSummaryDTO, isReadOnlyFeat } from "@/types/FeatsTypes";

export interface FeatListProps {
  feats: FeatSummaryDTO[];
  selectedId: number | null;
  onSelect: (featId: number) => void;
  onCreate: () => void;
}

// Global (SRD) feats first, then the campaign's, each alphabetical.
function ordered(feats: FeatSummaryDTO[]): FeatSummaryDTO[] {
  return [...feats].sort((a, b) => Number(b.global) - Number(a.global) || a.name.localeCompare(b.name));
}

export default function FeatList({ feats, selectedId, onSelect, onCreate }: FeatListProps) {
  return (
    <div className="w-72 border-r border-[#1E1E1E] py-4">
      <div className="mb-3 px-3">
        <button
          onClick={onCreate}
          className="w-full border border-[#2A2A2A] bg-[#151515] px-3 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
        >
          + Create Feat
        </button>
      </div>
      {feats.length === 0 && <p className="px-3 text-xs text-gray-500">No feats yet.</p>}
      {ordered(feats).map((f) => (
        <button
          key={f.id}
          onClick={() => onSelect(f.id)}
          // The accessible name is the feat's name alone, not "Alert SRD".
          aria-label={f.name}
          className={`flex w-full items-center justify-between py-1.5 pl-3 pr-3 text-left text-sm transition hover:bg-[#1A1A1A] ${
            selectedId === f.id ? "bg-[#1A1A1A] text-[#EDEDED]" : "text-gray-400"
          }`}
        >
          <span>{f.name}</span>
          {isReadOnlyFeat(f) && <span className="text-[10px] tracking-wide text-gray-600">SRD</span>}
        </button>
      ))}
    </div>
  );
}
