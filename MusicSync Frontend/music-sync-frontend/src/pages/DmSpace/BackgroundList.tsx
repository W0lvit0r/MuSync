import { BackgroundSummaryDTO, isReadOnlyBackground } from "@/types/BackgroundsTypes";

export interface BackgroundListProps {
  backgrounds: BackgroundSummaryDTO[];
  selectedId: number | null;
  onSelect: (backgroundId: number) => void;
  onCreate: () => void;
}

// Global (SRD) backgrounds first, then the campaign's, each alphabetical.
function ordered(backgrounds: BackgroundSummaryDTO[]): BackgroundSummaryDTO[] {
  return [...backgrounds].sort((a, b) => Number(b.global) - Number(a.global) || a.name.localeCompare(b.name));
}

export default function BackgroundList({ backgrounds, selectedId, onSelect, onCreate }: BackgroundListProps) {
  return (
    <div className="w-72 border-r border-[#1E1E1E] py-4">
      <div className="mb-3 px-3">
        <button
          onClick={onCreate}
          className="w-full border border-[#2A2A2A] bg-[#151515] px-3 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
        >
          + Create Background
        </button>
      </div>
      {backgrounds.length === 0 && <p className="px-3 text-xs text-gray-500">No backgrounds yet.</p>}
      {ordered(backgrounds).map((b) => (
        <button
          key={b.id}
          onClick={() => onSelect(b.id)}
          // The accessible name is the background's name alone, not "Acolyte SRD".
          aria-label={b.name}
          className={`flex w-full items-center justify-between py-1.5 pl-3 pr-3 text-left text-sm transition hover:bg-[#1A1A1A] ${
            selectedId === b.id ? "bg-[#1A1A1A] text-[#EDEDED]" : "text-gray-400"
          }`}
        >
          <span>{b.name}</span>
          {isReadOnlyBackground(b) && <span className="text-[10px] tracking-wide text-gray-600">SRD</span>}
        </button>
      ))}
    </div>
  );
}
