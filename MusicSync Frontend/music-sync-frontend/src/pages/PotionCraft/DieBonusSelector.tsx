import { ALL_DIE_TYPES, DieType } from "@/types/PotionCraftTypes";

const ALL_BONUSES = [0, 1, 2, 3, 4, 5];

interface DieBonusSelectorProps {
  die: DieType;
  bonus: number;
  onDieChange: (die: DieType) => void;
  onBonusChange: (bonus: number) => void;
}

export default function DieBonusSelector({
  die,
  bonus,
  onDieChange,
  onBonusChange,
}: DieBonusSelectorProps) {
  return (
    <div className="flex items-center justify-end gap-3 border-b border-[#1E1E1E] bg-[#0B0B0B] px-8 py-3">
      <label className="text-xs tracking-wide text-gray-500">
        Die
        <select
          value={die}
          onChange={(e) => onDieChange(e.target.value as DieType)}
          className="ml-2 border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
        >
          {ALL_DIE_TYPES.map((type) => (
            <option key={type} value={type}>
              {type}
            </option>
          ))}
        </select>
      </label>

      <label className="text-xs tracking-wide text-gray-500">
        Bonus
        <select
          value={bonus}
          onChange={(e) => onBonusChange(Number(e.target.value))}
          className="ml-2 border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
        >
          {ALL_BONUSES.map((value) => (
            <option key={value} value={value}>
              +{value}
            </option>
          ))}
        </select>
      </label>
    </div>
  );
}
