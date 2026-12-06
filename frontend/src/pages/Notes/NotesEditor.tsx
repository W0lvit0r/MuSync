import { useEffect, useRef, useState } from "react";
import { useEditor, EditorContent } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import {
  Bold as BoldIcon,
  Heading1,
  Heading2,
  Italic as ItalicIcon,
  List,
  ListOrdered,
  Lock,
  Redo as RedoIcon,
  Underline as UnderlineIcon,
  Undo as UndoIcon,
  Unlock,
} from "lucide-react";
import { cn } from "@/lib/utils";
import ToolbarButton from "./ToolbarButton";
import NotesBubbleMenu from "./NotesBubbleMenu";
import NotesTableMenu from "./NotesTableMenu";
import { SlashCommand } from "./slashCommandExtension";
import { useImageUpload } from "./useImageUpload";
import { TableKit } from "@tiptap/extension-table";
import Image from "@tiptap/extension-image";
import { ImageUpload } from "./imageUploadExtension";
import { NotePageDTO, NoteVisibility, UpdateNotePageRequestDTO } from "@/types/NotesTypes";
import { sanitizeNoteContent } from "./sanitizeNoteContent";

export interface NotesEditorProps {
  page: NotePageDTO | null;
  isOwnPage: boolean;
  onUpdate: (pageId: number, dto: UpdateNotePageRequestDTO) => Promise<void>;
  onSetVisibility: (pageId: number, visibility: NoteVisibility) => Promise<void>;
  onUploadImage: (pageId: number, file: File) => Promise<string>;
}

// The toolbar only exposes bold/italic/underline/H1/H2/bullet/numbered-list/
// undo/redo, but StarterKit enables several other content producers by
// default (blockquote via "> ", code via backticks, code blocks via "```",
// horizontal rules via "---", strikethrough via "~~x~~", and autolinking of
// pasted/typed URLs). None of their tags are in sanitizeNoteContent's
// allowlist, so anything typed via those input rules would render, autosave
// unsanitized, and then silently lose its formatting (or vanish entirely,
// for horizontal rules) the next time the page loads and gets sanitized.
// Disable them explicitly so the schema never accepts more than the toolbar
// can produce. Exported for the schema regression test.
export const noteEditorExtensions = [
  StarterKit.configure({
    heading: { levels: [1, 2] },
    blockquote: false,
    code: false,
    codeBlock: false,
    horizontalRule: false,
    link: false,
    strike: false,
  }),
  SlashCommand,
  // resizable is already Table's own default; set it explicitly anyway so a
  // future Tiptap version changing that default can't silently turn column
  // resizing on (the same lesson Phase A's review drew from StarterKit's own
  // unlisted defaults).
  TableKit.configure({
    table: { resizable: false },
  }),
  // Corner-only handles with aspect ratio always preserved, matching the
  // most common resize UX (Google Docs, Word) -- no free-form
  // width/height distortion, which nothing in this app calls for.
  Image.configure({
    resize: {
      enabled: true,
      directions: ["top-left", "top-right", "bottom-left", "bottom-right"],
      minWidth: 80,
      minHeight: 80,
      alwaysPreserveAspectRatio: true,
    },
  }),
  ImageUpload,
];

