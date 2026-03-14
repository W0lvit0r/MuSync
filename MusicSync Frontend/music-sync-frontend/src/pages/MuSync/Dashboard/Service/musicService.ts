import { api } from "@/pages/Login/apiService";
import {
  writeFile,
  exists,
  mkdir,
  BaseDirectory,
  readDir,
} from "@tauri-apps/plugin-fs";
import {
  AmbienceTrackDTO,
  MusicTrackDTO,
  PlaylistDTO,
  PlaylistWriteDTO,
  SoundboardTrackDTO,
  SoundboardGroupDTO,
  SoundboardGroupWriteDTO,
  SoundboardSlot,
  SoundboardSlotWriteDTO,
  AmbienceGroupDTO,
  AmbienceSlotWriteDTO,
  AmbienceGroupWriteDTO,
  AmbienceSlot,
  MinimalLocalMusicFile,
} from "@/pages/MuSync/Dashboard/MusicTypes";
import { SyncDTO } from "./SettingsTypes";
import { invoke } from "@tauri-apps/api/core";

export type DownloadPhase = "music" | "ambience" | "soundboard" | "done";

export interface DownloadProgress {
  phase: DownloadPhase;
  completed: number;
  total: number;
}

/*
   __________________   ____________    ___________
  / ____/ ____/_  __/  / ____/  _/ /   / ____/ ___/
 / / __/ __/   / /    / /_   / // /   / __/  \__ \ 
/ /_/ / /___  / /    / __/ _/ // /___/ /___ ___/ / 
\____/_____/ /_/    /_/   /___/_____/_____//____/  
*/

export async function getAllMusicFiles(
  campaignId: number,
  localMode: boolean,
): Promise<MusicTrackDTO[]> {
  const response = await api.get<MusicTrackDTO[]>(`/music/all`, {
    params: {
      campaignId: campaignId,
      localMode: localMode,
    },
  });
  return response.data;
}

export async function getAllSoundboardFiles(
  campaignId: number,
  localMode: boolean,
): Promise<SoundboardTrackDTO[]> {
  const response = await api.get<SoundboardTrackDTO[]>("/soundboard/all", {
    params: {
      campaignId: campaignId,
      localMode: localMode,
    },
  });
  console.log("LOCALMODE: ON");
  console.log(response);
  return response.data;
}

export async function getAllAmbienceFiles(
  campaignId: number,
  localMode: boolean,
): Promise<AmbienceTrackDTO[]> {
  const response = await api.get<AmbienceTrackDTO[]>("/ambience/all", {
    params: {
      campaignId: campaignId,
      localMode: localMode,
    },
  });
  return response.data;
}

export async function getAllMusicFilesSimple(): Promise<MusicTrackDTO[]> {
  const response = await api.get<MusicTrackDTO[]>(`/music/all`, {
    params: {
      campaignId: -1,
      localMode: false,
    },
  });
  return response.data;
}

export async function getAllSoundboardFilesSimple(): Promise<
  SoundboardTrackDTO[]
> {
  const response = await api.get<SoundboardTrackDTO[]>("/soundboard/all", {
    params: {
      campaignId: -1,
      localMode: false,
    },
  });
  console.log("LOCALMODE: OFF");
  console.log(response);
  return response.data;
}

export async function getAllAmbienceFilesSimple(): Promise<AmbienceTrackDTO[]> {
  const response = await api.get<AmbienceTrackDTO[]>("/ambience/all", {
    params: {
      campaignId: -1,
      localMode: false,
    },
  });
  return response.data;
}

/*
    ____  ____ _       ___   ____    ____  ___    ____  _____
   / __ \/ __ \ |     / / | / / /   / __ \/   |  / __ \/ ___/
  / / / / / / / | /| / /  |/ / /   / / / / /| | / / / /\__ \ 
 / /_/ / /_/ /| |/ |/ / /|  / /___/ /_/ / ___ |/ /_/ /___/ / 
/_____/\____/ |__/|__/_/ |_/_____/\____/_/  |_/_____//____/  
*/

