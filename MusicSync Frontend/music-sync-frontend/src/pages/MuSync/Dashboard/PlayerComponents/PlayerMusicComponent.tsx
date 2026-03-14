import { useState } from "react";
import { useSimplePlaylistAudioPlayer } from "../Websocket/useSimplePlaylistAudioPlayer";

interface Props {
  playing: string | null;
  musicPlayer: ReturnType<typeof useSimplePlaylistAudioPlayer>;
}

export function PlayerMusicComponent({ playing, musicPlayer }: Props) {
  const [volume, setVolume] = useState<number>(0.2);

  const handleVolumeChange = (value: number) => {
    setVolume(value);
    musicPlayer.audioRef.current.volume = value; // 🔊 Local volume change
  };

  return (
    <div className="flex h-full w-full flex-col justify-center border-4 border-black bg-[#0B0B0B]">
      <div className="select-none truncate pb-6 text-center text-[30px] text-[#EDEDED]">
        {playing ?? "Nothing currently playing"}
      </div>
      <div>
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
    </div>
  );
}
