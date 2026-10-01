import type { CharacterCatalog } from "@/types/CharacterEditorTypes";
import { EditorTabProps, SpeciesPatch } from "./editorFields";
import TabErrorList from "./TabErrorList";

export interface SpeciesTabProps extends EditorTabProps<SpeciesPatch> {
  catalog: CharacterCatalog;
  totalLevel: number;
}

// Placeholder until Task 9 builds the Species tab; it already shows the
// tab's validation messages so a Finish on a species problem is readable.
export default function SpeciesTab({ errors }: SpeciesTabProps) {
  return (
    <div>
      <p className="text-sm text-gray-500">Species tab</p>
      <TabErrorList errors={errors} tab="SPECIES" />
    </div>
  );
}