export default function NotesEditor({
  page,
  isOwnPage,
  onUpdate,
  onSetVisibility,
  onUploadImage,
}: NotesEditorProps) {
  const [title, setTitle] = useState(page?.title ?? "");
  const [content, setContent] = useState(page?.content ?? "");
  const [dirty, setDirty] = useState(false);
  const [visibility, setVisibilityState] = useState<NoteVisibility>(
    page?.visibility ?? "PRIVATE",
  );
  const [visibilityError, setVisibilityError] = useState<string | null>(null);
  const [saveError, setSaveError] = useState<string | null>(null);
  const pendingRef = useRef<{
    pageId: number;
    title: string;
    content: string;
  } | null>(null);
  const editorContentRef = useRef<HTMLDivElement>(null);

  function markDirty(nextTitle: string, nextContent: string) {
    if (!page) return;
    pendingRef.current = { pageId: page.id, title: nextTitle, content: nextContent };
    setSaveError(null);
    setDirty(true);
  }

  const editor = useEditor({
    extensions: noteEditorExtensions,
    content: "",
    editable: isOwnPage,
    // Tiptap v3's useEditor no longer force-rerenders the component on every
    // transaction by default. Toolbar state (isActive/can().undo()) depends
    // on picking up transactions that don't touch the document at all (e.g.
    // toggling a mark on a collapsed selection just updates stored marks),
    // so opt back in to the legacy always-rerender behavior.
    shouldRerenderOnTransaction: true,
    onUpdate: ({ editor }) => {
      const html = editor.getHTML();
      setContent(html);
      markDirty(title, html);
    },
  });

  const { fileInputRef, imageError, uploadAndInsert } = useImageUpload(
    editor,
    onUploadImage,
    page?.id,
  );

  useEffect(() => {
    pendingRef.current = null;
    setTitle(page?.title ?? "");
    setContent(page?.content ?? "");
    setVisibilityState(page?.visibility ?? "PRIVATE");
    setVisibilityError(null);
    setSaveError(null);
    setDirty(false);
    editor?.commands.setContent(sanitizeNoteContent(page?.content ?? ""), {
      emitUpdate: false,
    });
    // Only reset when a *different* page is opened.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [page?.id]);

  useEffect(() => {
    // Pass `false` for emitUpdate: Tiptap's setEditable fires an "update"
    // event by default even though the document content hasn't changed,
    // which would otherwise mark the page dirty and trigger a spurious
    // autosave whenever isOwnPage/editor identity settles after mount.
    editor?.setEditable(isOwnPage, false);
  }, [isOwnPage, editor]);

  useEffect(() => {
    if (!dirty || !page) return;
    const timeout = setTimeout(() => {
      onUpdate(page.id, { title, content })
        .then(() => {
          pendingRef.current = null;
        })
        .catch((err) => {
          setSaveError((err as Error).message);
        });
      setDirty(false);
    }, 800);
    return () => clearTimeout(timeout);
  }, [title, content, dirty, page, onUpdate]);

  // Flush any pending unsaved edit when switching away from this page or
  // unmounting, so edits typed within the debounce window are never lost.
  useEffect(() => {
    return () => {
      if (pendingRef.current) {
        const pending = pendingRef.current;
        pendingRef.current = null;
        onUpdate(pending.pageId, { title: pending.title, content: pending.content }).catch(
          (err) => {
            setSaveError((err as Error).message);
          },
        );
      }
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [page?.id, onUpdate]);

  if (!page) {
    return (
      <div className="flex flex-1 items-center justify-center bg-[#0B0B0B] text-gray-400">
        Select a page from the tree, or create a new one.
      </div>
    );
  }

  async function handleSetVisibility(next: NoteVisibility) {
    if (next === visibility) return;
    const previous = visibility;
    setVisibilityState(next);
    setVisibilityError(null);
    try {
      await onSetVisibility(page!.id, next);
    } catch (err) {
      setVisibilityState(previous);
      setVisibilityError((err as Error).message);
    }
  }

  return (
    <div className="flex flex-1 flex-col bg-[#0B0B0B] p-6 text-[#EDEDED]">
      <div className="mb-4 flex items-center justify-between gap-4">
        <input
          value={title}
          disabled={!isOwnPage}
          onChange={(e) => {
            setTitle(e.target.value);
            markDirty(e.target.value, content);
          }}
          className="w-full bg-transparent text-3xl font-semibold text-[#EDEDED] outline-none disabled:opacity-80"
        />
        {isOwnPage && (
          <div className="flex shrink-0 rounded-md bg-[#1A1A1A] p-1">
            <button
              type="button"
              data-active={visibility === "PRIVATE"}
              onClick={() => handleSetVisibility("PRIVATE")}
              className={cn(
                "flex items-center gap-1 rounded px-2 py-1 text-xs",
                visibility === "PRIVATE"
                  ? "bg-[#333333] font-bold text-[#EDEDED]"
                  : "text-gray-500",
              )}
            >
              <Lock className="size-3" /> Private
            </button>
            <button
              type="button"
              data-active={visibility === "PUBLIC"}
              onClick={() => handleSetVisibility("PUBLIC")}
              className={cn(
                "flex items-center gap-1 rounded px-2 py-1 text-xs",
                visibility === "PUBLIC"
                  ? "bg-[#333333] font-bold text-[#EDEDED]"
                  : "text-gray-500",
              )}
            >
              <Unlock className="size-3" /> Public
            </button>
          </div>
        )}
      </div>

      {visibilityError && (
        <div className="mb-3 rounded bg-red-950/40 px-3 py-2 text-xs text-red-300">
          {visibilityError}
        </div>
      )}

      {saveError && (
        <div className="mb-3 rounded bg-red-950/40 px-3 py-2 text-xs text-red-300">
          {saveError}
        </div>
      )}

      {imageError && (
        <div className="mb-3 rounded bg-red-950/40 px-3 py-2 text-xs text-red-300">
          {imageError}
        </div>
      )}

      {isOwnPage && (
        <div className="mb-2 flex flex-wrap gap-1 border-b border-[#222222] pb-2">
          <ToolbarButton
            ariaLabel="Bold"
            icon={BoldIcon}
            isActive={editor?.isActive("bold") ?? false}
            onClick={() => editor?.chain().focus().toggleBold().run()}
          />
          <ToolbarButton
            ariaLabel="Italic"
            icon={ItalicIcon}
            isActive={editor?.isActive("italic") ?? false}
            onClick={() => editor?.chain().focus().toggleItalic().run()}
          />
          <ToolbarButton
            ariaLabel="Underline"
            icon={UnderlineIcon}
            isActive={editor?.isActive("underline") ?? false}
            onClick={() => editor?.chain().focus().toggleUnderline().run()}
          />
          <ToolbarButton
            ariaLabel="H1"
            icon={Heading1}
            isActive={editor?.isActive("heading", { level: 1 }) ?? false}
            onClick={() =>
              editor?.chain().focus().toggleHeading({ level: 1 }).run()
            }
          />
          <ToolbarButton
            ariaLabel="H2"
            icon={Heading2}
            isActive={editor?.isActive("heading", { level: 2 }) ?? false}
            onClick={() =>
              editor?.chain().focus().toggleHeading({ level: 2 }).run()
            }
          />
          <ToolbarButton
            ariaLabel="Bullet list"
            icon={List}
            isActive={editor?.isActive("bulletList") ?? false}
            onClick={() => editor?.chain().focus().toggleBulletList().run()}
          />
          <ToolbarButton
            ariaLabel="Numbered list"
            icon={ListOrdered}
            isActive={editor?.isActive("orderedList") ?? false}
            onClick={() => editor?.chain().focus().toggleOrderedList().run()}
          />
          <ToolbarButton
            ariaLabel="Undo"
            icon={UndoIcon}
            disabled={!editor?.can().undo()}
            onClick={() => editor?.chain().focus().undo().run()}
          />
          <ToolbarButton
            ariaLabel="Redo"
            icon={RedoIcon}
            disabled={!editor?.can().redo()}
            onClick={() => editor?.chain().focus().redo().run()}
          />
        </div>
      )}

      {isOwnPage && editor && (
        <NotesBubbleMenu editor={editor} scrollContainer={editorContentRef.current} />
      )}
      {isOwnPage && editor && (
        <NotesTableMenu editor={editor} scrollContainer={editorContentRef.current} />
      )}

      <EditorContent
        ref={editorContentRef}
        editor={editor}
        data-testid="notes-content"
        className="prose prose-invert flex-1 overflow-y-auto [&_ul]:list-disc [&_ul]:pl-6 [&_h1]:text-2xl [&_h2]:text-xl [&_table]:w-full [&_table]:border-collapse [&_td]:border [&_th]:border [&_td]:border-[#333] [&_th]:border-[#333] [&_td]:p-2 [&_th]:p-2 [&_th]:bg-[#1A1A1A] [&_.tableWrapper]:overflow-x-auto"
      />
      {isOwnPage && editor && (
        <input
          ref={fileInputRef}
          type="file"
          accept="image/jpeg,image/png,image/gif,image/webp"
          hidden
          onChange={(e) => {
            const file = e.target.files?.[0];
            if (file) uploadAndInsert(file);
            e.target.value = "";
          }}
        />
      )}
    </div>
  );
}
