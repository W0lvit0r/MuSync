import { useId } from "react";
import type { SVGProps } from "react";

// Shared geometry: a hexagon slightly taller than wide, matching the shape
// SkillPanels originally drew for its proficiency indicators. UseHexagons
// (Battle-View) reuses the same shape at full fill.
export const HEX_POINTS = "10,1 18,5.5 18,14.5 10,19 2,14.5 2,5.5";

interface HexagonProps extends Omit<SVGProps<SVGSVGElement>, "viewBox" | "width" | "height"> {
  // 0 (empty) to 1 (full). Anything <= 0 renders only the outline.
  fraction: number;
  fillColor?: string;
}

// The outlined hexagon with a fraction of it filled in, via a clip path.
// Purely presentational -- callers decide the fraction and fill color, and
// may pass through arbitrary svg props (e.g. data-testid) on the root <svg>.
export function Hexagon({ fraction, fillColor, className, ...rest }: HexagonProps) {
  const clipId = useId();

  return (
    <svg
      width="18"
      height="18"
      viewBox="0 0 20 20"
      className={className ?? "shrink-0"}
      {...rest}
    >
      <polygon points={HEX_POINTS} fill="none" stroke="#6B7280" strokeWidth="1.5" />
      {fraction > 0 && (
        <>
          <clipPath id={clipId}>
            <rect x="0" y="0" width={20 * fraction} height="20" />
          </clipPath>
          <polygon points={HEX_POINTS} fill={fillColor} clipPath={`url(#${clipId})`} />
        </>
      )}
    </svg>
  );
}
