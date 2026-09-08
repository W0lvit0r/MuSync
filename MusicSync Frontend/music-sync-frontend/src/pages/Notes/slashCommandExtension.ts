import { Extension } from "@tiptap/core";
import Suggestion, { SuggestionOptions } from "@tiptap/suggestion";
import { ReactRenderer } from "@tiptap/react";
import SlashCommandList, { SlashCommandListRef } from "./SlashCommandList";
import { filterSlashCommandItems, SlashCommandItem } from "./slashCommandItems";

const suggestion: Omit<
  SuggestionOptions<SlashCommandItem, SlashCommandItem>,
  "editor"
> = {
  char: "/",
  startOfLine: true,
  items: ({ query }) => filterSlashCommandItems(query),
  command: ({ editor, range, props }) => {
    editor.chain().focus().deleteRange(range).run();
    props.run(editor);
  },
  render: () => {
    let component: ReactRenderer<
      SlashCommandListRef,
      { items: SlashCommandItem[]; command: (item: SlashCommandItem) => void }
    >;
    let unmount: (() => void) | null = null;

    return {
      onStart: (props) => {
        component = new ReactRenderer(SlashCommandList, {
          props: { items: props.items, command: props.command },
          editor: props.editor,
        });
        unmount = props.mount(component.element as HTMLElement);
      },
      onUpdate: (props) => {
        component.updateProps({ items: props.items, command: props.command });
      },
      onKeyDown: (props) => {
        if (props.event.key === "Escape") {
          unmount?.();
          unmount = null;
          return true;
        }
        return component.ref?.onKeyDown({ event: props.event }) ?? false;
      },
      onExit: () => {
        unmount?.();
        unmount = null;
        component.destroy();
      },
    };
  },
};

export const SlashCommand = Extension.create({
  name: "slashCommand",
  addOptions() {
    return { suggestion };
  },
  addProseMirrorPlugins() {
    return [
      Suggestion({
        editor: this.editor,
        ...this.options.suggestion,
      }),
    ];
  },
});
