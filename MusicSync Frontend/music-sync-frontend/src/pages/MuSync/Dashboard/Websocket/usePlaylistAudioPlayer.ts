import { useEffect, useRef, useState } from "react";
import { readFile, BaseDirectory } from "@tauri-apps/plugin-fs";
import {
  MusicTrackDTO,
  PlaylistDTO,
} from "@/pages/MuSync/Dashboard/MusicTypes";
import { sendWebSocketMusicEvent } from "./webSocketClient";

export function usePlaylistAudioPlayer(listenerOnly?: boolean) {
  const audioRef = useRef<HTMLAudioElement>(new Audio());
  const playlistRef = useRef<MusicTrackDTO[]>([]);
  const indexRef = useRef<number>(-1);
  const playingSongRef = useRef<MusicTrackDTO>(null);
  const isPlayingRef = useRef<boolean>(false);

  useEffect(() => {
    const audio = audioRef.current;
    audio.volume = 0.2;

    const handleEnded = () => {
      isPlayingRef.current = false;
      playingSongRef.current = null;
      if (!listenerOnly) {
        triggerNextSong(); // ▶️ auto advance
      }
    };

    const handleTimeUpdate = () => {
      const audio = audioRef.current;
      if (
        audio.duration &&
        audio.currentTime >= audio.duration - 0.05 &&
        !audio.paused
      ) {
        handleEnded();
      }
    };

    audio.addEventListener("timeupdate", handleTimeUpdate);
    audio.addEventListener("ended", handleEnded);

    return () => {
      audio.removeEventListener("ended", handleEnded);
      audio.removeEventListener("timeupdate", handleTimeUpdate);
    };
  }, []);

  const [currentSongState, setCurrentSong] = useState<MusicTrackDTO | null>(
    null,
  );

  //Music
  const loadAndPlay = async (forceNoResume: boolean) => {
    //If nothing is loaded, don't play
    if (
      indexRef.current < 0 ||
      indexRef.current >= playlistRef.current.length ||
      !playingSongRef.current
    )
      return;

    //If something is paused, just resume
    const audio = audioRef.current;
    if (!isPlayingRef.current && audio.src && !forceNoResume) {
      await audio.play();
      isPlayingRef.current = true;
      console.log("▶️ RESUMING:", playingSongRef.current.title);
      return;
    }

    console.log("▶️ Playing:", playingSongRef.current.title);
    try {
      let fileData;
      try {
        fileData = await readFile(`music/${playingSongRef.current.title}.ogg`, {
          baseDir: BaseDirectory.AppData,
        });
      } catch {
        fileData = await readFile(
          `local/music/${playingSongRef.current.title}.ogg`,
          {
            baseDir: BaseDirectory.AppData,
          },
        );
      }

      const blob = new Blob([fileData], {
        type: "audio/ogg",
      });
      const blobUrl = URL.createObjectURL(blob);

      const audio = audioRef.current;
      // FULL reset (important!)
      audio.pause();
      audio.currentTime = 0;
      audio.src = "";

      audio.src = blobUrl;
      audio.load();
      await audio.play();
      isPlayingRef.current = true;
    } catch (err) {
      console.error("❌ Error playing file:", err);
    }
  };

  // ⏸ Pause playback
  const pauseSong = () => {
    const audio = audioRef.current;
    if (!audio.paused) {
      audio.pause();
      isPlayingRef.current = false;
    }
  };

  // ▶️ Play specific song by title
  const playSong = (fileName: string, forceNoResume: boolean) => {
    const index = playlistRef.current.findIndex((p) => p.title === fileName);
    if (index !== -1) {
      indexRef.current = index;
      playingSongRef.current = playlistRef.current[index];
      // 🆕 Sync to state:
      setCurrentSong(playlistRef.current[index]);
      loadAndPlay(forceNoResume);
    } else {
      console.warn("Song not found in playlist:", fileName);
    }
  };

  const playSongByid = (id: number, forceNoResume: boolean) => {
    if (listenerOnly) {
      return;
    }
    if (playlistRef.current.length > id) {
      sendWebSocketMusicEvent(
        "PLAY",
        playlistRef.current[id].title,
        playlistRef.current[id].artist || "",
        forceNoResume,
      );
    } else {
      console.warn("INDEX OUT OF BOUNDS CAUGHT!");
    }
  };

  const playFirstSong = () => {
    playSongByid(0, true);
  };

  // ⏭ Next song
  const getNextSongName = () => {
    if (listenerOnly) {
      return;
    }
    if (playlistRef.current.length === 0) return null;
    const newIndex = (indexRef.current + 1) % playlistRef.current.length;
    indexRef.current = newIndex; // ✅ CRITICAL
    return playlistRef.current[newIndex]?.title || null;
  };

  const getNextSongArtist = () => {
    if (listenerOnly) {
      return;
    }
    if (playlistRef.current.length === 0) return null;
    const newIndex = (indexRef.current + 1) % playlistRef.current.length;
    indexRef.current = newIndex; // ✅ CRITICAL
    return playlistRef.current[newIndex]?.artist || null;
  };

  // ⏮ Previous song
  const getPreviousSongName = () => {
    if (listenerOnly) {
      return;
    }
    if (playlistRef.current.length === 0) return null;
    const newIndex =
      (indexRef.current - 1 + playlistRef.current.length) %
      playlistRef.current.length;
    indexRef.current = newIndex; // ✅ CRITICAL
    return playlistRef.current[newIndex]?.title || null;
  };

  const getPreviousSongArtist = () => {
    if (listenerOnly) {
      return;
    }
    if (playlistRef.current.length === 0) return null;
    const newIndex =
      (indexRef.current - 1 + playlistRef.current.length) %
      playlistRef.current.length;
    indexRef.current = newIndex; // ✅ CRITICAL
    return playlistRef.current[newIndex]?.artist || null;
  };

  const triggerNextSong = () => {
    let name = getNextSongName();
    let artist = getNextSongArtist();
    sendWebSocketMusicEvent("PLAY", name || "", artist || "", true);
  };

  // 🔁 Load playlist
  const updateSongList = (playlist: PlaylistDTO, randomized: boolean) => {
    console.log(randomized);
    const sorted = [...playlist.songs].sort((a, b) => b.id - a.id);
    playlistRef.current = sorted;
    if (sorted.length > 0 && indexRef.current === -1) {
      indexRef.current = 0; // start with first song if nothing selected
    }
  };

  return {
    audioRef,
    playlistRef,
    indexRef,
    playingSongRef,
    isPlayingRef,
    currentSongState,
    playSong,
    pauseSong,
    getNextSongName,
    getNextSongArtist,
    getPreviousSongName,
    getPreviousSongArtist,
    updateSongList,
    playSongByid,
    playFirstSong,
  };
}
