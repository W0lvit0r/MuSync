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

export function sanitizeNoteContent(rawHtml: string): string {
  return DOMPurify.sanitize(rawHtml, {
    ALLOWED_TAGS,
    ALLOWED_ATTR: [],
  });
}
