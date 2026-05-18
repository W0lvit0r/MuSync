import { api } from "./authService";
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
} from "@/types/MusicTypes";
import { SyncDTO } from "@/types/SettingsTypes";
import { invoke } from "@tauri-apps/api/core";

export type DownloadPhase = "music" | "ambience" | "soundboard" | "done";

export interface DownloadProgress {
  phase: DownloadPhase;
  completed: number;
  total: number;
}

// ─── GET FILES ───────────────────────────────────────────────────────────────

export async function getAllMusicFiles(
  campaignId: number,
  localMode: boolean,
): Promise<MusicTrackDTO[]> {
  const response = await api.get<MusicTrackDTO[]>(`/music/all`, {
    params: { campaignId, localMode },
  });
  return response.data;
}

export async function getAllSoundboardFiles(
  campaignId: number,
  localMode: boolean,
): Promise<SoundboardTrackDTO[]> {
  const response = await api.get<SoundboardTrackDTO[]>("/soundboard/all", {
    params: { campaignId, localMode },
  });
  return response.data;
}

export async function getAllAmbienceFiles(
  campaignId: number,
  localMode: boolean,
): Promise<AmbienceTrackDTO[]> {
  const response = await api.get<AmbienceTrackDTO[]>("/ambience/all", {
    params: { campaignId, localMode },
  });
  return response.data;
}

export async function getAllMusicFilesSimple(): Promise<MusicTrackDTO[]> {
  const response = await api.get<MusicTrackDTO[]>(`/music/all`, {
    params: { campaignId: -1, localMode: false },
  });
  return response.data;
}

export async function getAllSoundboardFilesSimple(): Promise<
  SoundboardTrackDTO[]
> {
  const response = await api.get<SoundboardTrackDTO[]>("/soundboard/all", {
    params: { campaignId: -1, localMode: false },
  });
  return response.data;
}

export async function getAllAmbienceFilesSimple(): Promise<AmbienceTrackDTO[]> {
  const response = await api.get<AmbienceTrackDTO[]>("/ambience/all", {
    params: { campaignId: -1, localMode: false },
  });
  return response.data;
}

// ─── DOWNLOAD FILES ───────────────────────────────────────────────────────────

export async function downloadMusicFile(fileId: number, fileName: string) {
  const hasDir = await exists("music", { baseDir: BaseDirectory.AppData });
  if (!hasDir) {
    await mkdir("music", { baseDir: BaseDirectory.AppData });
  }

  const hasFile = await exists(`music/${fileName}.ogg`, {
    baseDir: BaseDirectory.AppData,
  });
  if (hasFile) return;

  const response = await api.get("/music/download/" + fileId, {
    responseType: "arraybuffer",
  });
  await writeFile(`music/${fileName}.ogg`, new Uint8Array(response.data), {
    baseDir: BaseDirectory.AppData,
  });
}

export async function downloadSoundboardFile(fileId: number, fileName: string) {
  const hasDir = await exists("soundboard", { baseDir: BaseDirectory.AppData });
  if (!hasDir) {
    await mkdir("soundboard", { baseDir: BaseDirectory.AppData });
  }

  const hasFile = await exists(`soundboard/${fileName}.ogg`, {
    baseDir: BaseDirectory.AppData,
  });
  if (hasFile) return;

  const response = await api.get("/soundboard/download/" + fileId, {
    responseType: "arraybuffer",
  });
  await writeFile(
    `soundboard/${fileName}.ogg`,
    new Uint8Array(response.data),
    { baseDir: BaseDirectory.AppData },
  );
}

export async function downloadAmbienceFile(fileId: number, fileName: string) {
  const hasDir = await exists("ambience", { baseDir: BaseDirectory.AppData });
  if (!hasDir) {
    await mkdir("ambience", { baseDir: BaseDirectory.AppData });
  }

  const hasFile = await exists(`ambience/${fileName}.ogg`, {
    baseDir: BaseDirectory.AppData,
  });
  if (hasFile) return;

  const response = await api.get("/ambience/download/" + fileId, {
    responseType: "arraybuffer",
  });
  await writeFile(`ambience/${fileName}.ogg`, new Uint8Array(response.data), {
    baseDir: BaseDirectory.AppData,
  });
}

