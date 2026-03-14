import { useEffect, useState } from "react";
import {
  getAllMusicFiles,
  getAllPlaylist,
  createPaylist,
  deletePlaylist,
  downloadAllMusicFiles,
  editPlaylist,
  getAllSoundboardFiles,
  getAllAmbienceFiles,
  DownloadPhase,
} from "./Service/musicService";
import {
  getSettings,
  editSettings,
  syncLocal,
  sync,
} from "./Service/settingsService";
import {
  AmbienceTrackDTO,
  MusicTrackDTO,
  PlaylistDTO,
  SoundboardTrackDTO,
} from "@/pages/MuSync/Dashboard/MusicTypes";
import PlayerControls from "./Components/PlayerControls";
import {
  connectWebSocket,
  disconnectWebSocket,
  sendWebSocketMusicEvent,
  sendWebSocketAmbienceEvent,
  sendWebSocketSoundboardEvent,
} from "@/pages/MuSync/Dashboard/Websocket/webSocketClient";
import MusicPlaylistList from "./Playlist/MusicPlaylistList";
import MusicPlaylistDetailsCard from "./Playlist/MusicPlaylistDetailsCard";
import CreateMusicPlaylistDialog from "./Playlist/CreateMusicPlaylistDialog";
import EditMusicPlaylistDialog from "./Playlist/EditMusicPlaylistDialog";

import { SoundboardPanel } from "@/pages/MuSync/Dashboard/Soundboard/SoundboardPanel";
import { AmbiencePanel } from "./Ambience/AmbiencePanel";
import { usePlaylistAudioPlayer } from "./Websocket/usePlaylistAudioPlayer";
import { useAmbienceMultiAudio } from "./Websocket/useAmbienceMultiAudio";
import { useSoundboardMultiAudio } from "./Websocket/useSoundboardMultiAudio";
import DownloadProgressModal from "./Service/DownloadProgressModal";
import SettingsDialog from "./Service/SettingsDialog";
import { SettingsDTO } from "./Service/SettingsTypes";
import cogWheelIcon from "@/assets/cogwheel.png";
import { PlaceHolderPanel } from "./Components/PlaceHolderPanel";

interface DashboardViewProps {
  campaignId: number;
}

