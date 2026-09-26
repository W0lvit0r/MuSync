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
  // Task 8: state-driven. Mirrors useFormula's resolveMaxUses contract --
  // a number draws that many hexagons; null means unlimited uses AT THIS
  // LEVEL (a useRow with maxUses: null) and draws an infinity glyph instead
  // of hexagons; undefined means the Feature has no uses concept at all and
  // draws nothing, same as the pre-Task-8 "no counter" row.
  max: number | null | undefined;
  // How many of `max` are currently spent. Ignored when max is null/undefined.
  used: number;
}

// Draws one hexagon per available use of a limited-use Feature, filled from
// the left: max - used stay full, the rest render outline-only. Purely a
// display -- clicking a hexagon spends nothing; AbilityRow's Use button is
// the spend mechanism, and the "+" beside this component is the refund one.
export default function UseHexagons({ max, used }: UseHexagonsProps) {
  if (max === undefined) return null;

  if (max === null) {
    return (
      <div className="flex items-center gap-1" data-testid="use-hexagons">
        <span
          data-testid="use-infinity"
          aria-label="unlimited uses"
          className="text-sm leading-none text-[#8B5CF6]"
        >
          ∞
        </span>
      </div>
    );
  }

  if (max === 0) return null;

  // Clamped: `used` is the hook's own optimistic running total and should
  // never legitimately exceed `max` (the Use button disables once remaining
  // < cost), but a stale/racy render must not draw a negative fill count.
  const remaining = Math.max(0, Math.min(max, max - used));

  return (
    <div className="flex items-center gap-1" data-testid="use-hexagons">
      {Array.from({ length: max }, (_, index) => (
        <Hexagon
          key={index}
          fraction={index < remaining ? 1 : 0}
          fillColor={USE_FILL_COLOR}
          data-testid="use-hexagon"
        />
      ))}
    </div>
  );
}
