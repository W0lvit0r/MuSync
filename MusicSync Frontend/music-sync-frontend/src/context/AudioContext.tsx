import React from "react";
import { createContext, useContext } from "react";
import { usePlaylistAudioPlayer } from "@/hooks/usePlaylistAudioPlayer";
import { useSoundboardMultiAudio } from "@/hooks/useSoundboardMultiAudio";
import { useAmbienceMultiAudio } from "@/hooks/useAmbienceMultiAudio";
import { AMBIENCE_PLAYER_COUNT, SOUNDBOARD_PLAYER_COUNT } from "@/constants";

// infer return types from the hooks so the types always line up with implementation
type MusicController = ReturnType<typeof usePlaylistAudioPlayer>;
type MultiSoundboardAudioController = ReturnType<
  typeof useSoundboardMultiAudio
>;
type MultiAmbienceAudioController = ReturnType<typeof useAmbienceMultiAudio>;

type AudioControllers = {
  music: MusicController;
  ambience: MultiAmbienceAudioController;
  soundboard: MultiSoundboardAudioController;
};

// initial value null — consumers will guard with the custom hook
const AudioContext = createContext<AudioControllers | null>(null);

// explicit typing for provider props
export const AudioProvider: React.FC<{ children: React.ReactNode }> = ({
  children,
}) => {
  const music = usePlaylistAudioPlayer();
  const ambience = useAmbienceMultiAudio(AMBIENCE_PLAYER_COUNT);
  const soundboard = useSoundboardMultiAudio(SOUNDBOARD_PLAYER_COUNT);

  return (
    <AudioContext.Provider value={{ music, ambience, soundboard }}>
      {children}
    </AudioContext.Provider>
  );
};

export function useAudio() {
  const ctx = useContext(AudioContext);
  if (!ctx) throw new Error("useAudio must be used inside <AudioProvider>");
  return ctx;
}
