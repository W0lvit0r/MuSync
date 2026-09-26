import { describe, it, expect, vi, beforeEach } from "vitest";

vi.mock("@/config", () => ({
  NOTES_IMAGE_URL_PREFIX: "https://notes-images.test/notes-images/",
}));

import { sanitizeNoteContent, isValidImageUrlPrefix } from "./sanitizeNoteContent";

describe("sanitizeNoteContent", () => {
  it("keeps allowed formatting tags", () => {
    const html = "<h1>Recap</h1><ul><li>Killed the dragon</li></ul>";
    expect(sanitizeNoteContent(html)).toBe(html);
  });

  it("strips script tags entirely", () => {
    const html = "<p>Hello</p><script>alert('xss')</script>";
    expect(sanitizeNoteContent(html)).toBe("<p>Hello</p>");
  });

  it("strips disallowed tags and event-handler attributes", () => {
    const html = "<iframe src=\"evil\"></iframe><p onclick=\"evil()\">Hi</p>";
    expect(sanitizeNoteContent(html)).toBe("<p>Hi</p>");
  });

  it("returns an empty string for empty input", () => {
    expect(sanitizeNoteContent("")).toBe("");
  });

  it("strips h3 now that only h1/h2 are exposed in the editor toolbar", () => {
    const html = "<h3>Old heading</h3><p>Text</p>";
    expect(sanitizeNoteContent(html)).toBe("Old heading<p>Text</p>");
  });

  it("keeps underline now that the toolbar can produce it", () => {
    const html = "<p><u>Underlined</u></p>";
    expect(sanitizeNoteContent(html)).toBe(html);
  });

  it("keeps table structural tags now that Phase C adds table support", () => {
    const html =
      "<table><colgroup><col><col></colgroup><tbody><tr><th>A</th><th>B</th></tr><tr><td>1</td><td>2</td></tr></tbody></table>";
    expect(sanitizeNoteContent(html)).toBe(html);
  });

  it("strips colspan/rowspan attributes from table cells", () => {
    const html =
      '<table><tbody><tr><td colspan="2" rowspan="1">Cell</td></tr></tbody></table>';
    expect(sanitizeNoteContent(html)).toBe(
      "<table><tbody><tr><td>Cell</td></tr></tbody></table>",
    );
  });

  it("keeps an img tag whose src matches our own storage prefix", () => {
    const html =
      '<p><img src="https://notes-images.test/notes-images/abc123.png" alt="A screenshot" width="300" height="200"></p>';
    expect(sanitizeNoteContent(html)).toBe(html);
  });

  it("strips the src of an img pointing at a domain other than our storage prefix", () => {
    const html = '<p><img src="https://attacker.example/pixel.gif" alt="tracker"></p>';
    expect(sanitizeNoteContent(html)).toBe('<p><img alt="tracker"></p>');
  });

  it("strips event-handler attributes from an otherwise-allowed img", () => {
    const html = '<p><img src="https://notes-images.test/notes-images/a.png" onerror="alert(1)"></p>';
    expect(sanitizeNoteContent(html)).toBe(
      '<p><img src="https://notes-images.test/notes-images/a.png"></p>',
    );
  });
});

describe("isValidImageUrlPrefix", () => {
  it("accepts a well-formed absolute http(s) URL ending in '/'", () => {
    expect(isValidImageUrlPrefix("https://notes-images.test/notes-images/")).toBe(true);
    expect(isValidImageUrlPrefix("http://cdn.example.com/notes-images/")).toBe(true);
  });

  it("rejects a blank value", () => {
    expect(isValidImageUrlPrefix("")).toBe(false);
  });

  it("rejects a value missing the trailing slash", () => {
    // Without a mandatory trailing slash, "https://cdn.example.com" would
    // admit "https://cdn.example.com.attacker.test/pixel.gif" downstream,
    // since .startsWith() doesn't respect URL/path boundaries.
    expect(isValidImageUrlPrefix("https://cdn.example.com")).toBe(false);
  });

  it("rejects a non-http(s) protocol", () => {
    expect(isValidImageUrlPrefix("ftp://cdn.example.com/notes-images/")).toBe(false);
  });

  it("rejects a relative path", () => {
    expect(isValidImageUrlPrefix("/notes-images/")).toBe(false);
  });
});

// sanitizeNoteContent.ts validates NOTES_IMAGE_URL_PREFIX once, at module
// load time (so a misconfigured deployment fails immediately and loudly
// instead of silently reopening the tracking-pixel vector this module
// exists to close). That means the top-level `vi.mock("@/config", ...)`
// above -- already a well-formed value -- can't also exercise the blank/
// malformed case within the same module instance. Reset the module
// registry and re-mock "@/config" with a bad value, then dynamically
// re-import the module fresh, to prove the throw actually fires.
describe("sanitizeNoteContent module load validation", () => {
  beforeEach(() => {
    vi.resetModules();
  });

  it("throws at import time when NOTES_IMAGE_URL_PREFIX is blank", async () => {
    vi.doMock("@/config", () => ({ NOTES_IMAGE_URL_PREFIX: "" }));
    await expect(import("./sanitizeNoteContent")).rejects.toThrow(
      /VITE_NOTES_IMAGE_URL_PREFIX must be an absolute http\(s\) URL/,
    );
  });

  it("throws at import time when NOTES_IMAGE_URL_PREFIX has no trailing slash", async () => {
    vi.doMock("@/config", () => ({ NOTES_IMAGE_URL_PREFIX: "https://cdn.example.com" }));
    await expect(import("./sanitizeNoteContent")).rejects.toThrow(
      /VITE_NOTES_IMAGE_URL_PREFIX must be an absolute http\(s\) URL/,
    );
  });
});