export default function DashboardView({ campaignId }: DashboardViewProps) {
  // "All Files"-States
  const [songs, setSongs] = useState<MusicTrackDTO[]>([]);
  const [soundboards, setSoundboards] = useState<SoundboardTrackDTO[]>([]);
  const [ambiences, setAmbiences] = useState<AmbienceTrackDTO[]>([]);

  // Music States
  const [musicPlaylists, setMusicPlaylists] = useState<PlaylistDTO[]>([]);
  const [currentMusicPlaylist, setCurrentMusicPlaylist] =
    useState<PlaylistDTO | null>(null);
  const [isMusicPlaying, setIsMusicPlaying] = useState(false);
  const [isMusicPlaylistOpen, setIsMusicPlaylistOpen] = useState(false);
  const [isCreateMusicPlaylistOpen, setIsCreateMusicPlaylistOpen] =
    useState(false);
  const [isEditMusicPlaylistOpen, setIsEditMusicPlaylistOpen] = useState(false);
  const [playlistSearch, setPlaylistSearch] = useState("");

  const musicPlayer = usePlaylistAudioPlayer(false);
  const ambiencePlayer = useAmbienceMultiAudio(2);
  const soundboardPlayer = useSoundboardMultiAudio(10);

  const [playingAmbiences, setPlayingAmbiences] = useState<(string | null)[]>([
    null,
    null,
  ]);
  const [playingSong, setPlayingSong] = useState<string | null>(null);
  const [playingArtist, setPlayingArtist] = useState<string | null>(null);

  const [downloadOpen, setDownloadOpen] = useState(false);
  const [progress, setProgress] = useState({
    phase: "music" as DownloadPhase,
    completed: 0,
    total: 0,
  });

  const [settingOpen, setSettingOpen] = useState(false);
  const [settings, setSetting] = useState<SettingsDTO>();

  const fetchSettings = async () => {
    try {
      const result = await getSettings(campaignId);
      await setSetting(result);
    } catch (error) {
      console.error("Failed to load settings:", error);
    }
  };

  const fetchMusicPlaylists = async () => {
    try {
      const result = await getAllPlaylist(campaignId);
      setMusicPlaylists(result);
    } catch (error) {
      console.error("Failed to load playlists:", error);
    }
  };

  const fetchSongs = async () => {
    try {
      const result = await getAllMusicFiles(
        campaignId,
        settings?.localMode || false,
      );
      setSongs(result);
      console.log("SONGS FETCHED:", result);
    } catch (error) {
      console.error("Failed to load songs:", error);
    }
  };

  const fetchSoundboards = async () => {
    try {
      console.log("Settings in Soundboard", settings);
      const result = await getAllSoundboardFiles(
        campaignId,
        settings?.localMode || false,
      );
      setSoundboards(result);
    } catch (error) {
      console.error("Failed to load songs:", error);
    }
  };

  const fetchAmbience = async () => {
    try {
      const result = await getAllAmbienceFiles(
        campaignId,
        settings?.localMode || false,
      );
      setAmbiences(result);
      ambiencePlayer.players.forEach((player) => {
        player.loadAmbiences(result);
      });
    } catch (error) {
      console.error("Failed to load songs:", error);
    }
  };

  const download = () => {
    setDownloadOpen(true);

    downloadAllMusicFiles((p) => {
      setProgress(p);

      if (p.phase === "done") {
        setTimeout(() => setDownloadOpen(false), 400);
      }
    });
  };

  const fetchAll = () => {
    fetchSongs();
    fetchMusicPlaylists();
    fetchSoundboards();
    fetchAmbience();
  };

  useEffect(() => {
    fetchSettings();
  }, [campaignId]);

  useEffect(() => {
    //CHECK SETTINGS (is important for everything that comes after)
    if (!settings) return; // ⛔ wait until settings exist
    //Download all tracks on entry
    download();
    //Fetch every reference from server
    fetchAll();
  }, [campaignId, settings]);

  useEffect(() => {
    console.log("🎧 Connecting to campaign:", campaignId);

    connectWebSocket(
      campaignId,
      musicPlayer,
      ambiencePlayer,
      soundboardPlayer,
      {
        onAmbiencePlay: (index, trackName) => {
          setPlayingAmbiences((prev) => {
            const copy = [...prev];
            copy[index] = trackName;
            return copy;
          });
        },
        onAmbienceStop: (index) => {
          setPlayingAmbiences((prev) => {
            const copy = [...prev];
            copy[index] = null;
            return copy;
          });
        },
        onSongPlay: (trackName, artist) => {
          setPlayingSong(trackName);
          setPlayingArtist(artist);
        },
        onSongStop: () => {
          setPlayingSong(null);
          setPlayingArtist(null);
        },
      },
    );

    return () => {
      disconnectWebSocket();
    };
  }, [campaignId]);

  const controlsPlaylist = () => {
    return (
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
          let name = musicPlayer.getNextSongName();
          let artist = musicPlayer.getNextSongArtist();
          sendWebSocketMusicEvent("PLAY", name || "", artist || "", true);
          setIsMusicPlaying(true);
        }}
        onPrev={() => {
          let name = musicPlayer.getPreviousSongName();
          let artist = musicPlayer.getPreviousSongArtist();
          sendWebSocketMusicEvent("PLAY", name || "", artist || "", true);
          setIsMusicPlaying(true);
        }}
        musicPlayer={musicPlayer}
      />
    );
  };

  const onPlaylistPlay = (playlist: PlaylistDTO, randomized: boolean) => {
    setCurrentMusicPlaylist(playlist);
    musicPlayer.updateSongList(playlist, randomized);
    musicPlayer.playFirstSong();
    setIsMusicPlaying(true);
  };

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

  const updateSettings = async (dto: SettingsDTO) => {
    try {
      const result = await editSettings(campaignId, dto);
      if (result.localMode) {
        await syncLocal(campaignId);
      } else {
        await sync(campaignId);
      }
      setSetting(result);
    } catch (error) {
      console.error("Failed to load songs:", error);
    }
  };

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
      {/* --- GRID LAYOUT --- */}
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
              onSelect={(playlist) => {
                setCurrentMusicPlaylist(playlist);
              }}
              onPlay={(playlist, randomized) =>
                onPlaylistPlay(playlist, randomized)
              }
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
              sendWebSocketMusicEvent(
                "PLAY",
                song.title,
                song.artist || "",
                true,
              );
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
          {/* --- PLAYER CONTROLS --- */}
          <div className="h-[160px]">{controlsPlaylist()}</div>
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
              onPlay={(sound) =>
                sendWebSocketSoundboardEvent("PLAY", sound.title)
              }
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
              onPlay={(sound) => {
                sendWebSocketAmbienceEvent("PLAY", sound.title);
              }}
              onStop={(sound) => {
                sendWebSocketAmbienceEvent("PAUSE", sound);
              }}
              playingAmbiences={playingAmbiences}
              ambiencePlayer={ambiencePlayer}
            />
          </div>
          <div className="flex-grow flex-col border-2 border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
            <PlaceHolderPanel />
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
