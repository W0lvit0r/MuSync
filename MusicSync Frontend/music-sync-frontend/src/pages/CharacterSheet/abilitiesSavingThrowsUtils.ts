import { ClassDTO } from "@/types/CharacterSheetTypes";

// Per MUSYNC-104's AC: the DTO only carries raw ability scores, not their
// modifier -- the standard D&D formula is computed client-side.
export function abilityModifier(score: number): number {
  return Math.floor(score / 2) - 5;
}

// e.g. [{ className: "Cleric", level: 5 }, { className: "Warlock", level: 5 }]
// -> "Cleric 5 / Warlock 5". A class the importer couldn't match against a
// seeded ClassDefinition has a null className (see CharacterDTO) -- shown as
// "Unknown" rather than silently dropped, so a manual-review character isn't
// missing a class from its own header.
export function buildMulticlassLine(classes: ClassDTO[]): string {
  return classes
    .map((classEntry) => `${classEntry.className ?? "Unknown"} ${classEntry.level}`)
    .join(" / ");
}

// D&D convention: modifiers always show a sign, including "+0" for a zero
// modifier -- `n` already carries its own "-" when negative.
export function formatModifier(n: number): string {
  return n >= 0 ? `+${n}` : `${n}`;
}
