import type {
  CatalogClass,
  CatalogSpecies,
  CharacterCatalog,
  CharacterDraft,
  CharacterEditorData,
} from "@/types/CharacterEditorTypes";

// Shared catalogue for the character editor tests:
// Fighter (subclass at 3: Champion), Wizard (subclass at 2: Evoker),
// Commoner (no subclass choice); Dwarf (parent) > Hill Dwarf (leaf, Medium),
// Changeling (leaf, Small or Medium).
export function buildCatalogClass(overrides: Partial<CatalogClass> = {}): CatalogClass {
  return {
    id: 1,
    name: "Fighter",
    homebrew: false,
    hitDie: "D10",
    subclassChoiceLevel: 3,
    replacedById: null,
    features: [],
    subclasses: [{ id: 11, name: "Champion", homebrew: false, features: [] }],
    ...overrides,
  };
}

export function buildCatalogSpecies(overrides: Partial<CatalogSpecies> = {}): CatalogSpecies {
  return {
    id: 21,
    name: "Hill Dwarf",
    homebrew: false,
    parentId: 20,
    selectable: true,
    sizes: ["MEDIUM"],
    features: [],
    ...overrides,
  };
}

export function buildCatalog(): CharacterCatalog {
  return {
    classes: [
      buildCatalogClass(),
      buildCatalogClass({
        id: 2,
        name: "Wizard",
        hitDie: "D6",
        subclassChoiceLevel: 2,
        subclasses: [{ id: 12, name: "Evoker", homebrew: false, features: [] }],
      }),
      buildCatalogClass({ id: 3, name: "Commoner", subclassChoiceLevel: null, subclasses: [] }),
    ],
    species: [
      buildCatalogSpecies({ id: 20, name: "Dwarf", parentId: null, selectable: false }),
      buildCatalogSpecies(),
      buildCatalogSpecies({ id: 22, name: "Changeling", parentId: null, sizes: ["SMALL", "MEDIUM"] }),
    ],
  };
}

// A draft that passes every rule against buildCatalog().
export function buildValidDraft(overrides: Partial<CharacterDraft> = {}): CharacterDraft {
  return {
    name: "Ivy",
    age: "",
    faith: "",
    hair: "",
    skin: "",
    eyes: "",
    height: "",
    weight: "",
    gender: "",
    alignment: null,
    abilities: { STR: 10, DEX: 12, CON: 14, INT: 8, WIS: 13, CHA: 15 },
    classes: [{ classId: 1, level: 3, subclassId: 11 }],
    speciesId: 21,
    size: null,
    ...overrides,
  };
}

export function buildEditorData(overrides: Partial<CharacterEditorData> = {}): CharacterEditorData {
  return {
    ...buildValidDraft(),
    id: 9,
    campaignId: 7,
    ownerId: 5,
    adjustments: [],
    unlinkedClassNames: [],
    ...overrides,
  };
}
