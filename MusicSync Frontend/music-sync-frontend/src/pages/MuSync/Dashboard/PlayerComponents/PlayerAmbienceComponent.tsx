import { useState } from "react";
import { useAmbienceMultiAudio } from "../Websocket/useAmbienceMultiAudio";

interface Props {
  playing: (string | null)[];
  ambiencePlayer: ReturnType<typeof useAmbienceMultiAudio>;
}

export function PlayerAmbienceComponent({ playing, ambiencePlayer }: Props) {
  const [volumes, setVolumes] = useState<number[]>([0.2, 0.2]);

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
    <div className="flex h-full w-full flex-col">
      {playing.map((name, index) => (
        <div
          key={index}
          className="flex h-[50%] w-full flex-col justify-center border-4 border-black bg-[#0B0B0B]"
        >
          <div className="select-none truncate pb-6 text-center text-[30px] text-[#EDEDED]">
            {name ?? "Nothing currently playing"}
          </div>
          <div>
            <input
              type="range"
              min={0}
              max={1}
              step={0.01}
              value={volumes[index]}
              onChange={(e) =>
                handleVolumeChange(index, Number(e.target.value))
              }
              className="w-full"
            />
          </div>
        </div>
      ))}
    </div>
  );
}
