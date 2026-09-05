import { useCallback, useRef, useState } from "react";
import { OnlinePlayerDTO } from "@/types/PresenceTypes";
import PlayerBoardList from "./PlayerBoardList";

interface FloatingPlayerBoardProps {
  players: OnlinePlayerDTO[];
  onClose: () => void;
  onPin: () => void;
}

export default function FloatingPlayerBoard({
  players,
  onClose,
  onPin,
}: FloatingPlayerBoardProps) {
  const [position, setPosition] = useState({ top: 96, left: 96 });
  const dragOffset = useRef<{ x: number; y: number } | null>(null);

  const handlePointerMove = useCallback((e: PointerEvent) => {
    if (!dragOffset.current) return;
    setPosition({
      left: e.clientX - dragOffset.current.x,
      top: e.clientY - dragOffset.current.y,
    });
  }, []);

  const handlePointerUp = useCallback(() => {
    dragOffset.current = null;
    window.removeEventListener("pointermove", handlePointerMove);
    window.removeEventListener("pointerup", handlePointerUp);
  }, [handlePointerMove]);

  function handlePointerDown(e: React.PointerEvent<HTMLDivElement>) {
    dragOffset.current = {
      x: e.clientX - position.left,
      y: e.clientY - position.top,
    };
    window.addEventListener("pointermove", handlePointerMove);
    window.addEventListener("pointerup", handlePointerUp);
  }

  return (
    <div
      className="fixed z-50 w-56 border border-black bg-[#111111] text-[#EDEDED] shadow-[0_4px_16px_rgba(0,0,0,0.8)]"
      style={{ top: position.top, left: position.left }}
    >
      <div
        onPointerDown={handlePointerDown}
        className="flex cursor-move items-center justify-between border-b border-black bg-[#1E1E1E] px-3 py-2 text-sm tracking-wide shadow-[inset_0_-1px_0_rgba(0,0,0,0.8)]"
      >
        <span>Players Online</span>
        <div className="flex gap-2">
          <button
            onClick={onPin}
            title="Pin to Homepage"
            className="text-gray-500 transition hover:text-[#EDEDED]"
          >
            ⇲
          </button>
          <button
            onClick={onClose}
            title="Close"
            className="text-gray-500 transition hover:text-[#EDEDED]"
          >
            ✕
          </button>
        </div>
      </div>
      <PlayerBoardList players={players} />
    </div>
  );
}
