import { ALL_DIE_TYPES, DieType } from "@/types/PotionCraftTypes";
import { TeamUpParticipantDTO } from "@/types/TeamUpTypes";

const ALL_BONUSES = [0, 1, 2, 3, 4, 5];

interface TeamUpParticipantRowProps {
  participant: TeamUpParticipantDTO;
  isHighest: boolean;
  editable: boolean;
  die: DieType;
  bonus: number;
  onDieChange: (die: DieType) => void;
  onBonusChange: (bonus: number) => void;
}

export default function TeamUpParticipantRow({
  participant,
  isHighest,
  editable,
  die,
  bonus,
  onDieChange,
  onBonusChange,
}: TeamUpParticipantRowProps) {
  return (
    <div
      className={`flex items-center justify-between gap-3 border px-3 py-2 ${
        isHighest
          ? "border-emerald-700 bg-emerald-950/40"
          : "border-[#1E1E1E] bg-[#111111]"
      }`}
    >
      <span className="w-32 shrink-0 truncate text-sm text-[#EDEDED]">
        {participant.name}
      </span>

      {editable ? (
        <div className="flex items-center gap-2">
          <select
            value={die}
            onChange={(e) => onDieChange(e.target.value as DieType)}
            className="border border-[#2A2A2A] bg-[#0B0B0B] px-2 py-1 text-xs text-[#EDEDED]"
          >
            {ALL_DIE_TYPES.map((type) => (
              <option key={type} value={type}>
                {type}
              </option>
            ))}
          </select>
          <select
            value={bonus}
            onChange={(e) => onBonusChange(Number(e.target.value))}
            className="border border-[#2A2A2A] bg-[#0B0B0B] px-2 py-1 text-xs text-[#EDEDED]"
          >
            {ALL_BONUSES.map((value) => (
              <option key={value} value={value}>
                +{value}
              </option>
            ))}
          </select>
        </div>
      ) : (
        <span className="flex-1" />
      )}

      <span
        className={`w-10 shrink-0 text-right text-lg tracking-wide ${
          isHighest ? "text-emerald-400" : "text-[#EDEDED]"
        }`}
      >
        {participant.lastRoll === null ? "-" : participant.lastRoll}
      </span>
    </div>
  );
}
