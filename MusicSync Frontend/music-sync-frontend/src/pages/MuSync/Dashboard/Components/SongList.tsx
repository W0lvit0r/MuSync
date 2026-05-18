import { MusicTrackDTO } from "@/types/MusicTypes";
import playIcon from "@/assets/play-button.png";
import shuffleIcon from "@/assets/shuffle.png";

interface SongListProps {
  songs: MusicTrackDTO[];
  currentSong: MusicTrackDTO | null;
  onPlay: (song: MusicTrackDTO, randomized: boolean) => void;
}

export default function SongList({
  songs,
  currentSong,
  onPlay,
}: SongListProps) {
  return (
    <div className="max-h-[60vh] overflow-y-auto border border-black bg-[#0B0B0B] p-3 shadow-[inset_0_1px_0_rgba(255,255,255,0.04)]">
      {songs.map((song) => {
        const isActive = currentSong?.id === song.id;

        return (
          <div
            key={song.id}
            className={`mb-2 flex h-14 cursor-pointer items-center border border-black transition-colors ${
              isActive
                ? "bg-[#2F2F2F] shadow-[inset_0_-2px_0_rgba(0,0,0,0.7)]"
                : "bg-[#111111] hover:bg-[#1E1E1E]"
            } `}
          >
            {/* Song Title */}
            <div className="h-full grow content-center truncate">
              <div className="grid-rows grid grow text-center">
                <span className="text-lg">{song.title}</span>
                <span className="text-m text-gray-500">{song.artist}</span>
              </div>
            </div>

            {/* Controls */}
            <div className="flex h-full gap-2">
              <button
                onClick={() => onPlay(song, false)}
                className="flex h-full w-14 items-center justify-center border border-black bg-[#111111] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
              >
                <img
                  src={playIcon}
                  alt="Play"
                  className="pointer-events-none brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
                />
              </button>

              <button
                onClick={() => onPlay(song, true)}
                className="flex h-full w-14 items-center justify-center border border-black bg-[#111111] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
              >
                <img
                  src={shuffleIcon}
                  alt="Shuffle"
                  className="pointer-events-none brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
                />
              </button>
            </div>
          </div>
        );
      })}
    </div>
  );
}
