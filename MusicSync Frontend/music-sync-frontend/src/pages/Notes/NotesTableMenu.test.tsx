import { describe, it, expect, afterEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { Editor } from "@tiptap/react";
import NotesTableMenu from "./NotesTableMenu";
import { noteEditorExtensions } from "./NotesEditor";

describe("NotesTableMenu", () => {
  let editor: Editor;
  let container: HTMLDivElement;

  // Mirrors NotesBubbleMenu.test.tsx's createMountedEditorWithSelection:
  // BubbleMenu only inserts its floating element once shouldShow evaluates
  // to true at least once, and only into a DOM node attached to document
  // (an Editor built without an `element` option gets a detached placeholder
  // div `screen` can never see). insertTable() itself places the selection
  // inside the first cell (see node_modules/@tiptap/extension-table/dist/
  // index.cjs's insertTable command: it sets a TextSelection near
  // `tr.selection.from + 1`, i.e. just inside the inserted table), so no
  // extra selection setup is needed for editor.isActive("table") to be true.
  //
  // NotesTableMenu's shouldShow also requires view.hasFocus() (see
  // NotesTableMenu.tsx's Finding-2 fix), so -- exactly as
  // NotesBubbleMenu.test.tsx's createMountedEditorWithSelection() does --
  // focus is established via `editor.view.focus()` directly rather than the
  // `focus` chain command, which defers the actual `view.dom.focus()` call
  // to `requestAnimationFrame` and would leave `document.activeElement`
  // unset by the time this synchronous setup returns.
  function createMountedEditorWithTable() {
    container = document.createElement("div");
    document.body.appendChild(container);
    const instance = new Editor({
      element: container,
      extensions: noteEditorExtensions,
      content: "<p></p>",
    });
    instance.commands.insertTable({ rows: 2, cols: 2, withHeaderRow: true });
    instance.view.focus();
    return instance;
  }

  afterEach(() => {
    editor?.destroy();
    container?.remove();
  });

  it("renders Add Row, Delete Row, Add Column, Delete Column, and Delete Table controls", () => {
    editor = createMountedEditorWithTable();
    render(<NotesTableMenu editor={editor} />);

    expect(screen.getByRole("button", { name: "Add row", hidden: true })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Delete row", hidden: true })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Add column", hidden: true })).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Delete column", hidden: true }),
    ).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Delete table", hidden: true })).toBeInTheDocument();
  });

  it("adds a row when Add Row is clicked", () => {
    editor = createMountedEditorWithTable();
    render(<NotesTableMenu editor={editor} />);

    const rowsBefore = editor.view.dom.querySelectorAll("tr").length;
    fireEvent.click(screen.getByRole("button", { name: "Add row", hidden: true }));

    expect(editor.view.dom.querySelectorAll("tr").length).toBe(rowsBefore + 1);
  });

  it("adds a column when Add Column is clicked", () => {
    editor = createMountedEditorWithTable();
    render(<NotesTableMenu editor={editor} />);

    const cellsBefore = editor.view.dom.querySelectorAll("tr")[0].children.length;
    fireEvent.click(screen.getByRole("button", { name: "Add column", hidden: true }));

    expect(editor.view.dom.querySelectorAll("tr")[0].children.length).toBe(cellsBefore + 1);
  });

  it("deletes a row when Delete Row is clicked", () => {
    editor = createMountedEditorWithTable();
    render(<NotesTableMenu editor={editor} />);

    const rowsBefore = editor.view.dom.querySelectorAll("tr").length;
    fireEvent.click(screen.getByRole("button", { name: "Delete row", hidden: true }));

    expect(editor.view.dom.querySelectorAll("tr").length).toBe(rowsBefore - 1);
  });

  it("deletes a column when Delete Column is clicked", () => {
    editor = createMountedEditorWithTable();
    render(<NotesTableMenu editor={editor} />);

    const cellsBefore = editor.view.dom.querySelectorAll("tr")[0].children.length;
    fireEvent.click(screen.getByRole("button", { name: "Delete column", hidden: true }));

    expect(editor.view.dom.querySelectorAll("tr")[0].children.length).toBe(cellsBefore - 1);
  });

  it("removes the table entirely when Delete Table is clicked", () => {
    editor = createMountedEditorWithTable();
    render(<NotesTableMenu editor={editor} />);

    fireEvent.click(screen.getByRole("button", { name: "Delete table", hidden: true }));

    expect(editor.isActive("table")).toBe(false);
    expect(editor.view.dom.querySelector("table")).toBeNull();
  });
});
