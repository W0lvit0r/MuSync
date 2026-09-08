import { Editor } from "@tiptap/react";
import { BubbleMenu } from "@tiptap/react/menus";
import { Bold, Italic, Underline as UnderlineIcon } from "lucide-react";
import ToolbarButton from "./ToolbarButton";

export interface NotesBubbleMenuProps {
  editor: Editor;
}

export default function NotesBubbleMenu({ editor }: NotesBubbleMenuProps) {
  return (
    <BubbleMenu
      editor={editor}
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
