import { useEffect, useRef } from "react";
import { readFile, BaseDirectory } from "@tauri-apps/plugin-fs";
import { AmbienceTrackDTO } from "@/pages/MuSync/Dashboard/MusicTypes";

export function useAmbienceAudioPlayer() {
  const audioRef = useRef<HTMLAudioElement>(new Audio());
  const ambienceListRef = useRef<AmbienceTrackDTO[]>([]);
  const playingSongRef = useRef<AmbienceTrackDTO>(null);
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

  //Ambience
  const loadAndPlayAmbience = async (title: string) => {
    console.log("▶️ Playing:", title);
    let fileData;
    try {
      try {
        fileData = await readFile(`ambience/${title}.ogg`, {
          baseDir: BaseDirectory.AppData,
        });
      } catch {
        fileData = await readFile(`local/ambience/${title}.ogg`, {
          baseDir: BaseDirectory.AppData,
        });
      }
      const blob = new Blob([fileData], { type: "audio/ogg" });
      const blobUrl = URL.createObjectURL(blob);

      const audio = audioRef.current;
      audio.src = blobUrl;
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
  const playAmbience = (soundName: string) => {
    loadAndPlayAmbience(soundName);
    playingSongRef.current =
      ambienceListRef.current.find(
        (ambience) => ambience.title === soundName,
      ) || null;
    console.log("SOUNDNAME:", soundName);
    console.log("AMBIENCES:", ambienceListRef.current);
  };

  const loadAmbiences = (ambiences: AmbienceTrackDTO[]) => {
    ambienceListRef.current = ambiences;
  };

  return {
    audioRef,
    playingSongRef,
    isPlayingRef,
    playAmbience,
    pauseSong,
    loadAmbiences,
  };
}
