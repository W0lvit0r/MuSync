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
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import { NotePageDTO, NoteVisibility, UpdateNotePageRequestDTO } from "@/types/NotesTypes";
import { sanitizeNoteContent } from "./sanitizeNoteContent";

export interface NotesEditorProps {
  page: NotePageDTO | null;
  isOwnPage: boolean;
  onUpdate: (pageId: number, dto: UpdateNotePageRequestDTO) => Promise<void>;
  onSetVisibility: (pageId: number, visibility: NoteVisibility) => Promise<void>;
}

const activeToolbarButtonClasses = "bg-[#333333] text-[#EDEDED]";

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
];

export default function NotesEditor({
  page,
  isOwnPage,
  onUpdate,
  onSetVisibility,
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

      {isOwnPage && (
        <div className="mb-2 flex flex-wrap gap-1 border-b border-[#222222] pb-2">
          <Button
            variant="ghost"
            size="sm"
            aria-label="Bold"
            aria-pressed={editor?.isActive("bold") ?? false}
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => editor?.chain().focus().toggleBold().run()}
            className={cn(editor?.isActive("bold") && activeToolbarButtonClasses)}
          >
            <BoldIcon className="size-4" />
          </Button>
          <Button
            variant="ghost"
            size="sm"
            aria-label="Italic"
            aria-pressed={editor?.isActive("italic") ?? false}
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => editor?.chain().focus().toggleItalic().run()}
            className={cn(editor?.isActive("italic") && activeToolbarButtonClasses)}
          >
            <ItalicIcon className="size-4" />
          </Button>
          <Button
            variant="ghost"
            size="sm"
            aria-label="Underline"
            aria-pressed={editor?.isActive("underline") ?? false}
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => editor?.chain().focus().toggleUnderline().run()}
            className={cn(editor?.isActive("underline") && activeToolbarButtonClasses)}
          >
            <UnderlineIcon className="size-4" />
          </Button>
          <Button
            variant="ghost"
            size="sm"
            aria-label="H1"
            aria-pressed={editor?.isActive("heading", { level: 1 }) ?? false}
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => editor?.chain().focus().toggleHeading({ level: 1 }).run()}
            className={cn(
              editor?.isActive("heading", { level: 1 }) && activeToolbarButtonClasses,
            )}
          >
            <Heading1 className="size-4" />
          </Button>
          <Button
            variant="ghost"
            size="sm"
            aria-label="H2"
            aria-pressed={editor?.isActive("heading", { level: 2 }) ?? false}
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => editor?.chain().focus().toggleHeading({ level: 2 }).run()}
            className={cn(
              editor?.isActive("heading", { level: 2 }) && activeToolbarButtonClasses,
            )}
          >
            <Heading2 className="size-4" />
          </Button>
          <Button
            variant="ghost"
            size="sm"
            aria-label="Bullet list"
            aria-pressed={editor?.isActive("bulletList") ?? false}
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => editor?.chain().focus().toggleBulletList().run()}
            className={cn(editor?.isActive("bulletList") && activeToolbarButtonClasses)}
          >
            <List className="size-4" />
          </Button>
          <Button
            variant="ghost"
            size="sm"
            aria-label="Numbered list"
            aria-pressed={editor?.isActive("orderedList") ?? false}
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => editor?.chain().focus().toggleOrderedList().run()}
            className={cn(editor?.isActive("orderedList") && activeToolbarButtonClasses)}
          >
            <ListOrdered className="size-4" />
          </Button>
          <Button
            variant="ghost"
            size="sm"
            aria-label="Undo"
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => editor?.chain().focus().undo().run()}
            disabled={!editor?.can().undo()}
          >
            <UndoIcon className="size-4" />
          </Button>
          <Button
            variant="ghost"
            size="sm"
            aria-label="Redo"
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => editor?.chain().focus().redo().run()}
            disabled={!editor?.can().redo()}
          >
            <RedoIcon className="size-4" />
          </Button>
        </div>
      )}

      <EditorContent
        editor={editor}
        data-testid="notes-content"
        className="prose prose-invert flex-1 overflow-y-auto [&_ul]:list-disc [&_ul]:pl-6 [&_h1]:text-2xl [&_h2]:text-xl"
      />
    </div>
  );
}
