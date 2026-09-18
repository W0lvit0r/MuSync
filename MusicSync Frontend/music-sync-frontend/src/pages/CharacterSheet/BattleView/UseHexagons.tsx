import { Hexagon } from "../Hexagon";

// Fill color for an available use. Reuses the same blue SkillPanels uses for
// a fully-filled proficiency hexagon, since both mean "fully available".
const USE_FILL_COLOR = "#3B82F6";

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
