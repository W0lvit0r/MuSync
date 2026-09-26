// Audio player slot counts
export const AMBIENCE_PLAYER_COUNT = 2;
export const SOUNDBOARD_PLAYER_COUNT = 10;
// Owner dashboard uses more soundboard slots for local control
export const OWNER_SOUNDBOARD_PLAYER_COUNT = 10;

// localStorage keys for persisting volume slider positions (0.0–1.0 linear)
export const STORAGE_KEY_VOL_MUSIC = "musync_vol_music";
export const STORAGE_KEY_VOL_AMBIENCE = "musync_vol_ambience";
export const STORAGE_KEY_VOL_SOUNDBOARD = "musync_vol_soundboard";

// Default slider position when nothing is stored yet
export const DEFAULT_VOLUME_SLIDER = 0.2;
