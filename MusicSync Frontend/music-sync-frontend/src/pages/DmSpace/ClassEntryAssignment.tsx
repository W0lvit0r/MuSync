import { useState } from "react";
import { ClassDTO, ClassEntryDTO, isGlobalClass, SubclassGroupDTO } from "@/types/ClassesTypes";

export interface ClassEntryAssignmentProps {
  entries: ClassEntryDTO[];
  classes: ClassDTO[];
  onAssign: (entryId: number, classId: number) => Promise<void>;
  subclassGroups: SubclassGroupDTO[];
  onAssignSubclass: (entryId: number, subclassId: number | null) => Promise<void>;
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
  subclassGroups,
  onAssignSubclass,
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

  async function handleChangeSubclass(entryId: number, value: string) {
    setError(null);
    setSavingEntryId(entryId);
    try {
      await onAssignSubclass(entryId, value === "" ? null : Number(value));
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
          {entries.map((entry) => {
            const subclassGroup = subclassGroups.find((g) => g.classId === entry.classId);
            const subclassOptions = subclassGroup?.subclasses ?? [];
            // A link the groups don't list (stale or failed groups) still
            // gets an option, so the select shows the real link.
            const missingLink =
              entry.subclassId !== null &&
              !subclassOptions.some((s) => s.id === entry.subclassId);
            const subclassDisabled =
              entry.classId === null ||
              (subclassGroup === undefined && entry.subclassId === null);
            const showImportHint = entry.subclassId === null && !!entry.subclassName;
            return (
              <div key={entry.entryId} className="flex flex-col gap-1">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <span className="text-xs text-gray-400">{describeEntry(entry)}</span>
                  <div className="flex items-center gap-2">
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
                    <select
                      aria-label={`Subclass for ${entry.characterName} ${entry.entryName}`}
                      value={entry.subclassId ?? ""}
                      onChange={(e) => handleChangeSubclass(entry.entryId, e.target.value)}
                      disabled={subclassDisabled || savingEntryId === entry.entryId}
                      className={SELECT_CLASS}
                    >
                      <option value="">—</option>
                      {subclassOptions.map((s) => (
                        <option key={s.id} value={s.id}>
                          {s.name}
                        </option>
                      ))}
                      {missingLink && (
                        <option value={entry.subclassId!}>
                          {entry.linkedSubclassName ?? `Subclass #${entry.subclassId}`}
                        </option>
                      )}
                    </select>
                  </div>
                </div>
                {showImportHint && (
                  <p className="text-xs text-gray-500">{`Imported: ${entry.subclassName}`}</p>
                )}
              </div>
            );
          })}
        </div>
      )}
      {error && <p className="mt-2 text-xs text-red-500">{error}</p>}
    </div>
  );
}
