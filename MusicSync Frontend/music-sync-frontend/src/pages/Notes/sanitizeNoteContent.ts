import DOMPurify from "dompurify";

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
];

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
    ALLOWED_ATTR: [],
  });
}
