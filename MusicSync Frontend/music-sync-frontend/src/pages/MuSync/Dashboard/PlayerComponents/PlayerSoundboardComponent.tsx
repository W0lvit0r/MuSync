import { useState } from "react";
import { useSoundboardMultiAudio } from "../Websocket/useSoundboardMultiAudio";

interface Props {
  soundboardPlayer: ReturnType<typeof useSoundboardMultiAudio>;
}

export function PlayerSoundboardComponent({ soundboardPlayer }: Props) {
  const [volume, setVolume] = useState<number>(0.2);

  const handleVolumeChange = (value: number) => {
    setVolume(value);

    soundboardPlayer.players.forEach(
      (player) => (player.audioRef.current.volume = value),
    );
  };

  return (
    <div className="flex h-full w-full flex-col justify-center border-4 border-black bg-[#0B0B0B]">
      <input
        type="range"
        min={0}
        max={1}
        step={0.01}
        value={volume}
        onChange={(e) => handleVolumeChange(Number(e.target.value))}
        className="w-full"
      />
    </div>
  );
}
