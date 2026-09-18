import { Hexagon } from "../Hexagon";

// Fill color for an available use. Deliberately its own violet, not the
// proficiency blue (#3B82F6, skillPanelsUtils' proficiencyFillColor for
// both HALF and FULL) or the expertise amber (#EAB308) -- a one-use
// Feature used to draw a single full blue hexagon pixel-identical to a
// FULL-proficiency skill marker just above it in the skills grid. Violet
// reads as its own glyph against the dark palette without being confused
// for either (fix round 2, requester's call).
const USE_FILL_COLOR = "#8B5CF6";

interface UseHexagonsProps {
  featureMaxUses: number | null;
}

// Draws one full hexagon per available use of a limited-use Feature. Purely
// a count display -- nothing tracks how many of those uses are spent (no
// row carries that data in this epic), so every hexagon is always full and
// none of them are interactive.
export default function UseHexagons({ featureMaxUses }: UseHexagonsProps) {
  if (featureMaxUses === null) return null;

  return (
    <div className="flex items-center gap-1" data-testid="use-hexagons">
      {Array.from({ length: featureMaxUses }, (_, index) => (
        <Hexagon key={index} fraction={1} fillColor={USE_FILL_COLOR} data-testid="use-hexagon" />
      ))}
    </div>
  );
}
