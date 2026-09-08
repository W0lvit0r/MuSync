import { describe, it, expect, vi } from "vitest";

vi.mock("@/config", () => ({
  NOTES_IMAGE_URL_PREFIX: "https://notes-images.test/notes-images/",
}));

import { sanitizeNoteContent } from "./sanitizeNoteContent";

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
});