export async function downloadAllMusicFiles(
  onProgress?: (progress: DownloadProgress) => void,
) {
  const musicFiles = await getAllMusicFilesSimple();
  const ambienceFiles = await getAllAmbienceFilesSimple();
  const soundboardFiles = await getAllSoundboardFilesSimple();

  let completed = 0;
  for (const file of musicFiles) {
    await downloadMusicFile(file.id, file.title);
    onProgress?.({ phase: "music", completed: ++completed, total: musicFiles.length });
  }

  completed = 0;
  for (const file of ambienceFiles) {
    await downloadAmbienceFile(file.id, file.title);
    onProgress?.({ phase: "ambience", completed: ++completed, total: ambienceFiles.length });
  }

  completed = 0;
  for (const file of soundboardFiles) {
    await downloadSoundboardFile(file.id, file.title);
    onProgress?.({ phase: "soundboard", completed: ++completed, total: soundboardFiles.length });
  }

  onProgress?.({ phase: "done", completed: 1, total: 1 });
}

// ─── PLAYLISTS ────────────────────────────────────────────────────────────────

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
  const dto: PlaylistWriteDTO = { name, songIds };
  const response = await api.post<PlaylistDTO>("/playlist/" + campaignId, dto);
  return response.data;
}

export async function editPlaylist(
  name: string,
  songIds: number[],
  playlistId: number,
) {
  const dto: PlaylistWriteDTO = { name, songIds };
  const response = await api.put<PlaylistDTO>("/playlist/" + playlistId, dto);
  return response.data;
}

export async function deletePlaylist(playlistId: number) {
  const response = await api.delete("/playlist/" + playlistId);
  return response.data;
}

// ─── SOUNDBOARD GROUPS ────────────────────────────────────────────────────────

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
  const slotArray: SoundboardSlotWriteDTO[] = slots.map((slot) => ({
    relativeId: slot.relativeId,
    label: slot.label || null,
    soundId: slot.sound?.id || null,
    color: slot.color || null,
  }));
  const dto: SoundboardGroupWriteDTO = { name, slots: slotArray };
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
  const slotArray: SoundboardSlotWriteDTO[] = slots.map((slot) => ({
    relativeId: slot.relativeId,
    label: slot.label || null,
    soundId: slot.sound?.id || null,
    color: slot?.color || null,
  }));
  const dto: SoundboardGroupWriteDTO = { name, slots: slotArray };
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
    { headers: { "Content-Type": "application/json" } },
  );
  return response.data;
}

export async function deleteSoundboardGroup(soundboardId: number) {
  const response = await api.delete("/soundboardgroup/" + soundboardId);
  return response.data;
}

// ─── AMBIENCE GROUPS ─────────────────────────────────────────────────────────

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
  const slotArray: AmbienceSlotWriteDTO[] = slots.map((slot) => ({
    relativeId: slot.relativeId,
    label: slot.label || null,
    soundId: slot.sound?.id || null,
    color: slot.color || null,
  }));
  const dto: AmbienceGroupWriteDTO = { name, slots: slotArray };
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
  const slotArray: AmbienceSlotWriteDTO[] = slots.map((slot) => ({
    relativeId: slot.relativeId,
    label: slot.label || null,
    soundId: slot.sound?.id || null,
    color: slot?.color || null,
  }));
  const dto: AmbienceGroupWriteDTO = { name, slots: slotArray };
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
    { headers: { "Content-Type": "application/json" } },
  );
  return response.data;
}

export async function deleteAmbienceGroup(ambienceId: number) {
  const response = await api.delete("/ambiencegroup/" + ambienceId);
  return response.data;
}

// ─── LOCAL FILES ──────────────────────────────────────────────────────────────

export async function gatherAllLocalFiles(): Promise<SyncDTO> {
  const [musicTitles, ambienceTitles, soundboardTitles] = await Promise.all([
    gatherLocalMusicFiles(),
    gatherLocalAmbienceFiles(),
    gatherLocalSoundboardFiles(),
  ]);
  return { musicTitles, ambienceTitles, soundboardTitles };
}

export async function gatherLocalMusicFiles(): Promise<MinimalLocalMusicFile[]> {
  return await invoke<MinimalLocalMusicFile[]>("gather_local_music_files");
}

export async function gatherLocalAmbienceFiles(): Promise<string[]> {
  const entries = await readDir("local\\ambience", {
    baseDir: BaseDirectory.AppData,
  });
  return entries
    .filter((e) => e.isFile && e.name?.toLowerCase().endsWith(".ogg"))
    .map((e) => e.name!.replace(/\.ogg$/i, ""));
}

export async function gatherLocalSoundboardFiles(): Promise<string[]> {
  const entries = await readDir("local\\soundboard", {
    baseDir: BaseDirectory.AppData,
  });
  return entries
    .filter((e) => e.isFile && e.name?.toLowerCase().endsWith(".ogg"))
    .map((e) => e.name!.replace(/\.ogg$/i, ""));
}
