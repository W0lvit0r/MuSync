import { describe, it, expect, afterEach, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { Editor } from "@tiptap/react";
import NotesBubbleMenu from "./NotesBubbleMenu";
import { noteEditorExtensions } from "./NotesEditor";

// Spy on the `appendTo`/`options` props NotesBubbleMenu passes to @tiptap/
// react's <BubbleMenu> component -- which is what actually configures the
// underlying BubbleMenuPlugin's appendTo/scrollTarget -- rather than trying
// to simulate real scroll/reposition geometry, which depends on floating-
// ui's own layout math and isn't reliably observable in jsdom. (Mocking
// @tiptap/extension-bubble-menu itself, one level deeper, doesn't get
// intercepted here -- it's a transitive dependency of @tiptap/react/menus
// rather than something NotesBubbleMenu.tsx or this test file imports
// directly -- so spy at the boundary this file/component actually controls.)
const { bubbleMenuPropsSpy } = vi.hoisted(() => ({ bubbleMenuPropsSpy: vi.fn() }));
vi.mock("@tiptap/react/menus", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@tiptap/react/menus")>();
  const RealBubbleMenu = actual.BubbleMenu;
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  function SpiedBubbleMenu(props: any) {
    bubbleMenuPropsSpy(props);
    return <RealBubbleMenu {...props} />;
  }
  return { ...actual, BubbleMenu: SpiedBubbleMenu };
});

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
    bubbleMenuPropsSpy.mockClear();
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

  it("passes appendTo (-> document.body) and options.scrollTarget (-> the scroll container) to BubbleMenu", () => {
    editor = createMountedEditorWithSelection();
    const scrollContainer = document.createElement("div");
    document.body.appendChild(scrollContainer);

    render(<NotesBubbleMenu editor={editor} scrollContainer={scrollContainer} />);

    expect(bubbleMenuPropsSpy).toHaveBeenCalled();
    const props = bubbleMenuPropsSpy.mock.calls[0][0];
    expect(props.options?.scrollTarget).toBe(scrollContainer);
    expect(props.appendTo).toEqual(expect.any(Function));
    expect(props.appendTo()).toBe(document.body);

    scrollContainer.remove();
  });

  it("omits options (falling back to the plugin's window scrollTarget default) when no scrollContainer is provided", () => {
    editor = createMountedEditorWithSelection();

    render(<NotesBubbleMenu editor={editor} />);

    expect(bubbleMenuPropsSpy).toHaveBeenCalled();
    const props = bubbleMenuPropsSpy.mock.calls[0][0];
    expect(props.options).toBeUndefined();
    expect(props.appendTo).toEqual(expect.any(Function));
    expect(props.appendTo()).toBe(document.body);
  });
});
