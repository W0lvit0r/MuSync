import axios from "axios";
import { api } from "@/services/authService";
import {
  CreateNotePageRequestDTO,
  MoveNotePageRequestDTO,
  NotePageDTO,
  NotesScope,
  SetNoteVisibilityRequestDTO,
  UpdateNotePageRequestDTO,
  UploadNoteImageResponseDTO,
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

// As of this commit, the backend endpoint this calls (POST
// /{campaignId}/notes/{pageId}/images) does not exist yet -- this feature
// is not yet wired end-to-end in production.
export async function uploadNotePageImage(
  campaignId: number,
  userId: number,
  pageId: number,
  file: File,
): Promise<UploadNoteImageResponseDTO> {
  const formData = new FormData();
  formData.append("file", file);
  // The shared `api` instance defaults to Content-Type: application/json
  // (authService.ts), which silently overrides FormData's own multipart
  // detection unless explicitly cleared here -- verified directly against
  // this axios version: without this override, the request still goes out
  // as application/json instead of multipart/form-data.
  const response = await api.post<UploadNoteImageResponseDTO>(
    `/${campaignId}/notes/${pageId}/images`,
    formData,
    { params: { userId }, headers: { "Content-Type": undefined } },
  );
  return response.data;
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
