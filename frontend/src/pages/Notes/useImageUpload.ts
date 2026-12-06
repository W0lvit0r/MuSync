import { useCallback, useEffect, useRef, useState } from "react";
import { Editor } from "@tiptap/react";
import { showUploadingDecoration, hideUploadingDecoration } from "./imageUploadExtension";

const ALLOWED_IMAGE_TYPES = ["image/jpeg", "image/png", "image/gif", "image/webp"];
const MAX_IMAGE_BYTES = 5 * 1024 * 1024;

export function useImageUpload(
  editor: Editor | null,
  onUploadImage: (pageId: number, file: File) => Promise<string>,
  pageId: number | undefined,
) {
  const [imageError, setImageError] = useState<string | null>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);

  // Tracks the page currently open, independent of the pageId a given
  // uploadAndInsert call captured at its start. Compared against that
  // captured value once the upload resolves, so an upload that outlives a
  // page switch doesn't insert its image into whatever page happens to be
  // open when it finishes. Mirrors the staleness-guard pattern used by
  // NotesEditor's own pendingRef and useNotesData's fetchTree requestIdRef.
  const currentPageIdRef = useRef(pageId);
  currentPageIdRef.current = pageId;

  const uploadAndInsert = useCallback(
    async (file: File) => {
      if (!editor || pageId === undefined) return;
      if (!ALLOWED_IMAGE_TYPES.includes(file.type)) {
        setImageError(`Unsupported file type: ${file.type}`);
        return;
      }
      if (file.size > MAX_IMAGE_BYTES) {
        setImageError("Image is larger than 5MB.");
        return;
      }
      setImageError(null);
      const uploadPageId = pageId; // capture the page this upload was started for
      const pos = editor.state.selection.from;
      showUploadingDecoration(editor, pos);
      try {
        const url = await onUploadImage(uploadPageId, file);
        // The editor may have been destroyed (page navigated away from) or
        // the user may have switched to a different page while the upload
        // was in flight. Either way, inserting now would either throw
        // (destroyed editor) or land the image in the wrong page's content.
        if (editor.isDestroyed || currentPageIdRef.current !== uploadPageId) return;
        hideUploadingDecoration(editor);
        editor.chain().focus().setImage({ src: url, alt: file.name }).run();
      } catch (err) {
        if (!editor.isDestroyed) hideUploadingDecoration(editor);
        // Match useNotesData's fetchTree convention: silently discard a
        // superseded request's outcome rather than surfacing an error for
        // a page the user is no longer on.
        if (currentPageIdRef.current !== uploadPageId) return;
        setImageError(err instanceof Error ? err.message : "Failed to upload image.");
      }
    },
    [editor, onUploadImage, pageId],
  );

  useEffect(() => {
    if (!editor) return;
    editor.storage.imageUpload.triggerFilePicker = () => fileInputRef.current?.click();
    editor.storage.imageUpload.uploadFile = uploadAndInsert;
  }, [editor, uploadAndInsert]);

  // Clear any error left over from the previous page so it doesn't persist
  // as a stale banner after switching pages.
  useEffect(() => {
    setImageError(null);
  }, [pageId]);

  return { fileInputRef, imageError, uploadAndInsert };
}
