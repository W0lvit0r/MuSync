import { useEffect, useRef } from "react";
import { readFile, BaseDirectory } from "@tauri-apps/plugin-fs";

export function useSoundboardAudioPlayer() {
  const audioRef = useRef<HTMLAudioElement>(new Audio());
  const playingSoundRef = useRef<string>(null);
  const isPlayingRef = useRef<boolean>(false);

  useEffect(() => {
    const audio = audioRef.current;
    audio.volume = 0.2;

    const handleEnded = () => {
      isPlayingRef.current = false;
      playingSoundRef.current = null;
    };

    audio.addEventListener("ended", handleEnded);

    return () => {
      audio.removeEventListener("ended", handleEnded);
    };
  }, []);

  //Soundboard
  const loadAndPlaySound = async (title: string) => {
    console.log("▶️ Playing:", title);

    try {
      let fileData;

      try {
        fileData = await readFile(`soundboard/${title}.ogg`, {
          baseDir: BaseDirectory.AppData,
        });
      } catch {
        fileData = await readFile(`local/soundboard/${title}.ogg`, {
          baseDir: BaseDirectory.AppData,
        });
      }
      const blob = new Blob([fileData], { type: "audio/ogg" });
      const blobUrl = URL.createObjectURL(blob);

      const audio = audioRef.current;
      playingSoundRef.current = title;
      audio.src = blobUrl;
      await audio.play();
      isPlayingRef.current = true;
    } catch (err) {
      console.error("❌ Error playing file:", err);
    }
  };

  // ▶️ Play specific song by title
  const playSound = (soundName: string) => {
    loadAndPlaySound(soundName);
  };

  return {
    audioRef,
    playingSoundRef,
    isPlayingRef,
    playSound,
  };
}
