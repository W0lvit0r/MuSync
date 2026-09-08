import DOMPurify from "dompurify";
import { NOTES_IMAGE_URL_PREFIX } from "@/config";

const ALLOWED_TAGS = [
  "h1",
  "h2",
  "ul",
  "ol",
  "li",
  "p",
  "br",
  "b",
  "strong",
  "i",
  "em",
  "u",
  "table",
  "tbody",
  "tr",
  "td",
  "th",
  "colgroup",
  "col",
  "img",
];

const ALLOWED_ATTR = ["src", "alt", "width", "height"];

// Party-Notes renders other players' HTML through this exact sanitizer.
// Without restricting img src to our own storage, an <img src="https://
// attacker.example/pixel.gif"> embedded in a shared note would silently
// fire a real HTTP request -- leaking the viewing player's IP and
// user-agent to an arbitrary third party -- every time anyone opens that
// note. This hook strips any src that doesn't start with our own storage
// prefix; the cost is that a user can't reference an externally-hosted
// image URL directly (they'd need to save it locally and upload it
// through this editor instead), an accepted trade-off.
DOMPurify.addHook("uponSanitizeAttribute", (_node, data) => {
  if (data.attrName === "src" && !data.attrValue.startsWith(NOTES_IMAGE_URL_PREFIX)) {
    data.keepAttr = false;
  }
});

// Known limitation (Phase C): a table pasted in from an external source
// (browser, Word, etc.) that already has merged cells will have real
// colspan/rowspan values on paste, which persist locally but are silently
// stripped by ALLOWED_ATTR on the next reload -- producing a visibly
// deformed table (a row with fewer cells than its siblings), with no
// warning to the user. Not a security issue (the values are plain
// integers, stripped either way) but a real, silent content-mutation gap.
// This app's own table UI has no merge command, so this can only happen
// via paste. Deliberately deferred to the cell-merge/split phase, which
// will need to decide whether to allow colspan/rowspan through ALLOWED_ATTR
// (loosening it document-wide, since DOMPurify's allowlist isn't per-tag)
// or handle merged pastes some other way (e.g. splitting them on paste).
export function sanitizeNoteContent(rawHtml: string): string {
  return DOMPurify.sanitize(rawHtml, {
    ALLOWED_TAGS,
    ALLOWED_ATTR,
  });
}
