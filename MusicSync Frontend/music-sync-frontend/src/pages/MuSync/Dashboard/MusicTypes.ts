// FILES
export interface MusicTrackDTO {
  id: number;
  title: string;
  filepath: string;
  sourceType: "REMOTE" | "LOCAL";
  artist?: string;
}

export interface AmbienceTrackDTO {
  id: number;
  title: string;
  filepath: string;
  sourceType: "REMOTE" | "LOCAL";
  artist?: string;
}

export interface SoundboardTrackDTO {
  id: number;
  title: string;
  filepath: string;
  sourceType: "REMOTE" | "LOCAL";
  artist?: string;
}

//EVENTS
export interface MusicEvent {
  action: string;
  trackName: string;
  artist: string;
  forceNoResume: boolean;
}

export interface AmbienceEvent {
  action: string;
  trackName: string;
}

export interface SoundboardEvent {
  action: string;
  trackName: string;
}

//PLAYLISTS
export interface PlaylistWriteDTO {
  name: string;
  songIds: number[];
}

export interface PlaylistDTO {
  id: number;
  name: string;
  songs: MusicTrackDTO[];
}

//SOUNDBOARD
export type SoundboardSlot = {
  relativeId: number;
  label: string | null;
  sound: SoundboardTrackDTO | null; // internal music file reference
  color: string | null;
};

export interface SoundboardGroupWriteDTO {
  name: string;
  slots: SoundboardSlotWriteDTO[];
}

export interface SoundboardSlotWriteDTO {
  relativeId: number;
  label: string | null;
  soundId: number | null;
  color: string | null;
}

export interface SoundboardGroupDTO {
  id: number;
  name: string;
  slots: SoundboardSlotDTO[];
}

export interface SoundboardSlotDTO {
  relativeId: number;
  label: string | null;
  sound: SoundboardTrackDTO | null;
  color: string | null;
}

// AMBIENCE
export type AmbienceSlot = {
  relativeId: number;
  label: string | null;
  sound: AmbienceTrackDTO | null; // internal music file reference
  color: string | null;
};

export interface AmbienceGroupWriteDTO {
  name: string;
  slots: AmbienceSlotWriteDTO[];
}

export interface AmbienceSlotWriteDTO {
  relativeId: number;
  label: string | null;
  soundId: number | null;
  color: string | null;
}

export interface AmbienceGroupDTO {
  id: number;
  name: string;
  slots: AmbienceSlotDTO[];
}

export interface AmbienceSlotDTO {
  relativeId: number;
  label: string | null;
  sound: AmbienceTrackDTO | null;
  color: string | null;
}

//Local Music Files
export interface MinimalLocalMusicFile {
  name: string;
  artist: string;
}
