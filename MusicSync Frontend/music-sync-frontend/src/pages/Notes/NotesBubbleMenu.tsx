import { useCallback, useMemo } from "react";
import { Editor } from "@tiptap/react";
import { BubbleMenu } from "@tiptap/react/menus";
import { Bold, Italic, Underline as UnderlineIcon } from "lucide-react";
import ToolbarButton from "./ToolbarButton";

export interface NotesBubbleMenuProps {
  editor: Editor;
  // The scrollable element that wraps the editor's content. Tiptap's
  // BubbleMenu plugin defaults to `scrollTarget: window` and appends its
  // floating element to the editor's own DOM parent, but this app's editor
  // content scrolls inside its own `overflow-y-auto` wrapper rather than the
  // window -- without pointing the plugin at that real scroll container, it
  // never hears the scroll events that should reposition the menu, so it
  // visually drifts away from the selection as the notes body scrolls.
  scrollContainer?: HTMLElement | null;
}

export default function NotesBubbleMenu({ editor, scrollContainer }: NotesBubbleMenuProps) {
  // @tiptap/react's <BubbleMenu> re-dispatches an "updateOptions" transaction
  // whenever `appendTo`/`options` change identity between renders (see
  // node_modules/@tiptap/react/dist/menus/index.js). NotesEditor's
  // useEditor is configured with shouldRerenderOnTransaction: true, so that
  // dispatch re-renders NotesEditor, which would otherwise recreate a brand
  // new `appendTo` function / `options` object on every render and dispatch
  // again -- an infinite render loop. Memoizing both keeps their identity
  // stable across renders unless scrollContainer itself actually changes.
  const appendTo = useCallback(() => document.body, []);
  const options = useMemo(
    () => (scrollContainer ? { scrollTarget: scrollContainer } : undefined),
    [scrollContainer],
  );

  return (
    <BubbleMenu
      editor={editor}
      appendTo={appendTo}
      options={options}
      className="flex gap-1 rounded-md bg-[#1A1A1A] p-1 shadow-lg"
    >
      <ToolbarButton
        ariaLabel="Bold"
        icon={Bold}
        isActive={editor.isActive("bold")}
        onClick={() => editor.chain().focus().toggleBold().run()}
      />
      <ToolbarButton
        ariaLabel="Italic"
        icon={Italic}
        isActive={editor.isActive("italic")}
        onClick={() => editor.chain().focus().toggleItalic().run()}
      />
      <ToolbarButton
        ariaLabel="Underline"
        icon={UnderlineIcon}
        isActive={editor.isActive("underline")}
        onClick={() => editor.chain().focus().toggleUnderline().run()}
      />
    </BubbleMenu>
  );
}
