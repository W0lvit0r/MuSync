import { OnlinePlayerDTO } from "@/types/PresenceTypes";
import PlayerBoardList from "./PlayerBoardList";

interface PlayerBoardPanelProps {
  players: OnlinePlayerDTO[];
  onUnpin: () => void;
}

export default function PlayerBoardPanel({
  players,
  onUnpin,
}: PlayerBoardPanelProps) {
  return (
    <div className="w-56 shrink-0 border border-black bg-[#111111] text-[#EDEDED] shadow-[inset_0_2px_4px_rgba(0,0,0,0.6)]">
      <div className="flex items-center justify-between border-b border-black bg-[#1E1E1E] px-3 py-2 text-sm tracking-wide shadow-[inset_0_-1px_0_rgba(0,0,0,0.8)]">
        <span>Players Online</span>
        <button
          onClick={onUnpin}
          title="Unpin"
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          ⇱
        </button>
      </div>
      <PlayerBoardList players={players} />
    </div>
  );
}