// ✅ Download a single file and store locally
export async function downloadMusicFile(fileId: number, fileName: string) {
  // Ensure "music" folder exists
  const hasDir = await exists("music", { baseDir: BaseDirectory.AppData });
  if (!hasDir) {
    await mkdir("music", { baseDir: BaseDirectory.AppData });
  }

  const hasFile = await exists(`music/${fileName}.ogg`, {
    baseDir: BaseDirectory.AppData,
  });
  if (hasFile) {
    console.log(`File ${fileName} already exists.`);
    return;
  }

  // Fetch from backend
  const response = await api.get("/music/download/" + fileId, {
    responseType: "arraybuffer",
  });
  const bytes = new Uint8Array(response.data);

  // Save to local app data directory
  await writeFile(`music/${fileName}.ogg`, bytes, {
    baseDir: BaseDirectory.AppData,
  });
}

// ✅ Download a single file and store locally
export async function downloadSoundboardFile(fileId: number, fileName: string) {
  // Ensure "soundboard" folder exists
  const hasDir = await exists("soundboard", { baseDir: BaseDirectory.AppData });
  if (!hasDir) {
    await mkdir("soundboard", { baseDir: BaseDirectory.AppData });
  }

  const hasFile = await exists(`soundboard/${fileName}.ogg`, {
    baseDir: BaseDirectory.AppData,
  });
  if (hasFile) {
    console.log(`File ${fileName} already exists.`);
    return;
  }

  // Fetch from backend
  const response = await api.get("/soundboard/download/" + fileId, {
    responseType: "arraybuffer",
  });
  const bytes = new Uint8Array(response.data);

  // Save to local app data directory
  await writeFile(`soundboard/${fileName}.ogg`, bytes, {
    baseDir: BaseDirectory.AppData,
  });
}

// ✅ Download a single file and store locally
export async function downloadAmbienceFile(fileId: number, fileName: string) {
  // Ensure "ambience" folder exists
  const hasDir = await exists("ambience", { baseDir: BaseDirectory.AppData });
  if (!hasDir) {
    await mkdir("ambience", { baseDir: BaseDirectory.AppData });
  }

  const hasFile = await exists(`ambience/${fileName}.ogg`, {
    baseDir: BaseDirectory.AppData,
  });
  if (hasFile) {
    console.log(`File ${fileName} already exists.`);
    return;
  }

  // Fetch from backend
  const response = await api.get("/ambience/download/" + fileId, {
    responseType: "arraybuffer",
  });
  const bytes = new Uint8Array(response.data);

  // Save to local app data directory
  await writeFile(`ambience/${fileName}.ogg`, bytes, {
    baseDir: BaseDirectory.AppData,
  });
}

// ✅ Download all songs
export async function downloadAllMusicFiles(
  onProgress?: (progress: DownloadProgress) => void,
) {
  const musicFiles = await getAllMusicFilesSimple();
  const ambienceFiles = await getAllAmbienceFilesSimple();
  const soundboardFiles = await getAllSoundboardFilesSimple();

  console.log(musicFiles);

  // 🎵 MUSIC
  let completed = 0;
  for (const file of musicFiles) {
    await downloadMusicFile(file.id, file.title);
    completed++;

    onProgress?.({
      phase: "music",
      completed,
      total: musicFiles.length,
    });
  }

  // 🌫️ AMBIENCE
  completed = 0;
  for (const file of ambienceFiles) {
    await downloadAmbienceFile(file.id, file.title);
    completed++;

    onProgress?.({
      phase: "ambience",
      completed,
      total: ambienceFiles.length,
    });
  }

  // 🎚️ SOUNDBOARD
  completed = 0;
  for (const file of soundboardFiles) {
    await downloadSoundboardFile(file.id, file.title);
    completed++;

    onProgress?.({
      phase: "soundboard",
      completed,
      total: soundboardFiles.length,
    });
  }

  onProgress?.({
    phase: "done",
    completed: 1,
    total: 1,
  });
}

/*
    ____  __    _____  ____    ____________________
   / __ \/ /   /   \ \/ / /   /  _/ ___/_  __/ ___/
  / /_/ / /   / /| |\  / /    / / \__ \ / /  \__ \ 
 / ____/ /___/ ___ |/ / /____/ / ___/ // /  ___/ / 
/_/   /_____/_/  |_/_/_____/___//____//_/  /____/ 
*/
export async function getAllPlaylist(
  campaignId: number,
): Promise<PlaylistDTO[]> {
  const response = await api.get<PlaylistDTO[]>(
    "/playlist/" + campaignId + "/all",
  );
  return response.data;
}

