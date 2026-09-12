// DefenseTypes/Defendables arrive as SCREAMING_SNAKE (e.g. "MAGICAL_SLEEP") --
// this renders them as "Magical Sleep" for display.
export function formatEnumLabel(value: string): string {
  return value
    .split("_")
    .map((word) => word.charAt(0) + word.slice(1).toLowerCase())
    .join(" ");
}

export interface MovementSpeeds {
  walkingSpeed: number;
  climbingSpeed: number;
  swimmingSpeed: number;
  flyingSpeed: number;
  burrowingSpeed: number;
}

export interface MovementEntry {
  label: string;
  speed: number;
}

// Per MUSYNC-105's AC: only non-zero movement types are shown, in a fixed
// walking/climbing/swimming/flying/burrowing order.
export function buildMovementEntries(speeds: MovementSpeeds): MovementEntry[] {
  const entries: MovementEntry[] = [
    { label: "Walking", speed: speeds.walkingSpeed },
    { label: "Climbing", speed: speeds.climbingSpeed },
    { label: "Swimming", speed: speeds.swimmingSpeed },
    { label: "Flying", speed: speeds.flyingSpeed },
    { label: "Burrowing", speed: speeds.burrowingSpeed },
  ];
  return entries.filter((entry) => entry.speed !== 0);
}
