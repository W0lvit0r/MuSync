import { useState } from "react";
import type { CatalogClass, CharacterCatalog, ClassEntryDraft } from "@/types/CharacterEditorTypes";
import { errorFor } from "./validateDraft";
import { FieldError, EditorTabProps, PickContext, inputClass, invalidProps, LABEL_CLASS } from "./editorFields";
import { availableClasses, levelOptions } from "./classTabUtils";
import FeatureList from "./FeatureList";

export interface ClassTabProps extends EditorTabProps<ClassEntryDraft[]> {
  catalog: CharacterCatalog;
  pickContext: PickContext;
}

const BUTTON_CLASS = "border border-[#2A2A2A] bg-[#111111] px-3 py-1 text-sm text-[#EDEDED] hover:bg-[#1A1A1A]";

export default function ClassTab({ draft, catalog, errors, pickContext, onChange }: ClassTabProps) {
  const entries = draft.classes;
  const [adding, setAdding] = useState(false);
  const [picked, setPicked] = useState<CatalogClass | null>(null);
  const [newLevel, setNewLevel] = useState(1);
  // classId -> note shown after a level drop cleared its subclass.
  const [notes, setNotes] = useState<Record<number, string>>({});

  const newLevels = levelOptions(draft, null);
  const available = availableClasses(draft, catalog);
  const picking = entries.length === 0 || adding;

  const setNote = (classId: number, note: string | null) =>
    setNotes((prev) => {
      const next = { ...prev };
      if (note) next[classId] = note;
      else delete next[classId];
      return next;
    });

  const replace = (index: number, patch: Partial<ClassEntryDraft>) =>
    onChange(entries.map((e, i) => (i === index ? { ...e, ...patch } : e)));

  const changeLevel = (index: number, cls: CatalogClass | undefined, level: number) => {
    const entry = entries[index];
    const choice = cls?.subclassChoiceLevel ?? null;
    if (entry.subclassId != null && choice != null && level < choice) {
      setNote(entry.classId, `Subclass cleared: chosen at level ${choice}.`);
      replace(index, { level, subclassId: null });
    } else {
      setNote(entry.classId, null);
      replace(index, { level });
    }
  };

  const confirmAdd = () => {
    if (!picked) return;
    onChange([...entries, { classId: picked.id, level: newLevel, subclassId: null }]);
    setPicked(null);
    setAdding(false);
    setNewLevel(1);
  };

  const pick = (cls: CatalogClass) => {
    setPicked(cls);
    setNewLevel(1);
  };

  const classesError = errorFor(errors, "classes");

  return (
    <div>
      <FieldError id="classes" error={classesError} />

      <ul className="space-y-4">
        {entries.map((entry, i) => {
          const cls = catalog.classes.find((c) => c.id === entry.classId);
          const name = cls?.name ?? "Unknown class";
          const levelId = `class-${i}-level`;
          const subclassId = `class-${i}-subclass`;
          const levelError = errorFor(errors, `classes[${i}].level`);
          const subclassError = errorFor(errors, `classes[${i}].subclassId`);
          const classError = errorFor(errors, `classes[${i}].classId`);
          const choice = cls?.subclassChoiceLevel ?? null;
          const showSubclass = cls != null && choice != null && entry.level >= choice && cls.subclasses.length > 0;
          const subclass = cls?.subclasses.find((s) => s.id === entry.subclassId);
          const features = cls ? [...cls.features, ...(subclass?.features ?? [])] : [];
          const options = levelOptions(draft, i);
          const levelValues = options.includes(entry.level) ? options : [...options, entry.level].sort((a, b) => a - b);

          return (
            <li key={`${entry.classId}-${i}`} className="border border-[#2A2A2A] p-3">
              <div className="flex flex-wrap items-center gap-3">
                <span className="font-medium text-[#EDEDED]">{name}</span>
                {cls?.homebrew && <span className="text-xs text-gray-500">Homebrew</span>}
                {i === 0 && <span className="text-xs text-gray-500">first class</span>}
                <div className="ml-auto flex items-center gap-2">
                  <label htmlFor={levelId} className={LABEL_CLASS}>
                    Level
                  </label>
                  <select
                    id={levelId}
                    aria-label={`${name} level`}
                    value={entry.level}
                    onChange={(e) => changeLevel(i, cls, Number(e.target.value))}
                    className={inputClass(levelError)}
                    {...invalidProps(levelId, levelError)}
                  >
                    {levelValues.map((l) => (
                      <option key={l} value={l}>
                        {l}
                      </option>
                    ))}
                  </select>
                  <button
                    type="button"
                    aria-label={`Remove ${name}`}
                    onClick={() => {
                      setNote(entry.classId, null);
                      onChange(entries.filter((_, j) => j !== i));
                    }}
                    className={BUTTON_CLASS}
                  >
                    ✕
                  </button>
                </div>
              </div>
              <FieldError id={levelId} error={levelError} />
              <FieldError id={`class-${i}-class`} error={classError} />

              {showSubclass && (
                <div className="mt-3">
                  <label htmlFor={subclassId} className={LABEL_CLASS}>
                    Subclass
                  </label>
                  <select
                    id={subclassId}
                    aria-label={`${name} subclass`}
                    value={entry.subclassId ?? ""}
                    onChange={(e) => {
                      setNote(entry.classId, null);
                      replace(i, { subclassId: e.target.value === "" ? null : Number(e.target.value) });
                    }}
                    className={inputClass(subclassError)}
                    {...invalidProps(subclassId, subclassError)}
                  >
                    <option value="">None</option>
                    {cls.subclasses.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.name}
                        {s.homebrew ? " (Homebrew)" : ""}
                      </option>
                    ))}
                  </select>
                </div>
              )}
              <FieldError id={subclassId} error={subclassError} />
              {notes[entry.classId] && <p className="mt-1 text-xs text-gray-500">{notes[entry.classId]}</p>}

              <FeatureList features={features} upToLevel={entry.level} pickContext={pickContext} />
            </li>
          );
        })}
      </ul>

      {entries.length > 0 && !adding && newLevels.length > 0 && available.length > 0 && (
        <button type="button" onClick={() => setAdding(true)} className={`mt-4 ${BUTTON_CLASS}`}>
          Add new Class
        </button>
      )}

      {picking && newLevels.length > 0 && (
        <div className="mt-4">
          <p className={LABEL_CLASS}>{entries.length === 0 ? "Choose a class" : "Add new Class"}</p>
          <ul className="mt-2 flex flex-wrap gap-2">
            {available.map((c) => (
              <li key={c.id}>
                <button
                  type="button"
                  onClick={() => pick(c)}
                  className={`${BUTTON_CLASS} ${picked?.id === c.id ? "border-white" : ""}`}
                >
                  {c.name}
                  {c.homebrew && <span className="ml-2 text-xs text-gray-500">Homebrew</span>}
                </button>
              </li>
            ))}
          </ul>
          {picked && (
            <div className="mt-3 flex items-center gap-2">
              <label htmlFor="new-class-level" className={LABEL_CLASS}>
                Level
              </label>
              <select
                id="new-class-level"
                aria-label="New class level"
                value={newLevel}
                onChange={(e) => setNewLevel(Number(e.target.value))}
                className={inputClass(undefined)}
              >
                {newLevels.map((l) => (
                  <option key={l} value={l}>
                    {l}
                  </option>
                ))}
              </select>
              <button type="button" onClick={confirmAdd} className={BUTTON_CLASS}>
                Add class
              </button>
              {entries.length > 0 && (
                <button
                  type="button"
                  onClick={() => {
                    setPicked(null);
                    setAdding(false);
                  }}
                  className={BUTTON_CLASS}
                >
                  Cancel
                </button>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
