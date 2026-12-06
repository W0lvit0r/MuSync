import { OnlinePlayerDTO } from "@/types/PresenceTypes";

interface PlayerBoardListProps {
  players: OnlinePlayerDTO[];
}

export default function PlayerBoardList({ players }: PlayerBoardListProps) {
  if (players.length === 0) {
    return <p className="px-4 py-3 text-sm text-gray-500">No one online.</p>;
  }

  return (
    <ul className="flex flex-col gap-1 px-4 py-3">
      {players.map((player) => (
        <li
          key={player.userId}
          className="flex items-center justify-between border-b border-[#1E1E1E] py-2 text-sm text-[#EDEDED] last:border-b-0"
        >
          <span>{player.name}</span>
          {player.dungeonMaster && (
            <span className="ml-2 shrink-0 border border-[#3A3A3A] bg-[#1E1E1E] px-1.5 py-0.5 text-[10px] tracking-wide text-gray-400">
              DM
            </span>
          )}
        </li>
      ))}
    </ul>
  );
}
