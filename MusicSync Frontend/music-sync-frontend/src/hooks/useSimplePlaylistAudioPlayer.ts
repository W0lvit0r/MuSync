import { useEffect, useRef } from "react";
import { readFile, BaseDirectory } from "@tauri-apps/plugin-fs";
import { MusicTrackDTO } from "@/types/MusicTypes";

export function useSimplePlaylistAudioPlayer() {
  const songListRef = useRef<MusicTrackDTO[]>([]);
  const audioRef = useRef<HTMLAudioElement>(new Audio());
  const playingSongRef = useRef<MusicTrackDTO>(null);
  const isPlayingRef = useRef<boolean>(false);
  // Title actually loaded into the audio element. `playingSongRef` is never
  // assigned in this hook (nothing here resolves a title to a MusicTrackDTO),
  // so it cannot answer "is the requested track the one already loaded?".
  const loadedTitleRef = useRef<string | null>(null);

  useEffect(() => {
    const audio = audioRef.current;
    audio.volume = 0.2;

    const handleEnded = () => {
      isPlayingRef.current = false;
      playingSongRef.current = null;
      // The loaded track played out; a later request for it must restart it
      // rather than "resume" at its end position.
      loadedTitleRef.current = null;
    };

    audio.addEventListener("ended", handleEnded);

    return () => {
      audio.removeEventListener("ended", handleEnded);
    };
  }, []);

  const loadAndPlay = async (fileName: string, forceNoResume: boolean) => {
    const audio = audioRef.current;
    // Resume in place only when the requested track really is the loaded one;
    // otherwise a paused player would resume the old track instead of playing
    // the newly requested one (e.g. a song request played by the DM).
    if (
      !isPlayingRef.current &&
      audio.src &&
      !forceNoResume &&
      loadedTitleRef.current === fileName
    ) {
      await audio.play();
      isPlayingRef.current = true;
      return;
    }

    try {
      let fileData;
      try {
        fileData = await readFile(`music/${fileName}.ogg`, {
          baseDir: BaseDirectory.AppData,
        });
      } catch {
        fileData = await readFile(`local/music/${fileName}.ogg`, {
          baseDir: BaseDirectory.AppData,
        });
      }

      const blob = new Blob([fileData], { type: "audio/ogg" });
      const blobUrl = URL.createObjectURL(blob);

      audio.pause();
      audio.currentTime = 0;
      audio.src = "";
      audio.src = blobUrl;
      audio.load();
      loadedTitleRef.current = fileName;
      await audio.play();
      isPlayingRef.current = true;
    } catch (err) {
      console.error(`❌ Error playing file:${fileName}`, err);
    }
  };

  const pauseSong = () => {
    const audio = audioRef.current;
    if (!audio.paused) {
      audio.pause();
      isPlayingRef.current = false;
    }
  };

  const playSong = (fileName: string, forceNoResume: boolean) => {
    loadAndPlay(fileName, forceNoResume);
  };

  return {
    audioRef,
    playingSongRef,
    isPlayingRef,
    songListRef,
    playSong,
    pauseSong,
  };
}
