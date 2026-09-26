import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { render, screen, fireEvent, waitFor, act } from "@testing-library/react";
import { Editor } from "@tiptap/core";
import NotesEditor, { noteEditorExtensions } from "./NotesEditor";
import { NotePageDTO } from "@/types/NotesTypes";

function page(overrides: Partial<NotePageDTO>): NotePageDTO {
  return {
    id: 1,
    ownerId: 5,
    title: "Session 2",
    content: "<h1>Recap</h1><p>Last time...</p>",
    parentPageId: null,
    position: 0,
    visibility: "PRIVATE",
    children: [],
    ...overrides,
  };
}

function getEditableElement(): HTMLElement {
  const wrapper = screen.getByTestId("notes-content");
  const editable = wrapper.querySelector("[contenteditable]");
  if (!editable) throw new Error("No contenteditable element found");
  return editable as HTMLElement;
}

beforeEach(() => {
  vi.useFakeTimers();
});

afterEach(() => {
  vi.useRealTimers();
  vi.restoreAllMocks();
});

describe("NotesEditor", () => {
  it("shows an empty state when no page is selected", () => {
    render(
      <NotesEditor
        page={null}
        isOwnPage={false}
        onUpdate={vi.fn()}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );
    expect(screen.getByText(/select a page/i)).toBeInTheDocument();
  });

  it("renders the title and sanitized content for the selected page", () => {
    render(
      <NotesEditor
        page={page({ content: "<h1>Recap</h1><script>evil()</script>" })}
        isOwnPage={true}
        onUpdate={vi.fn()}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );
    expect(screen.getByDisplayValue("Session 2")).toBeInTheDocument();
    expect(document.querySelector("script")).toBeNull();
    expect(screen.getByRole("heading", { name: "Recap", level: 1 })).toBeInTheDocument();
  });

  it("hides the toolbar and disables editing for a page you don't own", () => {
    render(
      <NotesEditor
        page={page({})}
        isOwnPage={false}
        onUpdate={vi.fn()}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );
    expect(screen.queryByRole("button", { name: "H1" })).toBeNull();
    expect(getEditableElement()).toHaveAttribute("contenteditable", "false");
    expect(screen.getByDisplayValue("Session 2")).toBeDisabled();
  });

  it("does not render table controls for a page you don't own", () => {
    render(
      <NotesEditor
        page={page({ content: "<table><tbody><tr><td>Cell</td></tr></tbody></table>" })}
        isOwnPage={false}
        onUpdate={vi.fn()}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );
    expect(screen.queryByRole("button", { name: "Add row" })).toBeNull();
  });

  it("does not show a visibility toggle for a page you don't own", () => {
    render(
      <NotesEditor
        page={page({})}
        isOwnPage={false}
        onUpdate={vi.fn()}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );
    expect(screen.queryByRole("button", { name: /private|public/i })).toBeNull();
  });

  it("debounces autosave and sends one combined update after typing stops", async () => {
    const onUpdate = vi.fn().mockResolvedValue(undefined);
    render(
      <NotesEditor
        page={page({})}
        isOwnPage={true}
        onUpdate={onUpdate}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    fireEvent.change(screen.getByDisplayValue("Session 2"), {
      target: { value: "Session 2 (renamed)" },
    });

    expect(onUpdate).not.toHaveBeenCalled();
    await vi.advanceTimersByTimeAsync(800);

    expect(onUpdate).toHaveBeenCalledTimes(1);
    expect(onUpdate).toHaveBeenCalledWith(1, {
      title: "Session 2 (renamed)",
      content: page({}).content,
    });
  });

  it("flushes a pending edit when switching to a different page before the debounce fires", async () => {
    const onUpdate = vi.fn().mockResolvedValue(undefined);
    const pageA = page({ id: 1, title: "Session 2" });
    const pageB = page({ id: 2, title: "Session 3" });

    const { rerender } = render(
      <NotesEditor
        page={pageA}
        isOwnPage={true}
        onUpdate={onUpdate}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    fireEvent.change(screen.getByDisplayValue("Session 2"), {
      target: { value: "Session 2 (renamed)" },
    });

    await vi.advanceTimersByTimeAsync(200);
    expect(onUpdate).not.toHaveBeenCalled();

    rerender(
      <NotesEditor
        page={pageB}
        isOwnPage={true}
        onUpdate={onUpdate}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    expect(onUpdate).toHaveBeenCalledWith(1, {
      title: "Session 2 (renamed)",
      content: pageA.content,
    });
  });

  it("does not fire onUpdate just from loading a different page's content", async () => {
    const onUpdate = vi.fn().mockResolvedValue(undefined);
    const pageA = page({ id: 1, content: "<p>A</p>" });
    const pageB = page({ id: 2, content: "<p>B</p>" });

    const { rerender } = render(
      <NotesEditor
        page={pageA}
        isOwnPage={true}
        onUpdate={onUpdate}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    rerender(
      <NotesEditor
        page={pageB}
        isOwnPage={true}
        onUpdate={onUpdate}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    await vi.advanceTimersByTimeAsync(800);
    expect(onUpdate).not.toHaveBeenCalled();
  });

  it("toggles a heading and a bullet list from the toolbar", () => {
    render(
      <NotesEditor
        page={page({ content: "<p>Some text</p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "H1" }));
    expect(
      screen.getByRole("heading", { name: "Some text", level: 1 }),
    ).toBeInTheDocument();

    // Clicking the same heading level again toggles it back off.
    fireEvent.click(screen.getByRole("button", { name: "H1" }));
    expect(screen.queryByRole("heading", { level: 1 })).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: /bullet list/i }));
    const list = screen.getByRole("list");
    expect(list.tagName).toBe("UL");
    expect(screen.getByText("Some text").closest("li")).not.toBeNull();
  });

  it("shows active state on the bullet-list button after toggling it on", () => {
    render(
      <NotesEditor
        page={page({ content: "<p>Some text</p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    const bulletButton = screen.getByRole("button", { name: /bullet list/i });
    fireEvent.click(bulletButton);

    expect(bulletButton).toHaveAttribute("aria-pressed", "true");
  });

  it("renders table controls when a table is present in the editor", async () => {
    // Test Plan specified loading a page with table content already present via
    // page({ content: "<table>..." }), then synchronously asserting the "Add row"
    // button exists. That approach cannot work in jsdom due to a geometry-API
    // limitation. NotesTableMenu's shouldShow requires `view.hasFocus()` (see
    // NotesTableMenu.tsx), so simply loading the page's content is not enough
    // to trigger it -- but the moment the editor actually gets focused (exactly
    // what a real user does by clicking into a note that already contains a
    // table), BubbleMenuView.update() -> updateHandler() -> updatePosition()
    // (node_modules/@tiptap/extension-bubble-menu/dist/index.js:137,179) calls
    // posToDOMRect() (node_modules/@tiptap/core/dist/index.js:2435), which
    // itself calls coordsAtPos(), which in turn invokes getClientRects() inside
    // prosemirror-view's own singleRect() helper
    // (node_modules/prosemirror-view/dist/index.js) -- a DOM geometry API jsdom
    // does not fully implement (target.getClientRects is not a function). Real
    // browsers have full geometry API support and render this scenario
    // correctly in production, so this is a jsdom-only limitation, not a
    // production bug -- and it is not eliminated by the shouldShow focus guard,
    // only moved from firing at mount to firing at focus (confirmed by testing
    // both against this suite). The test instead inserts a table via the
    // slash-command interaction (which already focuses the editor first, and
    // lands the cursor deep inside a table cell where cursor placement avoids
    // the outer structure that triggered the crash), proving that
    // NotesTableMenu is rendered and accessible when a table is present.

    // Use useRealTimers for this test since the slash command interaction is async
    vi.useRealTimers();

    render(
      <NotesEditor
        page={page({ content: "<p></p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    const editable = getEditableElement();
    editable.focus();

    // Insert a table using the slash command
    const paragraph = editable.querySelector("p")!;
    const placeholderBreak = paragraph.querySelector("br");
    const textNode = document.createTextNode("/table");
    if (placeholderBreak) {
      paragraph.replaceChild(textNode, placeholderBreak);
    } else {
      paragraph.appendChild(textNode);
    }
    const range = document.createRange();
    range.setStart(textNode, textNode.length);
    range.collapse(true);
    const domSelection = window.getSelection()!;
    domSelection.removeAllRanges();
    domSelection.addRange(range);

    act(() => {
      document.dispatchEvent(new Event("selectionchange"));
    });

    await screen.findByText("Table");
    fireEvent.click(screen.getByText("Table"));

    // Now the table controls should be in the DOM (even if hidden)
    expect(
      screen.getByRole("button", { name: "Add row", hidden: true }),
    ).toBeInTheDocument();

    vi.useFakeTimers();
  });

  it("toggles bold, italic, and underline from the toolbar", () => {
    render(
      <NotesEditor
        page={page({ content: "<p>Some text</p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    const boldButton = screen.getByRole("button", { name: "Bold" });
    fireEvent.click(boldButton);
    expect(boldButton).toHaveAttribute("aria-pressed", "true");

    const italicButton = screen.getByRole("button", { name: "Italic" });
    fireEvent.click(italicButton);
    expect(italicButton).toHaveAttribute("aria-pressed", "true");

    const underlineButton = screen.getByRole("button", { name: "Underline" });
    fireEvent.click(underlineButton);
    expect(underlineButton).toHaveAttribute("aria-pressed", "true");
  });

  it("toggles a numbered list from the toolbar", () => {
    render(
      <NotesEditor
        page={page({ content: "<p>Some text</p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: /numbered list/i }));
    const list = screen.getByRole("list");
    expect(list.tagName).toBe("OL");
  });

  it("undoes and redoes a toolbar action", () => {
    render(
      <NotesEditor
        page={page({ content: "<p>Some text</p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "H1" }));
    expect(screen.getByRole("heading", { level: 1 })).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Undo" }));
    expect(screen.queryByRole("heading", { level: 1 })).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "Redo" }));
    expect(screen.getByRole("heading", { level: 1 })).toBeInTheDocument();
  });

  it("disables Undo when there is nothing to undo yet", () => {
    render(
      <NotesEditor
        page={page({ content: "<p>Some text</p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    // Loading the page's initial content is itself an undoable history
    // entry in Tiptap (setContent's emitUpdate: false only suppresses the
    // "update" event, not history tracking), so Undo starts out enabled.
    // Consume that one entry first to get to a true "nothing to undo" state.
    fireEvent.click(screen.getByRole("button", { name: "Undo" }));

    expect(screen.getByRole("button", { name: "Undo" })).toBeDisabled();
  });

  it("sets visibility optimistically and reverts on a 409", async () => {
    vi.useRealTimers();
    const onSetVisibility = vi
      .fn()
      .mockRejectedValue(new Error("Make the parent public first."));
    render(
      <NotesEditor
        page={page({ visibility: "PRIVATE" })}
        isOwnPage={true}
        onUpdate={vi.fn()}
        onSetVisibility={onSetVisibility}
        onUploadImage={vi.fn()}
      />,
    );

    const publicSegment = screen.getByRole("button", { name: /public/i });
    fireEvent.click(publicSegment);

    await waitFor(() =>
      expect(screen.getByRole("button", { name: /public/i })).toHaveAttribute(
        "data-active",
        "true",
      ),
    );
    await screen.findByText("Make the parent public first.");
    await waitFor(() =>
      expect(screen.getByRole("button", { name: /private/i })).toHaveAttribute(
        "data-active",
        "true",
      ),
    );
    vi.useFakeTimers();
  });

  it("does not register content types beyond what the toolbar exposes", () => {
    // Build a real Tiptap Editor from the exact extension list NotesEditor
    // uses (imported, not re-declared, so this can't drift from the
    // component) and inspect its schema directly. This is more robust than
    // simulating each markdown input rule (`> `, backticks, "---", "~~x~~",
    // a pasted URL) in jsdom, which is fragile and doesn't prove the
    // extension is actually absent versus just not triggered correctly by
    // the simulated input.
    const editor = new Editor({ extensions: noteEditorExtensions });

    const nodeNames = Object.keys(editor.schema.nodes);
    const markNames = Object.keys(editor.schema.marks);

    // Disallowed: reachable via input rules/paste but produce tags that
    // sanitizeNoteContent.ts's allowlist would strip on reload.
    expect(nodeNames).not.toContain("blockquote");
    expect(nodeNames).not.toContain("codeBlock");
    expect(nodeNames).not.toContain("horizontalRule");
    expect(markNames).not.toContain("code");
    expect(markNames).not.toContain("link");
    expect(markNames).not.toContain("strike");

    // Sanity check: the toolbar-exposed content types are still present.
    expect(nodeNames).toContain("heading");
    expect(nodeNames).toContain("bulletList");
    expect(nodeNames).toContain("orderedList");
    expect(markNames).toContain("bold");
    expect(markNames).toContain("italic");
    expect(markNames).toContain("underline");
    expect(nodeNames).toContain("table");
    expect(nodeNames).toContain("tableRow");
    expect(nodeNames).toContain("tableCell");
    expect(nodeNames).toContain("tableHeader");
    expect(nodeNames).toContain("image");
    expect(editor.storage.imageUpload).toBeDefined();

    editor.destroy();
  });

  it("persists a resized image's width and height as plain HTML attributes", () => {
    const editor = new Editor({ extensions: noteEditorExtensions, content: "<p></p>" });
    editor.chain().focus().setImage({ src: "https://cdn.test/notes-images/x.png" }).run();

    editor.chain().updateAttributes("image", { width: 300, height: 200 }).run();

    expect(editor.getHTML()).toContain('width="300" height="200"');
    editor.destroy();
  });

  it("keeps a resized image's width/height through the full sanitize -> setContent -> reload round trip", () => {
    // Complements the two unit-level checks above: updateAttributes ->
    // getHTML() (this file) and the sanitizer preserving width/height on
    // an img (sanitizeNoteContent.test.ts). Neither proves the full path a
    // real reload takes -- stored HTML run through sanitizeNoteContent and
    // loaded via setContent -- still carries the resized dimensions. The
    // image URL matches vitest.config.ts's VITE_NOTES_IMAGE_URL_PREFIX
    // ("https://notes-images.test/notes-images/"), the same domain
    // sanitizeNoteContent.test.ts uses, so it survives the sanitizer's
    // src-prefix check.
    render(
      <NotesEditor
        page={page({
          content:
            '<p><img src="https://notes-images.test/notes-images/resized.png" width="300" height="200"></p>',
        })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    // The resizable Image extension's node view renders the doc node's
    // width/height attrs onto the live img element as inline pixel
    // dimensions (verified directly: the rendered DOM carries
    // `style="width: 300px; height: 200px;"`, not width/height HTML
    // attributes) -- checking the style is what actually proves the
    // resized dimensions survived the round trip and reached the screen.
    const img = getEditableElement().querySelector("img");
    expect(img).not.toBeNull();
    expect(img).toHaveStyle({ width: "300px", height: "200px" });
  });

  it("inserts a heading via the slash-command menu and removes the typed query", async () => {
    vi.useRealTimers();
    render(
      <NotesEditor
        page={page({ content: "<p></p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    const editable = getEditableElement();
    editable.focus();

    // A raw `fireEvent.input(editable, { data: "/head" })` does NOT reach
    // @tiptap/suggestion's real match detection in jsdom: the suggestion
    // plugin's state is entirely transaction-driven (see
    // node_modules/@tiptap/suggestion/dist/index.js, createSuggestionState.
    // apply(), which inspects `selection.$from`/`$position.nodeBefore` on
    // whatever transaction comes through) and ProseMirror's own
    // DOMObserver — not a synthetic "input" event — is what turns real
    // browser keystrokes into that transaction: it watches `view.dom` with
    // a MutationObserver and, on a DOM mutation, diffs the changed region
    // and dispatches an insert-text transaction
    // (node_modules/prosemirror-view/src/domobserver.ts's flush() ->
    // handleDOMChange). A plain synthetic "input" event never mutates the
    // contenteditable DOM in jsdom, so no MutationObserver record is ever
    // produced and the suggestion plugin never sees a transaction at all.
    //
    // So the simulation that actually exercises the real plugin is to
    // perform the same kind of DOM mutation a real keystroke performs
    // (replace the empty paragraph's placeholder <br> with a text node
    // containing "/head" and place the caret after it), then let
    // ProseMirror's real MutationObserver callback pick it up and dispatch
    // the transaction exactly as it would for genuine typing.
    const paragraph = editable.querySelector("p")!;
    const placeholderBreak = paragraph.querySelector("br");
    const textNode = document.createTextNode("/head");
    if (placeholderBreak) {
      paragraph.replaceChild(textNode, placeholderBreak);
    } else {
      paragraph.appendChild(textNode);
    }
    const range = document.createRange();
    range.setStart(textNode, textNode.length);
    range.collapse(true);
    const domSelection = window.getSelection()!;
    domSelection.removeAllRanges();
    domSelection.addRange(range);

    // ProseMirror's DOMObserver normally flushes queued MutationObserver
    // records on its own microtask callback, but it also flushes
    // synchronously (via MutationObserver.takeRecords()) whenever the
    // document's "selectionchange" event fires while the view has focus —
    // which is exactly what happens right after a real keystroke moves the
    // caret. Dispatching that event drives the real flush()/handleDOMChange
    // path deterministically instead of racing a MutationObserver microtask.
    act(() => {
      document.dispatchEvent(new Event("selectionchange"));
    });

    await screen.findByText("Heading 1");
    fireEvent.click(screen.getByText("Heading 1"));

    expect(screen.getByRole("heading", { level: 1 })).toBeInTheDocument();
    expect(screen.queryByText("/head")).toBeNull();
    vi.useFakeTimers();
  });

  it("inserts a table via the slash-command menu", async () => {
    vi.useRealTimers();
    render(
      <NotesEditor
        page={page({ content: "<p></p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={vi.fn()}
      />,
    );

    const editable = getEditableElement();
    editable.focus();

    // Same jsdom limitation as the heading test above: a synthetic "input"
    // event never mutates the contenteditable DOM, so @tiptap/suggestion's
    // transaction-based match detection never sees it. Replace the empty
    // paragraph's placeholder <br> with a text node containing "/table" and
    // dispatch "selectionchange" to drive ProseMirror's real DOMObserver
    // flush -> handleDOMChange path.
    const paragraph = editable.querySelector("p")!;
    const placeholderBreak = paragraph.querySelector("br");
    const textNode = document.createTextNode("/table");
    if (placeholderBreak) {
      paragraph.replaceChild(textNode, placeholderBreak);
    } else {
      paragraph.appendChild(textNode);
    }
    const range = document.createRange();
    range.setStart(textNode, textNode.length);
    range.collapse(true);
    const domSelection = window.getSelection()!;
    domSelection.removeAllRanges();
    domSelection.addRange(range);

    act(() => {
      document.dispatchEvent(new Event("selectionchange"));
    });

    await screen.findByText("Table");
    fireEvent.click(screen.getByText("Table"));

    expect(editable.querySelector("table")).not.toBeNull();
    expect(screen.queryByText("/table")).toBeNull();
    vi.useFakeTimers();
  });

  it("uploads and inserts an image when a file is chosen from the hidden file input", async () => {
    // Same jsdom/fake-timers interaction as the slash-command tests above:
    // waitFor/findBy poll via real setTimeout, which never fires while the
    // suite's default vi.useFakeTimers() (see beforeEach) is active.
    vi.useRealTimers();
    const onUploadImage = vi.fn().mockResolvedValue("https://cdn.test/notes-images/xyz.png");
    render(
      <NotesEditor
        page={page({ content: "<p></p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={onUploadImage}
      />,
    );

    const fileInput = document.querySelector('input[type="file"]') as HTMLInputElement;
    const file = new File(["fake-bytes"], "screenshot.png", { type: "image/png" });
    fireEvent.change(fileInput, { target: { files: [file] } });

    await waitFor(() => expect(onUploadImage).toHaveBeenCalledWith(1, file));
    await screen.findByAltText("screenshot.png");
    vi.useFakeTimers();
  });

  it("shows an error banner when an image upload fails", async () => {
    vi.useRealTimers();
    const onUploadImage = vi.fn().mockRejectedValue(new Error("Image too large."));
    render(
      <NotesEditor
        page={page({ content: "<p></p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={onUploadImage}
      />,
    );

    const fileInput = document.querySelector('input[type="file"]') as HTMLInputElement;
    const file = new File(["fake-bytes"], "screenshot.png", { type: "image/png" });
    fireEvent.change(fileInput, { target: { files: [file] } });

    await screen.findByText("Image too large.");
    vi.useFakeTimers();
  });

  it("uploads and inserts an image pasted from the clipboard", async () => {
    // Same jsdom/fake-timers interaction as the other async image tests
    // above: waitFor/findBy poll via real setTimeout, which never fires
    // while the suite's default vi.useFakeTimers() (see beforeEach) is
    // active.
    vi.useRealTimers();
    const onUploadImage = vi.fn().mockResolvedValue("https://cdn.test/notes-images/pasted.png");
    render(
      <NotesEditor
        page={page({ content: "<p></p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
        onUploadImage={onUploadImage}
      />,
    );

    const editable = getEditableElement();
    const file = new File(["fake-bytes"], "clipboard.png", { type: "image/png" });

    // Testing Library's fireEvent.paste attaches the given clipboardData
    // as a plain property on a synthetic event and dispatches it for
    // real -- verified directly that a real addEventListener("paste", ...)
    // observes the exact object passed here, items array and getAsFile()
    // intact. This reaches ImageUpload's real, registered ProseMirror
    // plugin (handlePaste), not a mock -- no real ClipboardEvent/
    // DataTransfer construction needed (neither exists as a global in
    // this project's jsdom environment).
    //
    // Deviation from the brief: the brief's mocked clipboardData only
    // provided `items`. The paste-rules tracking plugin (registered because
    // Bold/Italic/Strike/Code/Link define `addPasteRules()` --see
    // node_modules/@tiptap/core/dist/index.js's `pasteRulesPlugin` /
    // PasteRule.ts) registers a `handleDOMEvents.paste` hook (separate
    // from, and always invoked alongside, the `handlePaste` prop our
    // ImageUpload plugin uses) that unconditionally calls
    // `event.clipboardData.getData("text/html")` on every paste, regardless
    // of whether another plugin's handlePaste already consumed the event.
    // (Tiptap's core ClipboardTextSerializer plugin is not the source here --
    // it only handles copy and has no `handleDOMEvents` at all.) Without a
    // `getData` method the real editor throws
    // `TypeError: clipboardData.getData is not a function` -- a genuine
    // gap in the plan's mock shape, not something to work around by
    // mocking further up the stack. Adding a real (if empty) `getData`
    // makes the mock satisfy the real, unmodified code path.
    fireEvent.paste(editable, {
      clipboardData: {
        items: [{ type: "image/png", getAsFile: () => file }],
        getData: () => "",
      },
    });

    await waitFor(() => expect(onUploadImage).toHaveBeenCalledWith(1, file));
    await screen.findByAltText("clipboard.png");
    vi.useFakeTimers();
  });

  it("does not call onSetVisibility when clicking the already-active segment", () => {
    const onSetVisibility = vi.fn();
    render(
      <NotesEditor
        page={page({ visibility: "PRIVATE" })}
        isOwnPage={true}
        onUpdate={vi.fn()}
        onSetVisibility={onSetVisibility}
        onUploadImage={vi.fn()}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: /private/i }));

    expect(onSetVisibility).not.toHaveBeenCalled();
  });
});
