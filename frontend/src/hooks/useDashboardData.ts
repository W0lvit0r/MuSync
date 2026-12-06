import { useEffect, useState } from "react";
import {
  getAllMusicFiles,
  getAllPlaylist,
  downloadAllMusicFiles,
  getAllSoundboardFiles,
  getAllAmbienceFiles,
  DownloadPhase,
} from "@/services/musicService";
import { getSettings, editSettings, syncLocal, sync } from "@/services/settingsService";
import { AmbienceTrackDTO, MusicTrackDTO, PlaylistDTO, SoundboardTrackDTO } from "@/types/MusicTypes";
import { SettingsDTO } from "@/types/SettingsTypes";
import { usePlaylistAudioPlayer } from "./usePlaylistAudioPlayer";
import { useAmbienceMultiAudio } from "./useAmbienceMultiAudio";
import { useSoundboardMultiAudio } from "./useSoundboardMultiAudio";
import { AMBIENCE_PLAYER_COUNT, OWNER_SOUNDBOARD_PLAYER_COUNT } from "@/constants";
import {
  connectWebSocket,
  disconnectWebSocket,
} from "@/services/webSocketClient";

export function useDashboardData(campaignId: number) {
  const [songs, setSongs] = useState<MusicTrackDTO[]>([]);
  const [soundboards, setSoundboards] = useState<SoundboardTrackDTO[]>([]);
  const [ambiences, setAmbiences] = useState<AmbienceTrackDTO[]>([]);

  const [musicPlaylists, setMusicPlaylists] = useState<PlaylistDTO[]>([]);
  const [currentMusicPlaylist, setCurrentMusicPlaylist] = useState<PlaylistDTO | null>(null);
  const [isMusicPlaying, setIsMusicPlaying] = useState(false);
  const [isMusicPlaylistOpen, setIsMusicPlaylistOpen] = useState(false);
  const [isCreateMusicPlaylistOpen, setIsCreateMusicPlaylistOpen] = useState(false);
  const [isEditMusicPlaylistOpen, setIsEditMusicPlaylistOpen] = useState(false);
  const [playlistSearch, setPlaylistSearch] = useState("");

  const [playingAmbiences, setPlayingAmbiences] = useState<(string | null)[]>([null, null]);
  const [playingSong, setPlayingSong] = useState<string | null>(null);
  const [playingArtist, setPlayingArtist] = useState<string | null>(null);

  const [downloadOpen, setDownloadOpen] = useState(false);
  const [progress, setProgress] = useState({
    phase: "music" as DownloadPhase,
    completed: 0,
    total: 0,
  });

  const [settingOpen, setSettingOpen] = useState(false);
  const [settings, setSetting] = useState<SettingsDTO | undefined>();

  const musicPlayer = usePlaylistAudioPlayer(false);
  const ambiencePlayer = useAmbienceMultiAudio(AMBIENCE_PLAYER_COUNT);
  const soundboardPlayer = useSoundboardMultiAudio(OWNER_SOUNDBOARD_PLAYER_COUNT);

  const fetchSettings = async () => {
    try {
      const result = await getSettings(campaignId);
      setSetting(result);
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
      const result = await getAllMusicFiles(campaignId, settings?.localMode || false);
      setSongs(result);
    } catch (error) {
      console.error("Failed to load songs:", error);
    }
  };

  const fetchSoundboards = async () => {
    try {
      const result = await getAllSoundboardFiles(campaignId, settings?.localMode || false);
      setSoundboards(result);
    } catch (error) {
      console.error("Failed to load soundboards:", error);
    }
  };

  const fetchAmbience = async () => {
    try {
      const result = await getAllAmbienceFiles(campaignId, settings?.localMode || false);
      setAmbiences(result);
      ambiencePlayer.players.forEach((player) => {
        player.loadAmbiences(result);
      });
    } catch (error) {
      console.error("Failed to load ambience:", error);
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
      console.error("Failed to update settings:", error);
    }
  };

  const onPlaylistPlay = (playlist: PlaylistDTO, randomized: boolean) => {
    setCurrentMusicPlaylist(playlist);
    musicPlayer.updateSongList(playlist, randomized);
    musicPlayer.playFirstSong();
    setIsMusicPlaying(true);
  };

  useEffect(() => {
    fetchSettings();
  }, [campaignId]);

  useEffect(() => {
    if (!settings) return;
    download();
    fetchAll();
  }, [campaignId, settings]);

  useEffect(() => {
    connectWebSocket(campaignId, musicPlayer, ambiencePlayer, soundboardPlayer, {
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
    });

    return () => {
      disconnectWebSocket();
    };
  }, [campaignId]);

  return {
    songs,
    soundboards,
    ambiences,
    musicPlaylists,
    setMusicPlaylists,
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
  };
}
