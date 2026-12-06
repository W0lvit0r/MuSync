import type { CatalogSpell } from "@/types/CharacterEditorTypes";
import type { FeatureDTO } from "@/types/ClassesTypes";

// Character creation B3a: what a spell choice (a SPELLS Selection) allows.
// Mirrors the server's SpellChoiceRules. The member spell list stands in for
// the server's lookups: it holds the spells the campaign can see, each with
// the classes whose list holds it in this campaign (P2).

// S6 (SpellChoiceRules.fits): does this spell fit that spell choice? One rule
// for class, subclass, species and feat choices. A choice without a level
// takes nothing; one without a class takes any spell of the level.
export function spellFits(choice: FeatureDTO, spell: CatalogSpell): boolean {
  if (choice.ritualOnly && !spell.ritual) return false;
  if (choice.attackRollOnly && !spell.attackRoll) return false;
  if (choice.spellLevel == null || spell.level !== choice.spellLevel) return false;
  return choice.spellClassId == null || (spell.classIds ?? []).includes(choice.spellClassId);
}

// The spells that fit the choice, by name.
export function spellsFor(choice: FeatureDTO, spells: CatalogSpell[]): CatalogSpell[] {
  return spells.filter((spell) => spellFits(choice, spell)).sort((a, b) => a.name.localeCompare(b.name));
}

// The member spell list by id (SpellChoiceRules.visibleSpells), for the pick
// rules; null while the list is not loaded.
export function spellsById(spells: CatalogSpell[] | null | undefined): Map<number, CatalogSpell> | null {
  return spells == null ? null : new Map(spells.map((spell) => [spell.id, spell]));
}
