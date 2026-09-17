import { cn } from "@/lib/utils";
import { Rarity, RARITY_LABELS } from "@/types/InventoryTypes";

const BADGE = "shrink-0 border px-1.5 py-0.5 text-[10px] uppercase tracking-wide";

const RARITY_CLASSES: Record<Rarity, string> = {
  COMMON: "border-gray-600 text-gray-400",
  UNCOMMON: "border-green-800 text-green-400",
  RARE: "border-blue-800 text-blue-400",
  VERY_RARE: "border-purple-800 text-purple-400",
  LEGENDARY: "border-orange-800 text-orange-400",
  ARTIFACT: "border-red-800 text-red-400",
  UNKNOWN: "border-gray-700 text-gray-500",
  VARIES: "border-gray-700 text-gray-500",
};

export function RarityBadge({ rarity }: { rarity: Rarity }) {
  return <span className={cn(BADGE, RARITY_CLASSES[rarity])}>{RARITY_LABELS[rarity]}</span>;
}

export function AttunementBadge() {
  return <span className={cn(BADGE, "border-amber-800 text-amber-400")}>Requires attunement</span>;
}

export function SourceBadge({ global }: { global: boolean }) {
  return (
    <span
      className={cn(
        BADGE,
        global ? "border-gray-700 text-gray-500" : "border-indigo-800 text-indigo-400",
      )}
    >
      {global ? "Global" : "Campaign"}
    </span>
  );
}
