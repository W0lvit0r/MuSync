import { Client } from "@stomp/stompjs";
import { SERVER_URL_WS } from "@/config";
import {
  AmbienceEvent,
  MusicEvent,
  SoundboardEvent,
} from "@/types/MusicTypes";
import { usePlaylistAudioPlayer } from "@/hooks/usePlaylistAudioPlayer";
import { useAmbienceMultiAudio } from "@/hooks/useAmbienceMultiAudio";
import { useSoundboardMultiAudio } from "@/hooks/useSoundboardMultiAudio";

let stompClient: Client | null = null;
let campaignId: number | null = null;

type MusicController = ReturnType<typeof usePlaylistAudioPlayer>;
type MultiAmbienceAudioController = ReturnType<typeof useAmbienceMultiAudio>;
type MultiSoundboardAudioController = ReturnType<typeof useSoundboardMultiAudio>;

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

  if (stompClient && stompClient.active) {
    console.warn("⚠️ Already connected to WebSocket.");
    return;
  }

  stompClient = new Client({
    webSocketFactory: () => new WebSocket(`${SERVER_URL_WS}/ws`),
    reconnectDelay: 5000,
    debug: (msg) => console.log(msg),
    onConnect: () => {
      console.log("✅ WebSocket connected!");

      stompClient?.subscribe(
        `/topic/campaign/${campaignId}/music`,
        (message) => {
          let msg;
          try {
            msg = typeof message.body === "string"
              ? JSON.parse(message.body)
              : message.body;
          } catch {
            console.error("❌ Failed to parse STOMP message:", message.body);
            return;
          }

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

      stompClient?.subscribe(
        `/topic/campaign/${campaignId}/ambience`,
        (message) => {
          let msg;
          try {
            msg = typeof message.body === "string"
              ? JSON.parse(message.body)
              : message.body;
          } catch {
            console.error("❌ Failed to parse STOMP message:", message.body);
            return;
          }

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
              const relevantPlayer = ambiencePlayer.getPlayerWithSong(msg.trackName);
              if (!relevantPlayer) {
                console.warn("No Ambience player plays the song " + msg.trackName + ".");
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

      stompClient?.subscribe(
        `/topic/campaign/${campaignId}/soundboard`,
        (message) => {
          let msg;
          try {
            msg = typeof message.body === "string"
              ? JSON.parse(message.body)
              : message.body;
          } catch {
            console.error("❌ Failed to parse STOMP message:", message.body);
            return;
          }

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
    },

    onStompError: (frame) => {
      console.error("❌ STOMP error:", frame);
    },

    onDisconnect: () => {
      console.log("🔌 WebSocket disconnected.");
    },
  });

  stompClient.activate();
}

export const sendWebSocketMusicEvent = (
  action: string,
  trackName: string,
  artist: string,
  forceNoResume: boolean,
) => {
  const event: MusicEvent = { action, trackName, artist, forceNoResume };
  sendMessage(`/app/campaign/${campaignId}/music`, event);
};

export const sendWebSocketAmbienceEvent = (
  action: string,
  trackName: string,
) => {
  const event: AmbienceEvent = { action, trackName };
  sendMessage(`/app/campaign/${campaignId}/ambience`, event);
};

export const sendWebSocketSoundboardEvent = (
  action: string,
  trackName: string,
) => {
  const event: SoundboardEvent = { action, trackName };
  sendMessage(`/app/campaign/${campaignId}/soundboard`, event);
};

export function disconnectWebSocket() {
  if (stompClient && stompClient.active) {
    stompClient.deactivate();
    console.log("🔌 Deactivated WebSocket client.");
  }
}

export function sendMessage(destination: string, body: any) {
  if (stompClient && stompClient.connected) {
    stompClient.publish({ destination, body: JSON.stringify(body) });
  } else {
    console.error("⚠️ Tried to send message, but WebSocket is not connected!");
  }
}
