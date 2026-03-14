import { PlaylistDTO } from "@/pages/MuSync/Dashboard/MusicTypes";
import PlaylistEntry from "./PlaylistEntry";

interface MusicPlaylistListProps {
  playlists: PlaylistDTO[];
  currentPlaylist: PlaylistDTO | null;
  onSelect: (playlist: PlaylistDTO) => void;
  onDelete: (playlist: PlaylistDTO) => void;
  onPlay: (playlist: PlaylistDTO, randomized: boolean) => void;
  onPlaySpecific: (playlist: PlaylistDTO) => void;
}

export default function MusicPlaylistList({
  playlists,
  currentPlaylist,
  onDelete,
  onSelect,
  onPlay,
  onPlaySpecific,
}: MusicPlaylistListProps) {
  function renderEmptyState() {
    return (
      <div className="flex h-full w-full items-center justify-center tracking-wide text-gray-500">
        NO PLAYLISTS CREATED
      </div>
    );
  }

  function renderPlaylistList() {
    return (
      <div className="grid min-h-0 w-full grid-cols-1 gap-2">
        {playlists.map((playlist) => (
          <PlaylistEntry
            playlist={playlist}
            currentPlaylist={playlist.id == currentPlaylist?.id}
            onSelect={onSelect}
            onDelete={onDelete}
            onPlay={onPlay}
            onPlaySpecific={onPlaySpecific}
          />
        ))}
      </div>
    );
  }

  return (
    <div className="flex min-h-0 w-full flex-1 flex-col gap-2">
      {playlists.length > 0 ? renderPlaylistList() : renderEmptyState()}
    </div>
  );
}
