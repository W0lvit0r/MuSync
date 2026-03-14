// useMultiAudio.ts
import { useAmbienceAudioPlayer } from "./useAmbienceAudioPlayer";

export function useAmbienceMultiAudio(count: number) {
  const players = Array.from({ length: count }, () => useAmbienceAudioPlayer());

  function getFreePlayer() {
    for (let i = 0; i < players.length; i++) {
      if (!players[i].isPlayingRef.current) {
        return { player: players[i], index: i };
      }
    }
    return null;
  }

  const getPlayerWithSong = (songName: string) => {
    for (let i = 0; i < players.length; i++) {
      if (
        players[i].playingSongRef.current?.title === songName &&
        players[i].isPlayingRef.current
      ) {
        return { player: players[i], index: i };
      }
    }
    return null;
  };

  return { players, getFreePlayer, getPlayerWithSong };
}
