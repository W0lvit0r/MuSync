import { OnlinePlayerDTO } from "@/types/PresenceTypes";

interface PlayerSelectionListProps {
  players: OnlinePlayerDTO[];
  selectedIds: number[];
  onToggle: (userId: number) => void;
}

// Checklist of players the DM can select/deselect for the possible-dates
// search (MUSYNC-71), e.g. deselecting everyone but two players to plan a
// duo session. Selection changes are read by the parent to re-trigger the
// possible-dates query (MUSYNC-72).
//
// NOTE: sourced from the presence roster (online campaign members), since
// the Scheduling API has no endpoint returning hydrated campaign members
// (contract open item #4) — flag back if the DM needs to also select
// currently-offline players.
export default function PlayerSelectionList({
  players,
  selectedIds,
  onToggle,
}: PlayerSelectionListProps) {
  return (
    <div className="w-full max-w-xs border border-[#1E1E1E] bg-[#111111] p-4">
      <p className="mb-2 text-sm tracking-wide text-gray-400">
        Consider players
      </p>
      {players.length === 0 ? (
        <p className="text-xs text-gray-600">No players online.</p>
      ) : (
        players.map((player) => (
          <label
            key={player.userId}
            className="flex items-center gap-2 border-b border-[#1E1E1E] py-1.5 text-sm text-[#EDEDED] last:border-b-0"
          >
            <input
              type="checkbox"
              checked={selectedIds.includes(player.userId)}
              onChange={() => onToggle(player.userId)}
            />
            {player.name}
          </label>
        ))
      )}
    </div>
  );
}
