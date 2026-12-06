import { ALIGNMENTS, type CharacterDraft } from "@/types/CharacterEditorTypes";
import type { AlignmentEnum } from "@/types/CharacterSheetTypes";
import { errorFor } from "./validateDraft";
import { EditorTabProps, FieldError, inputClass, invalidProps, LABEL_CLASS } from "./editorFields";

type TextField = "name" | "age" | "faith" | "hair" | "skin" | "eyes" | "height" | "weight" | "gender";

const TEXT_FIELDS: { field: TextField; label: string }[] = [
  { field: "name", label: "Name" },
  { field: "age", label: "Age" },
  { field: "faith", label: "Faith" },
  { field: "hair", label: "Hair" },
  { field: "skin", label: "Skin" },
  { field: "eyes", label: "Eyes" },
  { field: "height", label: "Height" },
  { field: "weight", label: "Weight" },
  { field: "gender", label: "Gender" },
];

// "LAWFUL_GOOD" -> "Lawful Good"
export function alignmentLabel(alignment: AlignmentEnum): string {
  return alignment
    .split("_")
    .map((word) => word.charAt(0) + word.slice(1).toLowerCase())
    .join(" ");
}

export default function GeneralTab({ draft, errors, onChange }: EditorTabProps<Partial<CharacterDraft>>) {
  const alignmentError = errorFor(errors, "alignment");

  return (
    <div className="grid max-w-3xl grid-cols-1 gap-4 sm:grid-cols-2">
      {TEXT_FIELDS.map(({ field, label }) => {
        const id = `draft-${field}`;
        const error = errorFor(errors, field);
        return (
          <div key={field} className={field === "name" ? "sm:col-span-2" : undefined}>
            <label htmlFor={id} className={LABEL_CLASS}>
              {label}
            </label>
            <input
              id={id}
              type="text"
              value={draft[field] ?? ""}
              onChange={(e) => onChange({ [field]: e.target.value })}
              className={inputClass(error)}
              {...invalidProps(id, error)}
            />
            <FieldError id={id} error={error} />
          </div>
        );
      })}
      <div>
        <label htmlFor="draft-alignment" className={LABEL_CLASS}>
          Alignment
        </label>
        <select
          id="draft-alignment"
          value={draft.alignment ?? ""}
          onChange={(e) =>
            onChange({ alignment: e.target.value === "" ? null : (e.target.value as AlignmentEnum) })
          }
          className={inputClass(alignmentError)}
          {...invalidProps("draft-alignment", alignmentError)}
        >
          <option value="">—</option>
          {ALIGNMENTS.map((a) => (
            <option key={a} value={a}>
              {alignmentLabel(a)}
            </option>
          ))}
        </select>
        <FieldError id="draft-alignment" error={alignmentError} />
      </div>
    </div>
  );
}
