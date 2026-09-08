import { describe, it, expect, vi } from "vitest";
import { Editor } from "@tiptap/react";
import {
  slashCommandItems,
  filterSlashCommandItems,
} from "./slashCommandItems";
import { noteEditorExtensions } from "./NotesEditor";

describe("filterSlashCommandItems", () => {
  it("returns all items for an empty query", () => {
    expect(filterSlashCommandItems("")).toEqual(slashCommandItems);
  });

  it("matches by label substring, case-insensitively", () => {
    expect(filterSlashCommandItems("HEAD").map((i) => i.id)).toEqual([
      "heading1",
      "heading2",
    ]);
  });

  it("matches by keyword even when the label doesn't contain the query", () => {
    expect(filterSlashCommandItems("title").map((i) => i.id)).toEqual([
      "heading1",
    ]);
  });

  it("returns an empty array when nothing matches", () => {
    expect(filterSlashCommandItems("xyz")).toEqual([]);
  });

  it("matches a keyword prefix, not just an exact keyword", () => {
    expect(filterSlashCommandItems("ord").map((i) => i.id)).toEqual([
      "orderedList",
    ]);
  });

  it("trims whitespace before matching", () => {
    expect(filterSlashCommandItems("  h1  ").map((i) => i.id)).toEqual([
      "heading1",
    ]);
  });
});

describe("slashCommandItems' run functions", () => {
  function makeEditor(content: string) {
    return new Editor({ extensions: noteEditorExtensions, content });
  }

  it("heading1 toggles an H1", () => {
    const editor = makeEditor("<p>Some text</p>");
    slashCommandItems.find((i) => i.id === "heading1")!.run(editor);
    expect(editor.isActive("heading", { level: 1 })).toBe(true);
    editor.destroy();
  });

  it("heading2 toggles an H2", () => {
    const editor = makeEditor("<p>Some text</p>");
    slashCommandItems.find((i) => i.id === "heading2")!.run(editor);
    expect(editor.isActive("heading", { level: 2 })).toBe(true);
    editor.destroy();
  });

  it("bulletList toggles a bullet list", () => {
    const editor = makeEditor("<p>Some text</p>");
    slashCommandItems.find((i) => i.id === "bulletList")!.run(editor);
    expect(editor.isActive("bulletList")).toBe(true);
    editor.destroy();
  });

  it("orderedList toggles a numbered list", () => {
    const editor = makeEditor("<p>Some text</p>");
    slashCommandItems.find((i) => i.id === "orderedList")!.run(editor);
    expect(editor.isActive("orderedList")).toBe(true);
    editor.destroy();
  });

  it("table inserts a table", () => {
    const editor = makeEditor("<p></p>");
    slashCommandItems.find((i) => i.id === "table")!.run(editor);
    expect(editor.isActive("table")).toBe(true);
    editor.destroy();
  });

  it("image triggers the file picker via editor.storage", () => {
    const editor = makeEditor("<p></p>");
    const triggerFilePicker = vi.fn();
    editor.storage.imageUpload.triggerFilePicker = triggerFilePicker;

    slashCommandItems.find((i) => i.id === "image")!.run(editor);

    expect(triggerFilePicker).toHaveBeenCalledTimes(1);
    editor.destroy();
  });
});
