import { CharacterFeatDTO } from "@/types/FeatsTypes";
import { featDisplayName, featPicksText } from "./featsSectionUtils";

interface FeatsSectionProps {
  feats: CharacterFeatDTO[];
}

// Feats D18/D19: read-only. Picks are shown, never applied; a feat's actions
// and conditions appear in the existing sections.
export default function FeatsSection({ feats }: FeatsSectionProps) {
  return (
    <div className="w-full max-w-2xl">
      <h3 className="mb-2 text-sm tracking-wide text-gray-400">Feats</h3>
      <div data-testid="feats-list" className="flex flex-col gap-1 text-sm">
        {feats.length === 0 ? (
          <span className="text-gray-600">No feats.</span>
        ) : (
          feats.map((feat) => (
            <div key={feat.id} data-testid={`feat-${feat.id}`}>
              <span>{featDisplayName(feat)}</span>
              {feat.picks.length > 0 && <span className="text-gray-400">{`: ${featPicksText(feat.picks)}`}</span>}
              {!feat.linked && (
                <span className="ml-2 border border-[#2A2A2A] px-1.5 py-0.5 text-[10px] tracking-wide text-gray-500">
                  unlinked
                </span>
              )}
            </div>
          ))
        )}
      </div>
    </div>
  );
}
