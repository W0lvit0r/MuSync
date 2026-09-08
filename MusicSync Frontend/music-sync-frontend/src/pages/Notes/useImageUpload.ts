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
      const pos = editor.state.selection.from;
      showUploadingDecoration(editor, pos);
      try {
        const url = await onUploadImage(pageId, file);
        hideUploadingDecoration(editor);
        editor.chain().focus().setImage({ src: url, alt: file.name }).run();
      } catch (err) {
        hideUploadingDecoration(editor);
        setImageError((err as Error).message);
      }
    },
    [editor, onUploadImage, pageId],
  );

  useEffect(() => {
    if (!editor) return;
    editor.storage.imageUpload.triggerFilePicker = () => fileInputRef.current?.click();
    editor.storage.imageUpload.uploadFile = uploadAndInsert;
  }, [editor, uploadAndInsert]);

  return { fileInputRef, imageError, uploadAndInsert };
}
