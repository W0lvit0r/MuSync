import { describe, it, expect, vi, afterEach } from "vitest";
import { renderHook, act } from "@testing-library/react";
import { Editor } from "@tiptap/core";
import Document from "@tiptap/extension-document";
import Paragraph from "@tiptap/extension-paragraph";
import Text from "@tiptap/extension-text";
import Image from "@tiptap/extension-image";
import { ImageUpload } from "./imageUploadExtension";
import { useImageUpload } from "./useImageUpload";

describe("useImageUpload", () => {
  let editor: Editor;

  function makeEditor() {
    editor = new Editor({
      extensions: [Document, Paragraph, Text, Image, ImageUpload],
      content: "<p></p>",
    });
    return editor;
  }

  afterEach(() => {
    editor?.destroy();
  });

  it("rejects a file that is too large before calling onUploadImage", async () => {
    const instance = makeEditor();
    const onUploadImage = vi.fn();
    const { result } = renderHook(() => useImageUpload(instance, onUploadImage, 1));

    const bigFile = new File([new Uint8Array(6 * 1024 * 1024)], "big.png", {
      type: "image/png",
    });
    await act(async () => result.current.uploadAndInsert(bigFile));

    expect(onUploadImage).not.toHaveBeenCalled();
    expect(result.current.imageError).toBe("Image is larger than 5MB.");
  });

  it("rejects an unsupported file type before calling onUploadImage", async () => {
    const instance = makeEditor();
    const onUploadImage = vi.fn();
    const { result } = renderHook(() => useImageUpload(instance, onUploadImage, 1));

    const file = new File(["fake"], "doc.pdf", { type: "application/pdf" });
    await act(async () => result.current.uploadAndInsert(file));

    expect(onUploadImage).not.toHaveBeenCalled();
    expect(result.current.imageError).toBe("Unsupported file type: application/pdf");
  });

  it("inserts an image node with the returned URL on successful upload", async () => {
    const instance = makeEditor();
    const onUploadImage = vi.fn().mockResolvedValue("https://cdn.test/notes-images/abc.png");
    const { result } = renderHook(() => useImageUpload(instance, onUploadImage, 1));

    const file = new File(["fake-bytes"], "screenshot.png", { type: "image/png" });
    await act(async () => result.current.uploadAndInsert(file));

    expect(onUploadImage).toHaveBeenCalledWith(1, file);
    expect(instance.getHTML()).toContain('src="https://cdn.test/notes-images/abc.png"');
    expect(result.current.imageError).toBeNull();
  });

  it("shows an error and inserts nothing when the upload fails", async () => {
    const instance = makeEditor();
    const onUploadImage = vi.fn().mockRejectedValue(new Error("Image too large."));
    const { result } = renderHook(() => useImageUpload(instance, onUploadImage, 1));

    const file = new File(["fake-bytes"], "screenshot.png", { type: "image/png" });
    await act(async () => result.current.uploadAndInsert(file));

    expect(result.current.imageError).toBe("Image too large.");
    expect(instance.getHTML()).not.toContain("<img");
  });

  it("does not throw or leave an unhandled rejection when the editor is destroyed mid-upload", async () => {
    const instance = makeEditor();
    let resolveUpload!: (url: string) => void;
    const onUploadImage = vi.fn(
      () => new Promise<string>((resolve) => (resolveUpload = resolve)),
    );
    const { result } = renderHook(() => useImageUpload(instance, onUploadImage, 1));

    const file = new File(["fake-bytes"], "screenshot.png", { type: "image/png" });
    const uploadPromise = result.current.uploadAndInsert(file);

    // Destroy the editor while the upload is still in flight (e.g. the user
    // navigated away from the page).
    instance.destroy();

    // Resolving now must not throw synchronously, nor produce an unhandled
    // promise rejection -- awaiting the returned promise is enough to
    // surface either failure mode.
    await expect(
      act(async () => {
        resolveUpload("https://cdn.test/notes-images/abc.png");
        await uploadPromise;
      }),
    ).resolves.not.toThrow();
  });

  it("does not insert the image if the page changed before the upload resolved", async () => {
    const instance = makeEditor();
    let resolveUpload!: (url: string) => void;
    const onUploadImage = vi.fn(
      () => new Promise<string>((resolve) => (resolveUpload = resolve)),
    );
    const { result, rerender } = renderHook(
      ({ pageId }) => useImageUpload(instance, onUploadImage, pageId),
      { initialProps: { pageId: 1 } },
    );

    const file = new File(["fake-bytes"], "screenshot.png", { type: "image/png" });
    const uploadPromise = result.current.uploadAndInsert(file);

    // Switch to a different page before the upload resolves.
    rerender({ pageId: 2 });

    await act(async () => {
      resolveUpload("https://cdn.test/notes-images/abc.png");
      await uploadPromise;
    });

    expect(onUploadImage).toHaveBeenCalledWith(1, file);
    expect(instance.getHTML()).not.toContain("<img");
    expect(result.current.imageError).toBeNull();
  });

  it("clears imageError when the page changes", async () => {
    const instance = makeEditor();
    const onUploadImage = vi.fn().mockRejectedValue(new Error("Image too large."));
    const { result, rerender } = renderHook(
      ({ pageId }) => useImageUpload(instance, onUploadImage, pageId),
      { initialProps: { pageId: 1 } },
    );

    const file = new File(["fake-bytes"], "screenshot.png", { type: "image/png" });
    await act(async () => result.current.uploadAndInsert(file));
    expect(result.current.imageError).toBe("Image too large.");

    rerender({ pageId: 2 });
    expect(result.current.imageError).toBeNull();
  });

  it("wires triggerFilePicker/uploadFile into editor.storage.imageUpload", () => {
    const instance = makeEditor();
    const onUploadImage = vi.fn();
    const { result } = renderHook(() => useImageUpload(instance, onUploadImage, 1));

    expect(instance.storage.imageUpload.uploadFile).toBe(result.current.uploadAndInsert);
    // Calling triggerFilePicker should not throw even with no real file
    // input mounted (the hook's ref is null outside a real render).
    expect(() => instance.storage.imageUpload.triggerFilePicker()).not.toThrow();
  });
});
