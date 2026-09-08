import { Editor, Extension } from "@tiptap/core";
import { Plugin, PluginKey } from "@tiptap/pm/state";
import { Decoration, DecorationSet } from "@tiptap/pm/view";

// Extracted as a plain function, not inlined in the plugin's `handlePaste`
// prop, specifically so it's unit-testable without needing a real
// ClipboardEvent/DataTransfer -- neither exists as a global in this
// project's jsdom test environment (verified directly: `new
// DataTransfer()` and `new ClipboardEvent(...)` both throw
// "ReferenceError: ... is not defined" here). A plain object shaped like
// `{ clipboardData: { items: [...] } }` is enough to exercise this
// function's actual logic in a test.
export function extractPastedImageFile(event: {
  clipboardData: { items: ArrayLike<{ type: string; getAsFile(): File | null }> } | null;
}): File | null {
  const items = Array.from(event.clipboardData?.items ?? []);
  const imageItem = items.find((item) => item.type.startsWith("image/"));
  return imageItem?.getAsFile() ?? null;
}

const imageUploadPluginKey = new PluginKey<DecorationSet>("imageUpload");

export function showUploadingDecoration(editor: Editor, pos: number) {
  // Defensive guard: the editor may have been destroyed (e.g. the user
  // navigated away mid-upload) by the time a caller invokes this. Dispatching
  // against a destroyed editor's view throws.
  if (editor.isDestroyed) return;
  editor.view.dispatch(
    editor.view.state.tr.setMeta(imageUploadPluginKey, { type: "show", pos }),
  );
}

export function hideUploadingDecoration(editor: Editor) {
  if (editor.isDestroyed) return;
  editor.view.dispatch(
    editor.view.state.tr.setMeta(imageUploadPluginKey, { type: "hide" }),
  );
}

function createUploadingWidget(): HTMLElement {
  const span = document.createElement("span");
  span.textContent = "Uploading image…";
  span.className = "text-xs italic text-gray-500";
  return span;
}

declare module "@tiptap/core" {
  interface Storage {
    imageUpload: {
      triggerFilePicker: () => void;
      uploadFile: (file: File) => Promise<void>;
    };
  }
}

export const ImageUpload = Extension.create({
  name: "imageUpload",
  addStorage() {
    return {
      triggerFilePicker: () => {},
      uploadFile: async (_file: File) => {},
    };
  },
  addProseMirrorPlugins() {
    const extensionThis = this;
    return [
      new Plugin<DecorationSet>({
        key: imageUploadPluginKey,
        state: {
          init: () => DecorationSet.empty,
          // Multi-image upload is out of scope (see spec) -- concurrent uploads share
          // this single decoration slot, so the first to finish hides the indicator
          // for any still-in-flight upload. Acceptable for v1.
          apply(tr, old) {
            const meta = tr.getMeta(imageUploadPluginKey) as
              | { type: "show"; pos: number }
              | { type: "hide" }
              | undefined;
            if (meta?.type === "show") {
              const deco = Decoration.widget(meta.pos, createUploadingWidget());
              return DecorationSet.create(tr.doc, [deco]);
            }
            if (meta?.type === "hide") {
              return DecorationSet.empty;
            }
            return old.map(tr.mapping, tr.doc);
          },
        },
        props: {
          decorations(state) {
            return imageUploadPluginKey.getState(state);
          },
          handlePaste(_view, event) {
            const file = extractPastedImageFile(event);
            if (!file) return false; // let normal paste handling proceed
            event.preventDefault();
            extensionThis.storage.uploadFile(file);
            return true;
          },
        },
      }),
    ];
  },
});
