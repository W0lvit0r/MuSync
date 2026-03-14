import { useState } from "react";
import { useSoundboardMultiAudio } from "../Websocket/useSoundboardMultiAudio";

interface Props {
  soundboardPlayer: ReturnType<typeof useSoundboardMultiAudio>;
}

export function SoundboardNowPlayingBar({ soundboardPlayer }: Props) {
  const [volume, setVolume] = useState<number>(0.2);

  const handleVolumeChange = (value: number) => {
    setVolume(value);

    soundboardPlayer.players.forEach(
      (player) => (player.audioRef.current.volume = value),
    ); // 🔊 Local volume change
  };

  return (
    <div className="h-full grow place-content-center border-2 border-black bg-[#0B0B0B] px-4">
      <input
        type="range"
        min={0}
        max={1}
        step={0.01}
        value={volume}
        onChange={(e) => handleVolumeChange(Number(e.target.value))}
        className="h-2 w-full cursor-pointer appearance-none bg-transparent p-0 accent-gray-400"
      />
    </div>
  );
}
