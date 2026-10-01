import type { CatalogClass, CharacterCatalog } from "@/types/CharacterEditorTypes";

// Classes offered for a new pick (amended P2): a global class that this
// campaign's homebrew class replaces stays in the catalogue, so a character
// already linked to it validates, but its replacement is offered instead.
export function selectableClasses(catalog: CharacterCatalog): CatalogClass[] {
  return catalog.classes.filter((c) => c.replacedById === null);
}
