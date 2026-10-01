import type { CharacterCatalog, ClassEntryDraft } from "@/types/CharacterEditorTypes";
import { EditorTabProps } from "./editorFields";
import TabErrorList from "./TabErrorList";

export interface ClassTabProps extends EditorTabProps<ClassEntryDraft[]> {
  catalog: CharacterCatalog;
}

// Placeholder until Task 8 builds the Class tab; it already shows the
// tab's validation messages so a Finish on a class problem is readable.
export default function ClassTab({ errors }: ClassTabProps) {
  return (
    <div>
      <p className="text-sm text-gray-500">Class tab</p>
      <TabErrorList errors={errors} tab="CLASS" />
    </div>
  );
}
