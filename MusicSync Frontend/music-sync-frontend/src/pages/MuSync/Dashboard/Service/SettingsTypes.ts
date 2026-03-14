import { MinimalLocalMusicFile } from "../MusicTypes";

export interface SettingsDTO {
  campaignName: string;
  localMode: boolean;
}

export interface SyncDTO {
  musicTitles: MinimalLocalMusicFile[];
  ambienceTitles: string[];
  soundboardTitles: string[];
}
