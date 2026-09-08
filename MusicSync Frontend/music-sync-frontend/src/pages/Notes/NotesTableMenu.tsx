import { useCallback, useMemo } from "react";
import { Editor } from "@tiptap/react";
import { BubbleMenu } from "@tiptap/react/menus";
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
  const options = useMemo(
    () => (scrollContainer ? { scrollTarget: scrollContainer } : undefined),
    [scrollContainer],
  );
  // @tiptap/react's <BubbleMenu> re-dispatches an "updateOptions" transaction
  // whenever shouldShow changes identity between renders too -- it's in the
  // exact same effect's dependency array as appendTo/options (see
  // node_modules/@tiptap/react/dist/menus/index.js). Combined with
  // shouldRerenderOnTransaction: true, an inline arrow function here would
  // hit the same infinite-render loop Phase B's final review found and
  // fixed for appendTo/options. NotesBubbleMenu doesn't need this because it
  // relies on BubbleMenu's own default (text-selection-based) shouldShow.
  const shouldShow = useCallback(
    ({ editor }: { editor: Editor }) => editor.isActive("table"),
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
