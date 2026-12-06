import { PlaylistDTO } from "@/types/MusicTypes";
import deleteIcon from "@/assets/delete.png";
import playIcon from "@/assets/play-button.png";
import shuffleIcon from "@/assets/shuffle.png";
import loupeIcon from "@/assets/loupe.png";

interface PlaylistEntryProps {
  playlist: PlaylistDTO;
  currentPlaylist: boolean;
  onSelect: (playlist: PlaylistDTO) => void;
  onDelete: (playlist: PlaylistDTO) => void;
  onPlay: (playlist: PlaylistDTO, randomized: boolean) => void;
  onPlaySpecific: (playlist: PlaylistDTO) => void;
}

export default function PlaylistEntry({
  playlist,
  currentPlaylist,
  onSelect,
  onDelete,
  onPlay,
  onPlaySpecific,
}: PlaylistEntryProps) {
  return (
    <div
      onClick={() => onSelect(playlist)}
      className={`flex h-[64px] w-full cursor-pointer items-center border border-black bg-[#0E0E0E] transition-colors ${currentPlaylist ? "bg-[#2F2F2F]" : "hover:bg-[#1E1E1E]"} `}
    >
      {/* LEFT: Delete button */}
      <div className="flex h-full">
        <button
          onClick={(e) => {
            e.stopPropagation();
            onDelete(playlist);
          }}
          className="w-15 flex h-full items-center justify-center border border-black bg-[#111111] text-white hover:bg-[#1E1E1E]"
        >
          <img
            src={deleteIcon}
            alt="Delete"
            className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
          />
        </button>
      </div>

      {/* CENTER: Playlist name in a box */}
      <div className="flex-1 text-center">
        <span className="text-2xl tracking-wide text-white drop-shadow-[0_1px_1px_rgba(0,0,0,0.8)]">
          {playlist.name}
        </span>
      </div>

      {/* RIGHT: Control buttons */}
      <div className="flex h-full">
        <button
          onClick={(e) => {
            e.stopPropagation();
            onPlay(playlist, false);
          }}
          className="w-15 flex h-full items-center justify-center border border-black bg-[#111111] text-white hover:bg-[#1E1E1E]"
        >
          <img
            src={playIcon}
            alt="Play"
            className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
          />
        </button>

        <button
          onClick={(e) => {
            e.stopPropagation();
            onPlay(playlist, true);
          }}
          className="w-15 flex h-full items-center justify-center border border-black bg-[#111111] text-white hover:bg-[#1E1E1E]"
        >
          <img
            src={shuffleIcon}
            alt="ShufflePlay"
            className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
          />
        </button>

        <button
          onClick={(e) => {
            e.stopPropagation();
            onPlaySpecific(playlist);
          }}
          className="w-15 flex h-full items-center justify-center border border-black bg-[#111111] text-white hover:bg-[#1E1E1E]"
        >
          <img
            src={loupeIcon}
            alt="Inspect"
            className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
          />
        </button>
      </div>
    </div>
  );
}
