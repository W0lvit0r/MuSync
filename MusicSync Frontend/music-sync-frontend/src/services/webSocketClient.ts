import {
  AmbienceEvent,
  MusicEvent,
  SoundboardEvent,
} from "@/types/MusicTypes";
import { usePlaylistAudioPlayer } from "@/hooks/usePlaylistAudioPlayer";
import { useAmbienceMultiAudio } from "@/hooks/useAmbienceMultiAudio";
import { useSoundboardMultiAudio } from "@/hooks/useSoundboardMultiAudio";
import * as campaignSocketService from "./campaignSocketService";

let campaignId: number | null = null;
let musicUnsubscribe: (() => void) | null = null;
let ambienceUnsubscribe: (() => void) | null = null;
let soundboardUnsubscribe: (() => void) | null = null;

type MusicController = ReturnType<typeof usePlaylistAudioPlayer>;
type MultiAmbienceAudioController = ReturnType<typeof useAmbienceMultiAudio>;
type MultiSoundboardAudioController = ReturnType<
  typeof useSoundboardMultiAudio
>;

export function connectWebSocket(
  id: number,
  musicPlayer: MusicController,
  ambiencePlayer: MultiAmbienceAudioController,
  soundboardPlayer: MultiSoundboardAudioController,
  opts?: {
    onAmbiencePlay?: (playerIndex: number, trackName: string) => void;
    onAmbienceStop?: (playerIndex: number, trackName: string) => void;
    onSongPlay?: (trackName: string | null, artist: string | null) => void;
    onSongStop?: () => void;
  },
) {
  campaignId = id;

  musicUnsubscribe = campaignSocketService.subscribe(
    `/topic/campaign/${campaignId}/music`,
    (msg) => {
      if (!msg?.action) {
        console.warn("⚠️ Unknown or invalid message format:", msg);
        return;
      }

      switch (msg.action) {
        case "PLAY":
          musicPlayer.playSong(msg.trackName, msg.forceNoResume);
          opts?.onSongPlay?.(msg.trackName, msg.artist);
          break;
        case "PAUSE":
          musicPlayer.pauseSong();
          break;
        default:
          console.warn("⚠️ Unknown action type:", msg);
      }
    },
  );

  ambienceUnsubscribe = campaignSocketService.subscribe(
    `/topic/campaign/${campaignId}/ambience`,
    (msg) => {
      if (!msg?.action) {
        console.warn("⚠️ Unknown or invalid message format:", msg);
        return;
      }

      switch (msg.action) {
        case "PLAY": {
          const free = ambiencePlayer.getFreePlayer();
          if (!free) {
            console.warn("All Ambience players in use.");
            break;
          }
          free.player.playAmbience(msg.trackName);
          opts?.onAmbiencePlay?.(free.index, msg.trackName);
          break;
        }
        case "PAUSE": {
          const relevantPlayer = ambiencePlayer.getPlayerWithSong(
            msg.trackName,
          );
          if (!relevantPlayer) {
            console.warn(
              "No Ambience player plays the song " + msg.trackName + ".",
            );
            break;
          }
          relevantPlayer.player.pauseSong();
          opts?.onAmbienceStop?.(relevantPlayer.index, msg.trackName);
          break;
        }
        default:
          console.warn("⚠️ Unknown action type:", msg);
      }
    },
  );

  soundboardUnsubscribe = campaignSocketService.subscribe(
    `/topic/campaign/${campaignId}/soundboard`,
    (msg) => {
      if (!msg?.action) {
        console.warn("⚠️ Unknown or invalid message format:", msg);
        return;
      }

      switch (msg.action) {
        case "PLAY": {
          const free = soundboardPlayer.getFreePlayer();
          if (!free) {
            console.warn("All Soundboard players in use.");
            break;
          }
          free.player.playSound(msg.trackName);
          break;
        }
        default:
          console.warn("⚠️ Unknown action type:", msg);
      }
    },
  );
}

export const sendWebSocketMusicEvent = (
  action: string,
  trackName: string,
  artist: string,
  forceNoResume: boolean,
) => {
  const event: MusicEvent = { action, trackName, artist, forceNoResume };
  campaignSocketService.send(`/app/campaign/${campaignId}/music`, event);
};

export const sendWebSocketAmbienceEvent = (
  action: string,
  trackName: string,
) => {
  const event: AmbienceEvent = { action, trackName };
  campaignSocketService.send(`/app/campaign/${campaignId}/ambience`, event);
};

export const sendWebSocketSoundboardEvent = (
  action: string,
  trackName: string,
) => {
  const event: SoundboardEvent = { action, trackName };
  campaignSocketService.send(`/app/campaign/${campaignId}/soundboard`, event);
};

export function disconnectWebSocket() {
  musicUnsubscribe?.();
  ambienceUnsubscribe?.();
  soundboardUnsubscribe?.();
  musicUnsubscribe = null;
  ambienceUnsubscribe = null;
  soundboardUnsubscribe = null;
}
