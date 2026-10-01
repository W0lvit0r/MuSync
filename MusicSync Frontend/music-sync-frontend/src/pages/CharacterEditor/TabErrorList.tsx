import type { DraftFieldError } from "@/types/CharacterEditorTypes";

// Every message of one tab, for the placeholder tabs (Class, Species).
export default function TabErrorList({ errors, tab }: { errors: DraftFieldError[]; tab: DraftFieldError["tab"] }) {
  const messages = errors.filter((e) => e.tab === tab);
  if (messages.length === 0) return null;
  return (
    <ul className="mt-2">
      {messages.map((e) => (
        <li key={`${e.field}:${e.message}`} className="mt-1 text-xs text-red-500">
          {e.message}
        </li>
      ))}
    </ul>
  );
}
