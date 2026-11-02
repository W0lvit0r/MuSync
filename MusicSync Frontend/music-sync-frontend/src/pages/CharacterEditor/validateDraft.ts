import type { Ability, ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import type {
  CatalogClass,
  CatalogSpell,
  CharacterCatalog,
  CharacterDraft,
  ClassEntryDraft,
  DraftFieldError,
  DraftTab,
} from "@/types/CharacterEditorTypes";
import { backgroundErrors } from "./backgrounds";
import { validatePicks } from "./picks";
import { validateFeats, type FeatContext } from "./feats";
import { classSpellErrors, draftSpellBlocks, NO_SPELL_CONTEXT, type SpellContext } from "./classSpells";
import { spellsById } from "./spells";

// Mirrors the server's CharacterDraftValidator: same tabs, field paths,
// messages and order, so a client check and a server rejection look alike.
// The catalogue stands in for the server's visibility lookups. The pick
// rules (CharacterPickValidator) are in picks.ts, the feat rules
// (CharacterFeatValidator) in feats.ts, the rules of a class's chosen spells
// (ClassSpellDraftRules) in classSpells.ts.

export const TAB_ORDER: DraftTab[] = [
  "GENERAL", "CLASS", "SPECIES", "ABILITIES", "FEATS", "SPELLS", "BACKGROUND",
];

export const ABILITIES: Ability[] = ["STR", "DEX", "CON", "INT", "WIS", "CHA"];

const TEXT_FIELDS = ["age", "faith", "hair", "skin", "eyes", "height", "weight", "gender"] as const;
const MAX_TEXT = 255;
const LEVEL_MESSAGE = "Level must be between 1 and 20.";
const SCORE_MESSAGE = "Enter a score from 1 to 20.";
const MAX_IMPORTED_SCORE = 30;

export function emptyDraft(): CharacterDraft {
  return {
    name: "",
    age: "",
    faith: "",
    hair: "",
    skin: "",
    eyes: "",
    height: "",
    weight: "",
    gender: "",
    alignment: null,
    abilities: { STR: null, DEX: null, CON: null, INT: null, WIS: null, CHA: null },
    classes: [],
    speciesId: null,
    size: null,
    picks: [],
    feats: [],
    background: null,
  };
}

// The feat context of a character being created.
const NEW_CHARACTER: FeatContext = {
  imported: false,
  storedFeats: [],
  storedProficiencies: { armor: [], weapons: [], tools: [] },
  importedSpellcasting: false,
  adjustments: [],
  unlinkedClassLevels: 0,
  manualScoreBonuses: {},
};

// originalAbilities: the character's stored base scores when editing (null
// or omitted when creating). An imported score of 21-30 stays valid while it
// is unchanged; every other score must be 1 to 20.
// proficientBaseline (P3): the skills the stored character is proficient in
// whatever the draft says; omitted when creating. labels: the proficiency
// constants a value pick is checked against, when they are loaded.
// featContext (B2b): the stored character's feats and what the prerequisite
// mirror reads from it; omitted when creating. spells (B3a): the member
// spell list a spell pick is checked against, when it is loaded.
// spellContext (B3b): the stored character's chosen spells per class and
// what else the spell rules read from it; omitted when creating.
// originalBackgroundId (C2): the stored character's linked background, null
// or omitted when creating; the equipment is checked only when the
// background changes, on a character that is not imported (featContext).
export function validateDraft(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  originalAbilities?: CharacterDraft["abilities"] | null,
  proficientBaseline?: number[],
  labels?: ProficiencyLabelsDTO | null,
  featContext?: FeatContext,
  spells?: CatalogSpell[] | null,
  spellContext?: SpellContext,
  originalBackgroundId?: number | null,
): DraftFieldError[] {
  const errors: DraftFieldError[] = [];
  validateGeneral(draft, errors);
  validateClasses(draft, catalog, errors);
  // Decided here, as on the server: a pick error of a class choice also
  // carries the tab CLASS and must not hide the spell errors.
  const classesValid = !errors.some((e) => e.tab === "CLASS");
  validateSpecies(draft, catalog, errors);
  validateAbilities(draft, originalAbilities ?? null, errors);
  // C2: the background's id, equipment and replacements; the replacements
  // wait for a valid class and species.
  const classAndSpeciesValid = !errors.some((e) => e.tab === "CLASS" || e.tab === "SPECIES");
  const background = backgroundErrors(draft, catalog, originalBackgroundId ?? null,
    featContext?.imported ?? false, classAndSpeciesValid, labels ?? null);
  errors.push(...background);
  // P6/P7: picks and feats are checked only when sent and only once the
  // sources (an unknown background among them) are valid; feat errors come
  // after the pick errors.
  const sourcesValid = classAndSpeciesValid && !background.some((e) => e.field === "background.backgroundId");
  if (draft.picks != null && sourcesValid) {
    errors.push(...validatePicks(draft, catalog, proficientBaseline ?? [], labels, spells));
  }
  if (draft.feats != null && sourcesValid) {
    errors.push(
      ...validateFeats(draft, catalog, featContext ?? NEW_CHARACTER, labels, proficientBaseline ?? [], spells),
    );
  }
  // B3b: the chosen spells need the class entries to be valid, nothing else.
  // Checks 1 to 5, then the count (check 6), which the server runs on the
  // saved character; here it reads the draft's derived scores.
  if (classesValid) {
    const context = spellContext ?? NO_SPELL_CONTEXT;
    const blocks = draftSpellBlocks(draft, catalog, context, featContext ?? NEW_CHARACTER);
    errors.push(...classSpellErrors(blocks, spellsById(spells), context.chosenElsewhere));
  }
  return errors;
}

export function firstErrorTab(errors: DraftFieldError[]): DraftTab | null {
  return TAB_ORDER.find((tab) => errors.some((e) => e.tab === tab)) ?? null;
}

export function errorFor(errors: DraftFieldError[], field: string): string | undefined {
  return errors.find((e) => e.field === field)?.message;
}

function validateGeneral(draft: CharacterDraft, errors: DraftFieldError[]) {
  const name = draft.name ?? "";
  if (name.trim() === "") {
    errors.push({ tab: "GENERAL", field: "name", message: "Name is required." });
  } else {
    checkLength("name", name.trim(), errors);
  }
  for (const field of TEXT_FIELDS) checkLength(field, draft[field], errors);
}

function checkLength(field: string, value: string | null | undefined, errors: DraftFieldError[]) {
  if (value != null && value.length > MAX_TEXT) {
    errors.push({ tab: "GENERAL", field, message: "Max 255 characters." });
  }
}

// The gate the server puts before the background's replacements: no CLASS or
// SPECIES error.
export function classesAndSpeciesValid(draft: CharacterDraft, catalog: CharacterCatalog): boolean {
  const errors: DraftFieldError[] = [];
  validateClasses(draft, catalog, errors);
  validateSpecies(draft, catalog, errors);
  return errors.length === 0;
}

function isValidLevel(level: number | null | undefined): level is number {
  return typeof level === "number" && Number.isFinite(level) && level >= 1 && level <= 20;
}

function validateClasses(draft: CharacterDraft, catalog: CharacterCatalog, errors: DraftFieldError[]) {
  const entries: (ClassEntryDraft | null)[] = draft.classes ?? [];
  if (entries.length === 0) {
    errors.push({ tab: "CLASS", field: "classes", message: "Add at least one class." });
    return;
  }
  const seenClassIds = new Set<number>();
  let allLevelsValid = true;
  let total = 0;
  entries.forEach((entry, i) => {
    const prefix = `classes[${i}].`;
    if (entry == null) {
      allLevelsValid = false;
      errors.push({ tab: "CLASS", field: prefix + "classId", message: "Unknown class." });
      return;
    }

    const cls = entry.classId == null ? undefined : catalog.classes.find((c) => c.id === entry.classId);
    if (!cls) {
      errors.push({ tab: "CLASS", field: prefix + "classId", message: "Unknown class." });
    } else if (seenClassIds.has(cls.id)) {
      errors.push({ tab: "CLASS", field: prefix + "classId", message: "This class is already added." });
    } else {
      seenClassIds.add(cls.id);
    }

    const levelValid = isValidLevel(entry.level);
    if (levelValid) {
      total += entry.level;
    } else {
      allLevelsValid = false;
      errors.push({ tab: "CLASS", field: prefix + "level", message: LEVEL_MESSAGE });
    }

    if (cls && entry.subclassId != null) {
      validateSubclass(cls, entry.subclassId, levelValid ? entry.level : null, prefix, errors);
    }
  });
  if (allLevelsValid && total > 20) {
    errors.push({ tab: "CLASS", field: "classes", message: "Total level can't exceed 20." });
  }
}

function validateSubclass(
  cls: CatalogClass,
  subclassId: number,
  level: number | null,
  prefix: string,
  errors: DraftFieldError[],
) {
  const field = prefix + "subclassId";
  const choiceLevel = cls.subclassChoiceLevel;
  if (choiceLevel == null) {
    errors.push({ tab: "CLASS", field, message: "This class has no subclass choice." });
    return;
  }
  if (!cls.subclasses.some((s) => s.id === subclassId)) {
    errors.push({ tab: "CLASS", field, message: "This subclass doesn't belong to the class." });
    return;
  }
  if (level != null && level < choiceLevel) {
    errors.push({ tab: "CLASS", field, message: `Subclass is chosen at level ${choiceLevel}.` });
  }
}

function validateSpecies(draft: CharacterDraft, catalog: CharacterCatalog, errors: DraftFieldError[]) {
  if (draft.speciesId == null) {
    errors.push({ tab: "SPECIES", field: "speciesId", message: "Choose a species." });
    return;
  }
  const species = catalog.species.find((s) => s.id === draft.speciesId);
  if (!species) {
    errors.push({ tab: "SPECIES", field: "speciesId", message: "Unknown species." });
    return;
  }
  if (!species.selectable) {
    errors.push({ tab: "SPECIES", field: "speciesId", message: "Choose a subspecies." });
    return;
  }
  const sizes = species.sizes;
  const size = draft.size;
  if (sizes.length > 1) {
    if (size == null) {
      errors.push({ tab: "SPECIES", field: "size", message: "Choose a size." });
    } else if (!sizes.includes(size)) {
      errors.push({ tab: "SPECIES", field: "size", message: `This species can't be ${size}.` });
    }
  } else if (sizes.length === 1 && size != null && !sizes.includes(size)) {
    errors.push({ tab: "SPECIES", field: "size", message: `This species can't be ${size}.` });
  }
}

function validateAbilities(
  draft: CharacterDraft,
  originalAbilities: CharacterDraft["abilities"] | null,
  errors: DraftFieldError[],
) {
  for (const ability of ABILITIES) {
    const score = draft.abilities?.[ability] ?? null;
    const valid = score != null && Number.isFinite(score);
    const inRange = valid && score >= 1 && score <= 20;
    const keptImported = valid && score > 20 && score <= MAX_IMPORTED_SCORE
      && score === (originalAbilities?.[ability] ?? null);
    if (!inRange && !keptImported) {
      errors.push({ tab: "ABILITIES", field: `abilities.${ability}`, message: SCORE_MESSAGE });
    }
  }
}
