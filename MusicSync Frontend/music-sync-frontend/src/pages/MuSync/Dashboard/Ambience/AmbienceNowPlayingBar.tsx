import { useState } from "react";
import { useAmbienceMultiAudio } from "../Websocket/useAmbienceMultiAudio";

interface Props {
  onStop: (sound: string) => void;
  playing: (string | null)[];
  ambiencePlayer: ReturnType<typeof useAmbienceMultiAudio>;
}

export function AmbienceNowPlayingBar({
  onStop,
  playing,
  ambiencePlayer,
}: Props) {
  const [volumes, setVolumes] = useState<number[]>([0.2, 0.2]);

  const handleRightClick = (e: React.MouseEvent, index: number) => {
    e.preventDefault();
    // e.g. stop, replace, show menu, etc.
    const player = ambiencePlayer.players[index];
    const title = player.playingSongRef.current?.title;
    if (title) {
      onStop(title);
    }
  };

  const handleVolumeChange = (index: number, value: number) => {
    setVolumes((prev) => {
      const copy = [...prev];
      copy[index] = value;
      return copy;
    });

    const player = ambiencePlayer.players[index];
    if (player) {
      player.audioRef.current.volume = value; // 🔊 Local volume change
    }
  };

  return (
    <div className="grid h-full w-full grow grid-cols-2 place-content-center border-2 border-black bg-[#0B0B0B]">
      {playing.map((name, index) => (
        <div
          key={index}
          className="flex w-full flex-col justify-center bg-[#0B0B0B]"
        >
          <div
            onContextMenu={(e) => handleRightClick(e, index)}
            className="cursor-pointer select-none truncate text-center text-[#EDEDED]"
          >
            {name ?? "—"}
          </div>

          <input
            type="range"
            min={0}
            max={1}
            step={0.01}
            value={volumes[index]}
            onChange={(e) => handleVolumeChange(index, Number(e.target.value))}
            className="w-full"
          />
        </div>
      ))}
    </div>
  );
}
