import { useEffect, useState } from "react";
import { ClassDTO } from "@/types/ClassesTypes";

export interface ClassReplacesPickerProps {
  cls: ClassDTO;
  globals: ClassDTO[];
  onSave: (replacesClassId: number | null) => Promise<void>;
}

const SELECT_CLASS =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none disabled:opacity-40";

// Which global (SRD) class a homebrew class stands in for. Saves on change;
// the select stays bound to cls.replacesClassId, so a rejected save leaves
// it showing the stored link.
export default function ClassReplacesPicker({ cls, globals, onSave }: ClassReplacesPickerProps) {
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setError(null);
  }, [cls.id]);

  async function handleChange(value: string) {
    setError(null);
    setSaving(true);
    try {
      await onSave(value === "" ? null : Number(value));
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="mb-4">
      <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
        Replaces SRD class
        <select
          value={cls.replacesClassId ?? ""}
          onChange={(e) => handleChange(e.target.value)}
          disabled={saving}
          className={SELECT_CLASS}
        >
          <option value="">None</option>
          {globals.map((g) => (
            <option key={g.id} value={g.id}>
              {g.name}
            </option>
          ))}
        </select>
        {saving && <span className="text-gray-500">Saving...</span>}
      </label>
      {error && <p className="mt-2 text-xs text-red-500">{error}</p>}
    </div>
  );
}
