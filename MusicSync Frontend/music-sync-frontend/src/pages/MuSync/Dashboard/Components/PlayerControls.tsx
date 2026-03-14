import pauseIcon from "@/assets/pause.png";
import playIcon from "@/assets/play-button.png";
import skipIcon from "@/assets/next-button.png";
import previousIcon from "@/assets/skip-previous.png";
import { useState } from "react";
import { usePlaylistAudioPlayer } from "../Websocket/usePlaylistAudioPlayer";

interface PlayerControlsProps {
  isPlaying: boolean;
  onPlayPause: () => void;
  onNext: () => void;
  onPrev: () => void;
  currentTitle?: string | null;
  currentArtist?: string | null;
  musicPlayer: ReturnType<typeof usePlaylistAudioPlayer>;
}

export default function PlayerControls({
  isPlaying,
  onPlayPause,
  onNext,
  onPrev,
  currentTitle = "—",
  currentArtist = "",
  musicPlayer,
}: PlayerControlsProps) {
  const [volume, setVolume] = useState<number>(0.2);

  const handleVolumeChange = (value: number) => {
    setVolume(value);
    musicPlayer.audioRef.current.volume = value; // 🔊 Local volume change
  };

  const buildTitle = () => {
    const suffix = isPlaying ? (
      <img
        src={pauseIcon}
        alt="PAUSE"
        className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
      />
    ) : (
      <img
        src={playIcon}
        alt="PLAY"
        className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
      />
    );

    return (
      <span className="flex items-center gap-2 text-[30px]">
        {currentTitle}
        {suffix}
      </span>
    );
  };

  return (
    <div>
      <div className="flex h-full w-full border-4 border-black bg-[#0E0E0E]">
        <div className="flex h-[80px] w-full items-center">
          {/* ⏮ PREVIOUS */}
          <div className="flex h-full w-20 text-center">
            <button
              onClick={onPrev}
              className="h-full w-full border-r-4 border-black bg-[#0E0E0E] text-[#EDEDED] transition-colors hover:bg-[#1E1E1E]"
            >
              <img
                src={previousIcon}
                alt="PREVIOUS"
                className="pointer-events-none h-10 w-10 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
              />
            </button>
          </div>

          {/* 🎵 TRACK INFO + PLAY */}
          <div className="grid grow grid-rows-2 place-content-center items-center gap-1 text-center">
            <div
              className="text-center text-lg tracking-wide text-white"
              onClick={onPlayPause}
            >
              {currentTitle ? buildTitle() : "----------"}
            </div>
            <div>
              {currentArtist && (
                <div className="text-sm text-gray-400">by {currentArtist} </div>
              )}
            </div>
          </div>

          {/* ⏭ NEXT */}
          <div className="flex h-full w-20 text-center">
            <button
              onClick={onNext}
              className="h-full w-full border-l-4 border-black bg-[#0E0E0E] text-[#EDEDED] transition-colors hover:bg-[#1E1E1E]"
            >
              <img
                src={skipIcon}
                alt="SKIP"
                className="pointer-events-none h-10 w-10 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
              />
            </button>
          </div>
        </div>
      </div>
      <div className="h-[80px] grow place-content-center border-2 border-black bg-[#0B0B0B] px-4">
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
    </div>
  );
}
