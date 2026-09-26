import { useCallback, useMemo } from "react";
import { Editor } from "@tiptap/react";
import { BubbleMenu } from "@tiptap/react/menus";
import { EditorView } from "@tiptap/pm/view";
import { Columns3, Rows3, Trash2 } from "lucide-react";
import ToolbarButton from "./ToolbarButton";

export interface NotesTableMenuProps {
  editor: Editor;
  // See NotesBubbleMenu.tsx for the full explanation -- this menu scrolls
  // inside the same non-window container, so it needs the same scrollTarget/
  // appendTo wiring.
  scrollContainer?: HTMLElement | null;
}

export default function NotesTableMenu({ editor, scrollContainer }: NotesTableMenuProps) {
  const appendTo = useCallback(() => document.body, []);
  // A text selection inside a table cell can make NotesBubbleMenu's default
  // shouldShow and this menu's shouldShow both true at once. Neither menu
  // sets a placement or z-index, so without this override they'd anchor at
  // the same floating-ui coordinates and overlap. Pin this menu to "bottom"
  // so the two stack instead of hiding one behind the other.
  const options = useMemo(
    () => ({
      placement: "bottom" as const,
      ...(scrollContainer ? { scrollTarget: scrollContainer } : {}),
    }),
    [scrollContainer],
  );
  // @tiptap/react's <BubbleMenu> re-dispatches an "updateOptions" transaction
  // whenever shouldShow changes identity between renders too -- it's in the
  // exact same effect's dependency array as appendTo/options (see
  // node_modules/@tiptap/react/dist/menus/index.js). Combined with
  // shouldRerenderOnTransaction: true, an inline arrow function here would
  // hit the same infinite-render loop Phase B's final review found and
  // fixed for appendTo/options.
  //
  // NotesBubbleMenu.tsx relies on BubbleMenu's own library-default
  // shouldShow, which gates on `view.hasFocus() || isChildOfMenu` AND
  // `editor.isEditable`, in addition to its own selection check (see
  // node_modules/@tiptap/extension-bubble-menu/dist/index.js). This custom
  // shouldShow has to replicate that focus/editable gating explicitly --
  // without it, opening a note whose content already contains a table would
  // evaluate shouldShow to true (and synchronously compute a floating
  // position) before the user has ever clicked into the editor, since the
  // plugin calls getShouldShow() once immediately on mount.
  //
  // This guard removes the *load-time* crash, but a related jsdom-only
  // geometry-API gap still exists at *focus* time when a table is already
  // present -- see the long comment above the "renders table controls..."
  // test in NotesEditor.test.tsx for the full call chain and confirmation
  // that it's jsdom-specific, not a production bug.
  const shouldShow = useCallback(
    ({ editor, view }: { editor: Editor; view: EditorView }) =>
      editor.isEditable && view.hasFocus() && editor.isActive("table"),
    [],
  );

  return (
    <BubbleMenu
      editor={editor}
      shouldShow={shouldShow}
      appendTo={appendTo}
      options={options}
      className="flex gap-1 rounded-md bg-[#1A1A1A] p-1 shadow-lg"
    >
      <ToolbarButton
        ariaLabel="Add row"
        icon={Rows3}
        onClick={() => editor.chain().focus().addRowAfter().run()}
      />
      <ToolbarButton
        ariaLabel="Delete row"
        icon={Trash2}
        onClick={() => editor.chain().focus().deleteRow().run()}
      />
      <ToolbarButton
        ariaLabel="Add column"
        icon={Columns3}
        onClick={() => editor.chain().focus().addColumnAfter().run()}
      />
      <ToolbarButton
        ariaLabel="Delete column"
        icon={Trash2}
        onClick={() => editor.chain().focus().deleteColumn().run()}
      />
      <ToolbarButton
        ariaLabel="Delete table"
        icon={Trash2}
        onClick={() => editor.chain().focus().deleteTable().run()}
      />
    </BubbleMenu>
  );
}
