import type { CatalogClass, CharacterCatalog, CharacterDraft } from "@/types/CharacterEditorTypes";
import type { FeatureDTO } from "@/types/ClassesTypes";
import { selectableClasses } from "./catalogUtils";

export const MAX_TOTAL_LEVEL = 20;

// Levels a class entry may take: 1 up to what the other entries leave of 20.
// entryIndex null = a class not yet added.
export function levelOptions(draft: CharacterDraft, entryIndex: number | null): number[] {
  const others = draft.classes.reduce((sum, c, i) => (i === entryIndex ? sum : sum + c.level), 0);
  const max = MAX_TOTAL_LEVEL - others;
  return Array.from({ length: Math.max(0, max) }, (_, i) => i + 1);
}

// Classes that can still be added: selectable (not replaced) and not yet chosen.
export function availableClasses(draft: CharacterDraft, catalog: CharacterCatalog): CatalogClass[] {
  const chosen = new Set(draft.classes.map((c) => c.classId));
  return selectableClasses(catalog).filter((c) => !chosen.has(c.id));
}

export function featuresUpTo(features: FeatureDTO[], level: number): FeatureDTO[] {
  return features
    .filter((f) => f.level <= level)
    .sort((a, b) => a.level - b.level || a.name.localeCompare(b.name));
}
