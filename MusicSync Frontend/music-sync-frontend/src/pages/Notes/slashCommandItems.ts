import { Editor } from "@tiptap/react";

export interface SlashCommandItem {
  id: string;
  label: string;
  keywords: string[];
  run: (editor: Editor) => void;
}

export const slashCommandItems: SlashCommandItem[] = [
  {
    id: "heading1",
    label: "Heading 1",
    keywords: ["h1", "heading", "title"],
    run: (editor) => editor.chain().focus().toggleHeading({ level: 1 }).run(),
  },
  {
    id: "heading2",
    label: "Heading 2",
    keywords: ["h2", "heading", "subtitle"],
    run: (editor) => editor.chain().focus().toggleHeading({ level: 2 }).run(),
  },
  {
    id: "bulletList",
    label: "Bullet List",
    keywords: ["ul", "bullet", "list"],
    run: (editor) => editor.chain().focus().toggleBulletList().run(),
  },
  {
    id: "orderedList",
    label: "Numbered List",
    keywords: ["ol", "numbered", "ordered", "list"],
    run: (editor) => editor.chain().focus().toggleOrderedList().run(),
  },
  {
    id: "table",
    label: "Table",
    keywords: ["table", "grid"],
    run: (editor) => editor.chain().focus().insertTable().run(),
  },
  {
    id: "image",
    label: "Image",
    keywords: ["image", "picture", "photo"],
    run: (editor) => editor.storage.imageUpload.triggerFilePicker(),
  },
];

export function filterSlashCommandItems(query: string): SlashCommandItem[] {
  const q = query.trim().toLowerCase();
  if (!q) return slashCommandItems;
  return slashCommandItems.filter(
    (item) =>
      item.label.toLowerCase().includes(q) ||
      item.keywords.some((keyword) => keyword.startsWith(q)),
  );
}
