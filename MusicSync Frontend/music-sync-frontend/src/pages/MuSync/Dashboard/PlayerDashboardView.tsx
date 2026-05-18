import { useEffect, useState } from "react";
import { AMBIENCE_PLAYER_COUNT, OWNER_SOUNDBOARD_PLAYER_COUNT } from "@/constants";
import {
  downloadAllMusicFiles,
  DownloadPhase,
  getAllAmbienceFiles,
} from "@/services/musicService";
import {
  connectWebSocket,
  disconnectWebSocket,
} from "@/services/webSocketClientSimple";
import { useAmbienceMultiAudio } from "@/hooks/useAmbienceMultiAudio";
import { useSoundboardMultiAudio } from "@/hooks/useSoundboardMultiAudio";
import { PlayerAmbienceComponent } from "./PlayerComponents/PlayerAmbienceComponent";
import { PlayerSoundboardComponent } from "./PlayerComponents/PlayerSoundboardComponent";
import { PlayerMusicComponent } from "./PlayerComponents/PlayerMusicComponent";
import { useSimplePlaylistAudioPlayer } from "@/hooks/useSimplePlaylistAudioPlayer";
import { SettingsDTO } from "@/types/SettingsTypes";
import { getSettings } from "@/services/settingsService";
import DownloadProgressModal from "./Service/DownloadProgressModal";
import syncIcon from "@/assets/sync.png";

interface PlayerDashboardViewProps {
  campaignId: number;
}

export default function PlayerDashboardView({
  campaignId,
}: PlayerDashboardViewProps) {
  const musicPlayer = useSimplePlaylistAudioPlayer();
  const ambiencePlayer = useAmbienceMultiAudio(AMBIENCE_PLAYER_COUNT);
  const soundboardPlayer = useSoundboardMultiAudio(OWNER_SOUNDBOARD_PLAYER_COUNT);

  const [playingAmbiences, setPlayingAmbiences] = useState<(string | null)[]>([
    null,
    null,
  ]);
  const [playingSong, setPlayingSong] = useState<string | null>(null);

  const [settings, setSetting] = useState<SettingsDTO>();

  const [downloadOpen, setDownloadOpen] = useState(false);
  const [progress, setProgress] = useState({
    phase: "music" as DownloadPhase,
    completed: 0,
    total: 0,
  });

  const fetchSettings = async () => {
    try {
      const result = await getSettings(campaignId);
      setSetting(result);
    } catch (error) {
      console.error("Failed to load settings:", error);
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

  const fetchAmbience = async () => {
    try {
      const result = await getAllAmbienceFiles(
        campaignId,
        settings?.localMode || false,
      );
      ambiencePlayer.players.forEach((player) => {
        player.loadAmbiences(result);
      });
    } catch (error) {
      console.error("Failed to load songs:", error);
    }
  };

  useEffect(() => {
    fetchSettings();
  }, [campaignId]);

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
        onSongPlay: (trackName) => {
          setPlayingSong(trackName);
        },
        onSongStop: () => {
          setPlayingSong(null);
        },
      },
    );

    return () => {
      disconnectWebSocket();
    };
  }, [campaignId]);

  const onSync = () => {
    fetchSettings();
  };

  useEffect(() => {
    // 1️⃣ Download all tracks on entry
    download();

    fetchAmbience();
  }, [campaignId, settings]);

  return (
    <div className="flex h-[940px] max-h-[940px] min-h-[940px] w-full flex-col bg-gray-900 text-white">
      <div className="flex h-[60px]">
        <h1 className="w-full place-content-center items-center bg-[#1E1E1E] text-center text-3xl font-bold">
          🎧 Dashboard of {settings?.campaignName} (Player View)
        </h1>
        <button
          onClick={onSync}
          className="border border-black bg-[#111111] px-4 py-1 shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
        >
          <img
            src={syncIcon}
            alt="Back"
            className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
          />
        </button>
      </div>

      {/* --- GRID LAYOUT --- */}
      <div className="flex h-[880px] w-full flex-col">
        {/* 🎵 PLAYLIST PANEL */}
        <div className="h-[260px] border border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
          <div className="h-[60px] border-b border-black bg-[#1E1E1E] py-3 text-center text-3xl tracking-wide text-[#EDEDED] shadow-[inset_0_-1px_0_rgba(0,0,0,0.8)]">
            Music
          </div>
          <div className="h-[200px]">
            <PlayerMusicComponent
              playing={playingSong}
              musicPlayer={musicPlayer}
            />
          </div>
        </div>

        {/* 🎚️ SOUNDBOARD PANEL */}
        <div className="h-[160px] border border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
          <div className="h-[60px] border-b border-black bg-[#1E1E1E] py-3 text-center text-3xl tracking-wide text-[#EDEDED] shadow-[inset_0_-1px_0_rgba(0,0,0,0.8)]">
            Soundboard
          </div>
          <div className="h-[100px]">
            <PlayerSoundboardComponent soundboardPlayer={soundboardPlayer} />
          </div>
        </div>

        {/* 🌫️ AMBIENCE PANEL */}
        <div className="h-[460px] border border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
          <div className="h-[60px] border-b border-black bg-[#1E1E1E] py-3 text-center text-3xl tracking-wide text-[#EDEDED] shadow-[inset_0_-1px_0_rgba(0,0,0,0.8)]">
            Ambience
          </div>
          <div className="h-[400px]">
            <PlayerAmbienceComponent
              playing={playingAmbiences}
              ambiencePlayer={ambiencePlayer}
            />
          </div>
        </div>
      </div>

      <DownloadProgressModal
        open={downloadOpen}
        phase={progress.phase}
        completed={progress.completed}
        total={progress.total}
      />
    </div>
  );
}
