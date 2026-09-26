import { useDashboardData } from "@/hooks/useDashboardData";
import {
  createPaylist,
  deletePlaylist,
  editPlaylist,
} from "@/services/musicService";
import {
  sendWebSocketMusicEvent,
  sendWebSocketAmbienceEvent,
  sendWebSocketSoundboardEvent,
} from "@/services/webSocketClient";
import PlayerControls from "./Components/PlayerControls";
import MusicPlaylistList from "./Playlist/MusicPlaylistList";
import MusicPlaylistDetailsCard from "./Playlist/MusicPlaylistDetailsCard";
import CreateMusicPlaylistDialog from "./Playlist/CreateMusicPlaylistDialog";
import EditMusicPlaylistDialog from "./Playlist/EditMusicPlaylistDialog";
import { SoundboardPanel } from "@/pages/MuSync/Dashboard/Soundboard/SoundboardPanel";
import { AmbiencePanel } from "./Ambience/AmbiencePanel";
import DownloadProgressModal from "./Service/DownloadProgressModal";
import SettingsDialog from "./Service/SettingsDialog";
import { SettingsDTO } from "@/types/SettingsTypes";
import { PlaceHolderPanel } from "./Components/PlaceHolderPanel";
import SongRequestQueuePanel from "./Components/SongRequestQueuePanel";
import cogWheelIcon from "@/assets/cogwheel.png";

interface DashboardViewProps {
  campaignId: number;
}

