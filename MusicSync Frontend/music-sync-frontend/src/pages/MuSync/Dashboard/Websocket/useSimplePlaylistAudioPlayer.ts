import { useEffect, useRef } from "react";
import { readFile, BaseDirectory } from "@tauri-apps/plugin-fs";
import { MusicTrackDTO } from "@/pages/MuSync/Dashboard/MusicTypes";

export function useSimplePlaylistAudioPlayer() {
  const songListRef = useRef<MusicTrackDTO[]>([]);
  const audioRef = useRef<HTMLAudioElement>(new Audio());
  const playingSongRef = useRef<MusicTrackDTO>(null);
  const isPlayingRef = useRef<boolean>(false);

  useEffect(() => {
    const audio = audioRef.current;
    audio.volume = 0.2;

    const handleEnded = () => {
      isPlayingRef.current = false;
      playingSongRef.current = null;
    };

    audio.addEventListener("ended", handleEnded);

    return () => {
      audio.removeEventListener("ended", handleEnded);
    };
  }, []);

  //Music
  const loadAndPlay = async (fileName: string, forceNoResume: boolean) => {
    //If something is paused, just resume
    const audio = audioRef.current;
    if (!isPlayingRef.current && audio.src && !forceNoResume) {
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
      console.error(`❌ Error playing file:${fileName}`, err);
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
