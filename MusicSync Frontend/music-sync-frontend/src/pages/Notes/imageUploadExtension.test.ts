import { describe, it, expect, vi } from "vitest";
import { Editor } from "@tiptap/core";
import Document from "@tiptap/extension-document";
import Paragraph from "@tiptap/extension-paragraph";
import Text from "@tiptap/extension-text";
import {
  ImageUpload,
  extractPastedImageFile,
  showUploadingDecoration,
  hideUploadingDecoration,
} from "./imageUploadExtension";

describe("extractPastedImageFile", () => {
  it("returns the File when clipboardData has an image item", () => {
    const file = new File(["fake-bytes"], "x.png", { type: "image/png" });
    const event = {
      clipboardData: {
        items: [{ type: "image/png", getAsFile: () => file }],
      },
    };
    expect(extractPastedImageFile(event)).toBe(file);
  });

  it("returns null when clipboardData has no image item", () => {
    const event = {
      clipboardData: {
        items: [{ type: "text/plain", getAsFile: () => null }],
      },
    };
    expect(extractPastedImageFile(event)).toBeNull();
  });

  it("returns null when clipboardData is null", () => {
    expect(extractPastedImageFile({ clipboardData: null })).toBeNull();
  });

  it("returns null when clipboardData.items is empty", () => {
    expect(extractPastedImageFile({ clipboardData: { items: [] } })).toBeNull();
  });
});

describe("ImageUpload extension", () => {
  function makeEditor() {
    return new Editor({
      extensions: [Document, Paragraph, Text, ImageUpload],
      content: "<p></p>",
    });
  }

  it("exposes default no-op triggerFilePicker/uploadFile in storage", async () => {
    const editor = makeEditor();
    expect(typeof editor.storage.imageUpload.triggerFilePicker).toBe("function");
    expect(typeof editor.storage.imageUpload.uploadFile).toBe("function");
    // Neither throws when called with no wiring set up yet.
    editor.storage.imageUpload.triggerFilePicker();
    await editor.storage.imageUpload.uploadFile(new File([], "x.png"));
    editor.destroy();
  });

  it("calls storage.uploadFile with the pasted image on paste", () => {
    const editor = makeEditor();
    const uploadFile = vi.fn();
    editor.storage.imageUpload.uploadFile = uploadFile;

    const file = new File(["fake-bytes"], "x.png", { type: "image/png" });
    const fakeEvent = {
      clipboardData: { items: [{ type: "image/png", getAsFile: () => file }] },
      preventDefault: vi.fn(),
    };
    const plugin = editor.view.state.plugins.find(
      (p) => (p.spec as { key?: { key: string } }).key?.key === "imageUpload$",
    );
    expect(plugin).toBeDefined();
    const handled = plugin!.props.handlePaste!.call(
      plugin!,
      editor.view,
      fakeEvent as unknown as ClipboardEvent,
      editor.state.doc.slice(0, 0),
    );

    expect(handled).toBe(true);
    expect(fakeEvent.preventDefault).toHaveBeenCalled();
    expect(uploadFile).toHaveBeenCalledWith(file);
    editor.destroy();
  });

  it("does not intercept a paste with no image (returns false)", () => {
    const editor = makeEditor();
    const uploadFile = vi.fn();
    editor.storage.imageUpload.uploadFile = uploadFile;

    const fakeEvent = {
      clipboardData: { items: [{ type: "text/plain", getAsFile: () => null }] },
      preventDefault: vi.fn(),
    };
    const plugin = editor.view.state.plugins.find(
      (p) => (p.spec as { key?: { key: string } }).key?.key === "imageUpload$",
    );
    expect(plugin).toBeDefined();
    const handled = plugin!.props.handlePaste!.call(
      plugin!,
      editor.view,
      fakeEvent as unknown as ClipboardEvent,
      editor.state.doc.slice(0, 0),
    );

    expect(handled).toBe(false);
    expect(fakeEvent.preventDefault).not.toHaveBeenCalled();
    expect(uploadFile).not.toHaveBeenCalled();
    editor.destroy();
  });

  it("shows an uploading decoration, then hides it", () => {
    const editor = makeEditor();
    const plugin = editor.view.state.plugins.find(
      (p) => (p.spec as { key?: { key: string } }).key?.key === "imageUpload$",
    );
    expect(plugin).toBeDefined();

    showUploadingDecoration(editor, 0);
    expect(plugin!.getState(editor.state)?.find().length).toBe(1);

    hideUploadingDecoration(editor);
    expect(plugin!.getState(editor.state)?.find().length).toBe(0);

    editor.destroy();
  });
});
