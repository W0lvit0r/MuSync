// useMultiAudio.ts
import { useSoundboardAudioPlayer } from "./useSoundboardAudioPlayer";

export function useSoundboardMultiAudio(count: number) {
  const players = Array.from({ length: count }, () =>
    useSoundboardAudioPlayer(),
  );

  function getFreePlayer() {
    for (let i = 0; i < players.length; i++) {
      if (!players[i].isPlayingRef.current) {
        return { player: players[i], index: i };
      }
    }
    return null;
  }

  return { players, getFreePlayer };
}
