import { describe, it, expect, afterEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { Editor } from "@tiptap/react";
import NotesBubbleMenu from "./NotesBubbleMenu";
import { noteEditorExtensions } from "./NotesEditor";

describe("NotesBubbleMenu", () => {
  let editor: Editor;
  let container: HTMLDivElement;

  // Tiptap's BubbleMenu plugin only inserts its floating element into the
  // DOM from inside `show()`, which only runs once `shouldShow` evaluates to
  // true, and it appends that element as a sibling of the editor's own DOM
  // node (`view.dom.parentElement`). The default `shouldShow` requires BOTH
  // a real, non-empty text selection AND `view.hasFocus()` (or the active
  // element being inside the menu itself). An `Editor` built without an
  // `element` option also gets a detached placeholder div that is never
  // attached to `document`, so even a visible bubble menu would render into
  // a subtree `screen` can never see.
  //
  // So: mount the editor into a container attached to `document.body` and
  // select all the text before rendering/asserting. Focus is established
  // via `editor.view.focus()` directly rather than the `focus` chain
  // command/`editor.commands.focus()` -- that command defers the actual
  // `view.dom.focus()` call to `requestAnimationFrame` (to support
  // iOS/Android/Safari focus quirks), so `document.activeElement` would
  // still not be the editor's DOM node by the time this synchronous setup
  // returns.
  function createMountedEditorWithSelection() {
    container = document.createElement("div");
    document.body.appendChild(container);
    const instance = new Editor({
      element: container,
      extensions: noteEditorExtensions,
      content: "<p>Some text</p>",
    });
    instance.commands.selectAll();
    instance.view.focus();
    return instance;
  }

  afterEach(() => {
    editor?.destroy();
    container?.remove();
  });

  it("renders Bold, Italic, and Underline controls", () => {
    editor = createMountedEditorWithSelection();
    render(<NotesBubbleMenu editor={editor} />);

    expect(
      screen.getByRole("button", { name: "Bold", hidden: true }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Italic", hidden: true }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Underline", hidden: true }),
    ).toBeInTheDocument();
  });

  it("toggles bold on the editor when the Bold control is clicked", () => {
    editor = createMountedEditorWithSelection();
    render(<NotesBubbleMenu editor={editor} />);

    fireEvent.click(screen.getByRole("button", { name: "Bold", hidden: true }));

    expect(editor.isActive("bold")).toBe(true);
  });
});