export async function createPaylist(
  name: string,
  songIds: number[],
  campaignId: number,
): Promise<PlaylistDTO> {
  let dto: PlaylistWriteDTO = {
    name: name,
    songIds: songIds,
  };

  const response = await api.post<PlaylistDTO>("/playlist/" + campaignId, dto);
  return response.data;
}

export async function editPlaylist(
  name: string,
  songIds: number[],
  playlistId: number,
) {
  let dto: PlaylistWriteDTO = {
    name: name,
    songIds: songIds,
  };

  const response = await api.put<PlaylistDTO>("/playlist/" + playlistId, dto);
  return response.data;
}

export async function deletePlaylist(playlistId: number) {
  const response = await api.delete("/playlist/" + playlistId);
  return response.data;
}

/*
   __________  ____  __  ______  _____     __   _____ ____  __  ___   ______  ____  ____  ___    ____  ____     _ 
  / ____/ __ \/ __ \/ / / / __ \/ ___/   _/_/  / ___// __ \/ / / / | / / __ \/ __ )/ __ \/   |  / __ \/ __ \   | |
 / / __/ /_/ / / / / / / / /_/ /\__ \   / /    \__ \/ / / / / / /  |/ / / / / __  / / / / /| | / /_/ / / / /   / /
/ /_/ / _, _/ /_/ / /_/ / ____/___/ /  / /    ___/ / /_/ / /_/ / /|  / /_/ / /_/ / /_/ / ___ |/ _, _/ /_/ /   / / 
\____/_/ |_|\____/\____/_/    /____/  / /    /____/\____/\____/_/ |_/_____/_____/\____/_/  |_/_/ |_/_____/  _/_/  
                                      |_|                                                                  /_/   
*/
export async function getAllSoundboardGroups(
  campaignId: number,
): Promise<SoundboardGroupDTO[]> {
  const response = await api.get<SoundboardGroupDTO[]>(
    "/soundboardgroup/" + campaignId + "/all",
  );
  return response.data;
}

export async function createSoundboardGroup(
  name: string,
  slots: SoundboardSlot[],
  campaignId: number,
): Promise<SoundboardGroupDTO> {
  let slotArray: SoundboardSlotWriteDTO[] = [];

  // Add slots
  slots.forEach((slot) => {
    let dto: SoundboardSlotWriteDTO = {
      relativeId: slot.relativeId,
      label: slot.label || null,
      soundId: slot.sound?.id || null,
      color: slot.color || null,
    };
    slotArray.push(dto);
  });

  let dto: SoundboardGroupWriteDTO = {
    name: name,
    slots: slotArray,
  };

  const response = await api.post<SoundboardGroupDTO>(
    "/soundboardgroup/" + campaignId,
    dto,
  );
  return response.data;
}

export async function editSoundboardGroup(
  name: string,
  slots: SoundboardSlot[],
  soundboardId: number,
) {
  let slotArray: SoundboardSlotWriteDTO[] = [];

  // Add slots
  slots.forEach((slot) => {
    let dto: SoundboardSlotWriteDTO = {
      relativeId: slot.relativeId,
      label: slot.label || null,
      soundId: slot.sound?.id || null,
      color: slot?.color || null,
    };
    slotArray.push(dto);
  });

  let dto: SoundboardGroupWriteDTO = {
    name: name,
    slots: slotArray,
  };

  const response = await api.put<SoundboardGroupDTO>(
    "/soundboardgroup/" + soundboardId,
    dto,
  );
  return response.data;
}

export async function editSoundboardGroupName(
  name: string,
  soundboardId: number,
) {
  const response = await api.put(
    `/soundboardgroup/changeName/${soundboardId}`,
    { name },
    {
      headers: { "Content-Type": "application/json" },
    },
  );
  return response.data;
}

export async function deleteSoundboardGroup(soundboardId: number) {
  const response = await api.delete("/soundboardgroup/" + soundboardId);
  return response.data;
}

