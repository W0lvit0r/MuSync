export type NoteVisibility = "PRIVATE" | "PUBLIC";
export type NotesScope = "personal" | "party";

export interface NotePageDTO {
  id: number;
  ownerId: number;
  title: string;
  content: string;
  parentPageId: number | null;
  position: number;
  visibility: NoteVisibility;
  children: NotePageDTO[];
}

export interface CreateNotePageRequestDTO {
  title: string;
  parentPageId: number | null;
}

export interface UpdateNotePageRequestDTO {
  title?: string | null;
  content?: string | null;
}

export interface MoveNotePageRequestDTO {
  newParentPageId: number | null;
  newPosition: number;
}

export interface SetNoteVisibilityRequestDTO {
  visibility: NoteVisibility;
}

export interface UploadNoteImageResponseDTO {
  url: string;
}
