import SongList from "../Components/SongList";
import {
  MusicTrackDTO,
  PlaylistDTO,
} from "@/pages/MuSync/Dashboard/MusicTypes";

interface MusicPlaylistDetailsCardProps {
  open: boolean;
  playlist: PlaylistDTO;
  currentSong: MusicTrackDTO | null;
  onClose: () => void;
  onEdit: () => void;
  onPlay: (song: MusicTrackDTO, randomized: boolean) => void;
}

export default function MusicPlaylistDetailsCard({
  open,
  playlist,
  currentSong,
  onClose,
  onEdit,
  onPlay,
}: MusicPlaylistDetailsCardProps) {
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70">
      <div className="w-full max-w-2xl border-t border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-black bg-[#1E1E1E] px-6 py-3 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.7)]">
          <h2 className="text-xl tracking-wide">{playlist.name}</h2>
          <div className="flex gap-2">
            <button
              onClick={onEdit}
              className="border border-black bg-[#111111] px-4 py-1 text-white shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
            >
              EDIT
            </button>
            <button
              onClick={onClose}
              className="border border-black bg-[#111111] px-4 py-1 text-white shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
            >
              BACK
            </button>
          </div>
        </div>

        {/* Content */}
        <div className="max-h-[50vh] overflow-y-auto p-4">
          <SongList
            songs={playlist.songs}
            currentSong={currentSong}
            onPlay={(song, randomized) => onPlay(song, randomized)}
          />
        </div>
      </div>
    </div>
  );
}