/*
   _____ _____   ____  _    _ _____   _____    __        __  __ ____ _____ ______ _   _  _____ ________  
  / ____|  __ \ / __ \| |  | |  __ \ / ____|  / /  /\   |  \/  |  _ \_   _|  ____| \ | |/ ____|  ____\ \ 
 | |  __| |__) | |  | | |  | | |__) | (___   | |  /  \  | \  / | |_) || | | |__  |  \| | |    | |__   | |
 | | |_ |  _  /| |  | | |  | |  ___/ \___ \  | | / /\ \ | |\/| |  _ < | | |  __| | . ` | |    |  __|  | |
 | |__| | | \ \| |__| | |__| | |     ____) | | |/ ____ \| |  | | |_) || |_| |____| |\  | |____| |____ | |
  \_____|_|  \_\\____/ \____/|_|    |_____/  | /_/    \_\_|  |_|____/_____|______|_| \_|\_____|______|| |
                                              \_\                                                    /_/ 
*/
export async function getAllAmbienceGroups(
  campaignId: number,
): Promise<AmbienceGroupDTO[]> {
  const response = await api.get<AmbienceGroupDTO[]>(
    "/ambiencegroup/" + campaignId + "/all",
  );
  return response.data;
}

export async function createAmbienceGroup(
  name: string,
  slots: AmbienceSlot[],
  campaignId: number,
): Promise<AmbienceGroupDTO> {
  let slotArray: AmbienceSlotWriteDTO[] = [];

  // Add slots
  slots.forEach((slot) => {
    let dto: AmbienceSlotWriteDTO = {
      relativeId: slot.relativeId,
      label: slot.label || null,
      soundId: slot.sound?.id || null,
      color: slot.color || null,
    };
    slotArray.push(dto);
  });

  let dto: AmbienceGroupWriteDTO = {
    name: name,
    slots: slotArray,
  };

  const response = await api.post<AmbienceGroupDTO>(
    "/ambiencegroup/" + campaignId,
    dto,
  );
  return response.data;
}

export async function editAmbienceGroup(
  name: string,
  slots: AmbienceSlot[],
  ambienceId: number,
) {
  let slotArray: AmbienceSlotWriteDTO[] = [];

  // Add slots
  slots.forEach((slot) => {
    let dto: AmbienceSlotWriteDTO = {
      relativeId: slot.relativeId,
      label: slot.label || null,
      soundId: slot.sound?.id || null,
      color: slot?.color || null,
    };
    slotArray.push(dto);
  });

  let dto: AmbienceGroupWriteDTO = {
    name: name,
    slots: slotArray,
  };

  const response = await api.put<AmbienceGroupDTO>(
    "/ambiencegroup/" + ambienceId,
    dto,
  );
  return response.data;
}

export async function editAmbienceGroupName(name: string, ambienceId: number) {
  const response = await api.put(
    `/ambiencegroup/changeName/${ambienceId}`,
    { name },
    {
      headers: { "Content-Type": "application/json" },
    },
  );
  return response.data;
}

export async function deleteAmbienceGroup(ambienceId: number) {
  const response = await api.delete("/ambiencegroup/" + ambienceId);
  return response.data;
}

//LOCAL FILES
export async function gatherAllLocalFiles(): Promise<SyncDTO> {
  const [musicTitles, ambienceTitles, soundboardTitles] = await Promise.all([
    gatherLocalMusicFiles(),
    gatherLocalAmbienceFiles(),
    gatherLocalSoundboardFiles(),
  ]);

  const dto: SyncDTO = {
    musicTitles,
    ambienceTitles,
    soundboardTitles,
  };

  console.log(dto);

  return dto;
}

export async function gatherLocalMusicFiles(): Promise<
  MinimalLocalMusicFile[]
> {
  return await invoke<MinimalLocalMusicFile[]>("gather_local_music_files");
}

export async function gatherLocalAmbienceFiles(): Promise<string[]> {
  const entries = await readDir("local\\ambience", {
    baseDir: BaseDirectory.AppData,
  });

  return entries
    .filter(
      (entry) => entry.isFile && entry.name?.toLowerCase().endsWith(".ogg"),
    )
    .map((entry) => entry.name!.replace(/\.ogg$/i, ""));
}

export async function gatherLocalSoundboardFiles(): Promise<string[]> {
  const entries = await readDir("local\\soundboard", {
    baseDir: BaseDirectory.AppData,
  });

  return entries
    .filter(
      (entry) => entry.isFile && entry.name?.toLowerCase().endsWith(".ogg"),
    )
    .map((entry) => entry.name!.replace(/\.ogg$/i, ""));
}
