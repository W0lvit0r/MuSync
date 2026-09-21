import { useState } from "react";
import { ClassDTO, ClassEntryDTO, isGlobalClass } from "@/types/ClassesTypes";

export interface ClassEntryAssignmentProps {
  entries: ClassEntryDTO[];
  classes: ClassDTO[];
  onAssign: (entryId: number, classId: number) => Promise<void>;
}

const SELECT_CLASS =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none disabled:opacity-40";

function describeEntry(entry: ClassEntryDTO): string {
  const entryLabel = [entry.entryName ?? "Unnamed class", entry.level]
    .filter((part) => part !== null)
    .join(" ");
  return `${entry.characterName ?? "Unnamed character"} — ${entryLabel} (now: ${entry.className ?? "none"})`;
}

// DM-side (re)linking of every character class entry in the campaign to a
// class, global or homebrew. Saves on change, like the replaces picker.
export default function ClassEntryAssignment({
  entries,
  classes,
  onAssign,
}: ClassEntryAssignmentProps) {
  const [savingEntryId, setSavingEntryId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  const globals = classes.filter(isGlobalClass);
  const homebrew = classes.filter((c) => !isGlobalClass(c));

  async function handleChange(entryId: number, value: string) {
    if (value === "") return;
    setError(null);
    setSavingEntryId(entryId);
    try {
      await onAssign(entryId, Number(value));
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSavingEntryId(null);
    }
  }

  return (
    <div className="mb-6 border border-[#1E1E1E] px-4 py-3">
      <h3 className="mb-2 text-sm tracking-wide text-[#EDEDED]">Character class entries</h3>
      {entries.length === 0 ? (
        <p className="text-xs text-gray-500">No character has a class entry yet.</p>
      ) : (
        <div className="flex flex-col gap-2">
          {entries.map((entry) => (
            <div key={entry.entryId} className="flex flex-wrap items-center justify-between gap-3">
              <span className="text-xs text-gray-400">{describeEntry(entry)}</span>
              <select
                aria-label={`Class for ${entry.characterName} ${entry.entryName}`}
                value={entry.classId ?? ""}
                onChange={(e) => handleChange(entry.entryId, e.target.value)}
                disabled={savingEntryId === entry.entryId}
                className={SELECT_CLASS}
              >
                {entry.classId === null && <option value="">—</option>}
                <optgroup label="SRD classes">
                  {globals.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </optgroup>
                <optgroup label="Campaign classes">
                  {homebrew.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </optgroup>
              </select>
            </div>
          ))}
        </div>
      )}
      {error && <p className="mt-2 text-xs text-red-500">{error}</p>}
    </div>
  );
}
