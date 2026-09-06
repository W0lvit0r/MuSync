import axios from "axios";
import { api } from "@/services/authService";
import {
  CreateNotePageRequestDTO,
  MoveNotePageRequestDTO,
  NotePageDTO,
  NotesScope,
  SetNoteVisibilityRequestDTO,
  UpdateNotePageRequestDTO,
} from "@/types/NotesTypes";

export async function getNotesTree(
  campaignId: number,
  userId: number,
  scope: NotesScope,
): Promise<NotePageDTO[]> {
  const response = await api.get<NotePageDTO[]>(`/${campaignId}/notes`, {
    params: { userId, scope },
  });
  return response.data;
}

export async function createNotePage(
  campaignId: number,
  userId: number,
  dto: CreateNotePageRequestDTO,
): Promise<NotePageDTO> {
  const response = await api.post<NotePageDTO>(`/${campaignId}/notes`, dto, {
    params: { userId },
  });
  return response.data;
}

export async function updateNotePage(
  campaignId: number,
  userId: number,
  pageId: number,
  dto: UpdateNotePageRequestDTO,
): Promise<NotePageDTO> {
  const response = await api.put<NotePageDTO>(
    `/${campaignId}/notes/${pageId}`,
    dto,
    { params: { userId } },
  );
  return response.data;
}

export async function moveNotePage(
  campaignId: number,
  userId: number,
  pageId: number,
  dto: MoveNotePageRequestDTO,
): Promise<NotePageDTO> {
  const response = await api.put<NotePageDTO>(
    `/${campaignId}/notes/${pageId}/move`,
    dto,
    { params: { userId } },
  );
  return response.data;
}

export async function setNotePageVisibility(
  campaignId: number,
  userId: number,
  pageId: number,
  dto: SetNoteVisibilityRequestDTO,
): Promise<NotePageDTO> {
  const response = await api.put<NotePageDTO>(
    `/${campaignId}/notes/${pageId}/visibility`,
    dto,
    { params: { userId } },
  );
  return response.data;
}

export async function deleteNotePage(
  campaignId: number,
  userId: number,
  pageId: number,
): Promise<void> {
  await api.delete(`/${campaignId}/notes/${pageId}`, { params: { userId } });
}

export function getErrorMessage(err: unknown, fallback: string): string {
  if (
    axios.isAxiosError(err) &&
    typeof err.response?.data?.message === "string"
  ) {
    return err.response.data.message;
  }
  return fallback;
}