export default function DashboardView({ campaignId }: DashboardViewProps) {
  const {
    songs,
    soundboards,
    ambiences,
    musicPlaylists,
    currentMusicPlaylist,
    setCurrentMusicPlaylist,
    isMusicPlaying,
    setIsMusicPlaying,
    isMusicPlaylistOpen,
    setIsMusicPlaylistOpen,
    isCreateMusicPlaylistOpen,
    setIsCreateMusicPlaylistOpen,
    isEditMusicPlaylistOpen,
    setIsEditMusicPlaylistOpen,
    playlistSearch,
    setPlaylistSearch,
    playingAmbiences,
    playingSong,
    playingArtist,
    downloadOpen,
    progress,
    settingOpen,
    setSettingOpen,
    settings,
    musicPlayer,
    ambiencePlayer,
    soundboardPlayer,
    fetchMusicPlaylists,
    updateSettings,
    onPlaylistPlay,
  } = useDashboardData(campaignId);

  function subtractById<T extends { id: number | string }>(
    arr1: T[],
    arr2: T[],
  ): T[] {
    const ids = new Set(arr2.map((x) => x.id));
    return arr1.filter((x) => !ids.has(x.id));
  }

  const filteredPlaylists = musicPlaylists.filter((playlist) =>
    playlist.name.toLowerCase().includes(playlistSearch.toLowerCase()),
  );

  return (
    <div className="flex h-screen w-full flex-col overflow-hidden bg-gray-900 text-white">
      <div className="relative flex h-14 items-center border-2 border-black bg-[#0B0B0B] shadow-md">
        <div className="pointer-events-none absolute inset-0 flex items-center justify-center">
          <h1 className="text-3xl font-bold text-[#EDEDED]">
            🎧 Dashboard of {settings?.campaignName}
          </h1>
        </div>

        <button
          className="border-3 ml-auto flex h-full items-center justify-center gap-2 border-black bg-[#0E0E0E] text-sm font-bold text-[#EDEDED] transition-colors hover:bg-[#1E1E1E]"
          onClick={() => setSettingOpen(true)}
        >
          <span className="select-none">Settings</span>
          <img
            src={cogWheelIcon}
            alt="OPTIONS"
            className="pointer-events-none aspect-square h-5 w-5 object-contain brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
          />
        </button>
      </div>

      <div className="grid h-full min-h-0 w-full flex-1 grid-cols-3">
        {/* 🎵 PLAYLIST PANEL */}
        <div className="flex min-h-0 w-full flex-col border border-black bg-[#151515]">
          <div className="border-b border-black bg-[#1E1E1E] py-3 text-center text-3xl tracking-wide text-[#EDEDED] shadow-[inset_0_-1px_0_rgba(0,0,0,0.8)]">
            Playlists
          </div>
          <div className="flex border-b border-black bg-[#0B0B0B]">
            <input
              type="text"
              value={playlistSearch}
              onChange={(e) => setPlaylistSearch(e.target.value)}
              placeholder="Search playlists..."
              className="grow border border-black bg-[#111111] text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none placeholder:text-gray-500 focus:bg-[#1A1A1A]"
            />
            <button
              className="flex-none border-l border-black bg-[#111111] text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] transition-colors hover:bg-[#1E1E1E]"
              onClick={() => setIsCreateMusicPlaylistOpen(true)}
            >
              CREATE PLAYLIST
            </button>
          </div>
          <div className="flex min-h-0 w-full flex-1 flex-col">
            <MusicPlaylistList
              playlists={filteredPlaylists}
              currentPlaylist={currentMusicPlaylist}
              onDelete={async (playlist) => {
                await deletePlaylist(playlist.id);
                await fetchMusicPlaylists();
              }}
              onSelect={(playlist) => setCurrentMusicPlaylist(playlist)}
              onPlay={(playlist, randomized) => onPlaylistPlay(playlist, randomized)}
              onPlaySpecific={(playlist) => {
                setIsMusicPlaylistOpen(true);
                setCurrentMusicPlaylist(playlist);
              }}
            />
          </div>
          <MusicPlaylistDetailsCard
            open={isMusicPlaylistOpen}
            playlist={currentMusicPlaylist!}
            currentSong={musicPlayer.currentSongState || null}
            onClose={() => setIsMusicPlaylistOpen(false)}
            onEdit={() => {
              setIsEditMusicPlaylistOpen(true);
              setIsMusicPlaylistOpen(false);
            }}
            onPlay={(song, randomized) => {
              setIsMusicPlaylistOpen(false);
              musicPlayer.updateSongList(currentMusicPlaylist!, randomized);
              sendWebSocketMusicEvent("PLAY", song.title, song.artist || "", true);
            }}
          />
          <CreateMusicPlaylistDialog
            open={isCreateMusicPlaylistOpen}
            songs={songs}
            onSubmit={async (name, chosen) => {
              await createPaylist(name, chosen, campaignId);
              await fetchMusicPlaylists();
              setIsCreateMusicPlaylistOpen(false);
            }}
            onClose={() => setIsCreateMusicPlaylistOpen(false)}
          />
          <EditMusicPlaylistDialog
            open={isEditMusicPlaylistOpen}
            songs={subtractById(songs, currentMusicPlaylist?.songs || [])}
            chosenInitital={currentMusicPlaylist?.songs || []}
            playlistNameInitial={currentMusicPlaylist?.name || ""}
            onSubmit={async (name, chosen) => {
              await editPlaylist(name, chosen, currentMusicPlaylist?.id || -1);
              await fetchMusicPlaylists();
              setIsEditMusicPlaylistOpen(false);
            }}
            onClose={() => setIsEditMusicPlaylistOpen(false)}
          />
          <div className="h-[160px]">
            <PlayerControls
              isPlaying={isMusicPlaying}
              currentTitle={playingSong}
              currentArtist={playingArtist}
              onPlayPause={() => {
                if (isMusicPlaying && musicPlayer.currentSongState) {
                  sendWebSocketMusicEvent(
                    "PAUSE",
                    musicPlayer.currentSongState.title,
                    playingArtist || "",
                    false,
                  );
                  setIsMusicPlaying(false);
                } else if (musicPlayer.currentSongState) {
                  sendWebSocketMusicEvent(
                    "PLAY",
                    musicPlayer.currentSongState.title,
                    playingArtist || "",
                    false,
                  );
                  setIsMusicPlaying(true);
                }
              }}
              onNext={() => {
                const name = musicPlayer.getNextSongName();
                const artist = musicPlayer.getNextSongArtist();
                sendWebSocketMusicEvent("PLAY", name || "", artist || "", true);
                setIsMusicPlaying(true);
              }}
              onPrev={() => {
                const name = musicPlayer.getPreviousSongName();
                const artist = musicPlayer.getPreviousSongArtist();
                sendWebSocketMusicEvent("PLAY", name || "", artist || "", true);
                setIsMusicPlaying(true);
              }}
              musicPlayer={musicPlayer}
            />
          </div>
        </div>

        {/* 🎚️ SOUNDBOARD PANEL */}
        <div className="flex h-full min-h-0 w-full flex-col bg-[#151515]">
          <div className="flex h-[60vh] flex-col border border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
            <div className="border-b-2 border-black bg-[#1E1E1E] py-3 text-center text-3xl tracking-wide text-[#EDEDED] shadow-[inset_0_-1px_0_rgba(0,0,0,0.8)]">
              Soundboard
            </div>
            <SoundboardPanel
              campaignId={campaignId}
              sounds={soundboards}
              onPlay={(sound) => sendWebSocketSoundboardEvent("PLAY", sound.title)}
              soundboardPlayer={soundboardPlayer}
            />
          </div>
          <div className="flex-grow flex-col border-2 border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
            <PlaceHolderPanel />
          </div>
        </div>

        {/* 🌫️ AMBIENCE PANEL */}
        <div className="flex h-full min-h-0 w-full flex-col bg-[#151515]">
          <div className="flex h-[60vh] flex-col border border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
            <div className="border-b-2 border-black bg-[#1E1E1E] py-3 text-center text-3xl tracking-wide text-[#EDEDED] shadow-[inset_0_-1px_0_rgba(0,0,0,0.8)]">
              Ambience
            </div>
            <AmbiencePanel
              campaignId={campaignId}
              sounds={ambiences}
              onPlay={(sound) => sendWebSocketAmbienceEvent("PLAY", sound.title)}
              onStop={(sound) => sendWebSocketAmbienceEvent("PAUSE", sound)}
              playingAmbiences={playingAmbiences}
              ambiencePlayer={ambiencePlayer}
            />
          </div>
          <div className="flex-grow flex-col border-2 border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
            <SongRequestQueuePanel campaignId={campaignId} />
          </div>
        </div>
      </div>

      <DownloadProgressModal
        open={downloadOpen}
        phase={progress.phase}
        completed={progress.completed}
        total={progress.total}
      />

      <SettingsDialog
        open={settingOpen}
        campaignId={campaignId}
        initialState={settings}
        onSubmit={(dto: SettingsDTO) => {
          updateSettings(dto);
          setSettingOpen(false);
        }}
        onSync={(dto: SettingsDTO) => {
          updateSettings(dto);
        }}
        onClose={() => setSettingOpen(false)}
      />
    </div>
  );
}
