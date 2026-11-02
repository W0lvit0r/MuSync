import { proficiencyLabelsFor } from "@/pages/DmSpace/effectUtils";
import { classesAndSpeciesValid } from "./validateDraft";
import type {
  BackgroundDraft,
  BackgroundReplacement,
  CatalogBackground,
  CharacterCatalog,
  CharacterDraft,
  DraftFieldError,
  PickDraft,
} from "@/types/CharacterEditorTypes";
import type { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import type { FeatureDTO } from "@/types/ClassesTypes";
import type { UnfinishedItem } from "./EditorTabBar";
import {
  activeFeats,
  featSelections,
  grantedFeatures,
  grantsSkillProficiency,
  picksNeeded,
} from "./feats";
import {
  activeFeatures,
  choiceSources,
  currentType,
  isProficiency,
  openChoices,
  pickOf,
} from "./picks";

// Character creation C2: the background rules of a draft. Mirrors the
// server's BackgroundDraftRules (duplicates, replacements, equipment) and the
// background part of CharacterDraftValidator: same order, same messages. The
// catalogue stands in for the server's lookups.

const TAB = "BACKGROUND";
const UNKNOWN_BACKGROUND = "Unknown background.";
const NOT_A_DUPLICATE = "This proficiency isn't a duplicate.";
const ALREADY_HELD = "You already have this proficiency.";
const UNKNOWN_PROFICIENCY = "Unknown proficiency.";
const NOT_ALLOWED_ITEM = "Not an allowed item.";

// Skills and tools an app source grants.
interface Held {
  skills: Set<number>;
  tools: Set<string>;
}

const emptyHeld = (): Held => ({ skills: new Set(), tools: new Set() });

// ---- lookups ---------------------------------------------------------------

export function backgroundOf(draft: CharacterDraft, catalog: CharacterCatalog): CatalogBackground | null {
  const id = draft.background?.backgroundId;
  if (id == null) return null;
  return (catalog.backgrounds ?? []).find((background) => background.id === id) ?? null;
}

// P4: a replacement counts while the background is linked; the server's
// proficientSkillIds leaves them out, so an Expertise check adds the draft's own.
export function replacementSkillIds(draft: CharacterDraft, catalog: CharacterCatalog): number[] {
  if (backgroundOf(draft, catalog) === null) return [];
  return replacementsOf(draft.background).flatMap((row) => (row?.replacementSkillId != null ? [row.replacementSkillId] : []));
}

// The tools the draft's replacements give while the background is linked
// (the feat prerequisites read them as held).
export function replacementToolValues(draft: CharacterDraft, catalog: CharacterCatalog): string[] {
  if (backgroundOf(draft, catalog) === null) return [];
  return replacementsOf(draft.background).flatMap((row) => (row?.replacementTool != null ? [row.replacementTool] : []));
}

function replacementsOf(background: BackgroundDraft | null | undefined): BackgroundReplacement[] {
  return background?.replacements ?? [];
}

// ---- duplicates (P5) -------------------------------------------------------

// P5: FULL or EXPERTISE; an unset level is FULL, a HALF one is no duplicate.
function counts(level: string | null | undefined): boolean {
  return level == null || level === "FULL" || level === "EXPERTISE";
}

// A fixed grant of the feature: a skill (at a counting level) or a tool.
// Languages, armor and weapons are never duplicates.
function addFixed(feature: FeatureDTO, firstClass: boolean, held: Held) {
  for (const passive of feature.passives ?? []) {
    for (const effect of passive.effects ?? []) {
      if (effect.effectType !== "PROFICIENCY" || (effect.firstClassOnly && !firstClass)) continue;
      if (effect.category === "SKILL") {
        if (effect.skillDefinitionId != null && counts(effect.level)) held.skills.add(effect.skillDefinitionId);
      } else if (effect.category === "TOOL" && effect.value != null) {
        held.tools.add(effect.value);
      }
    }
  }
}

// A picked value is a tool when the choice's one value category is TOOL. In a
// choice of two value categories (tool and armor, say) it is one when the
// labels know it as a tool, as the server's valueCategory does; without the
// labels it is left out and the server decides.
function isToolValue(selection: FeatureDTO, value: string, labels: ProficiencyLabelsDTO | null): boolean {
  const categories = [selection.proficiencyCategory, selection.secondProficiencyCategory];
  if (!categories.includes("TOOL")) return false;
  if (categories.every((category) => category == null || category === "TOOL" || category === "SKILL")) return true;
  return labels !== null && isProficiency("TOOL", value, labels);
}

// The picks of a PROFICIENCY choice, up to `allowed`. An Expertise choice that
// requires proficiency grants none itself.
function addPicks(selection: FeatureDTO, allowed: number, picks: PickDraft[], held: Held, labels: ProficiencyLabelsDTO | null) {
  if (currentType(selection) !== "PROFICIENCY") return;
  const entry = pickOf(picks, selection.id);
  if (grantsSkillProficiency(selection) && counts(selection.proficiencyLevel)) {
    [...new Set(entry.skillIds)].slice(0, allowed).forEach((id) => held.skills.add(id));
  }
  [...new Set(entry.values)].slice(0, allowed)
    .filter((value) => isToolValue(selection, value, labels))
    .forEach((value) => held.tools.add(value));
}

// What the other sources hold: the class, subclass and species features and
// their picks, and the active feats. Never the stored PDF proficiencies, and
// never the background's own choice picks (W1).
function heldByOthers(draft: CharacterDraft, catalog: CharacterCatalog, labels: ProficiencyLabelsDTO | null): Held {
  const held = emptyHeld();
  const picks = draft.picks ?? [];
  for (const source of choiceSources(draft, catalog)) {
    if (source.tab === TAB) continue;
    for (const feature of activeFeatures(source, picks)) addFixed(feature, source.firstClass, held);
  }
  for (const choice of openChoices(draft, catalog)) {
    if (choice.source.tab !== TAB) addPicks(choice.feature, choice.allowed, picks, held, labels);
  }
  for (const entry of activeFeats(draft, catalog)) {
    const feat = entry == null || entry.featId == null ? undefined : (catalog.feats ?? []).find((f) => f.id === entry.featId);
    if (!feat) continue;
    for (const feature of grantedFeatures(feat, entry)) addFixed(feature, true, held);
    for (const selection of featSelections(feat, entry)) addPicks(selection, picksNeeded(selection), entry.picks ?? [], held, labels);
  }
  return held;
}

// The fixed grants of the background's parts: never a choice or its options.
function fixedGrants(background: CatalogBackground): Held {
  const held = emptyHeld();
  for (const feature of background.features ?? []) {
    if (feature.kind === "GRANTED") addFixed(feature, false, held);
  }
  return held;
}

function duplicatesOf(others: Held, fixed: Held): { skillIds: number[]; tools: string[] } {
  return {
    skillIds: [...fixed.skills].filter((id) => others.skills.has(id)),
    tools: [...fixed.tools].filter((tool) => others.tools.has(tool)),
  };
}

// P5: the skills and tools a fixed grant of the draft's background shares with
// another app source. Empty without a known background.
export function backgroundDuplicates(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  labels: ProficiencyLabelsDTO | null = null,
): { skillIds: number[]; tools: string[] } {
  const background = backgroundOf(draft, catalog);
  if (background === null) return { skillIds: [], tools: [] };
  return duplicatesOf(heldByOthers(draft, catalog, labels), fixedGrants(background));
}

// ---- replacements ----------------------------------------------------------

const isSkillRow = (row: BackgroundReplacement | null) => row != null
  && row.replacedSkillId != null && row.replacementSkillId != null && row.replacedTool == null && row.replacementTool == null;

const isToolRow = (row: BackgroundReplacement | null) => row != null
  && row.replacedTool != null && row.replacementTool != null && row.replacedSkillId == null && row.replacementSkillId == null;

// One message per row, the first failing rule, or null (BackgroundDraftRules.problems).
// A duplicate gives one replacement, so naming it again is no duplicate any
// more. The replacement must be a standard skill; the replaced skill may also
// be a non-standard skill the background grants. Without the labels a tool
// constant is left to the server.
function replacementProblems(
  rows: BackgroundReplacement[],
  background: CatalogBackground,
  others: Held,
  catalog: CharacterCatalog,
  labels: ProficiencyLabelsDTO | null,
): (string | null)[] {
  const fixed = fixedGrants(background);
  const duplicates = duplicatesOf(others, fixed);
  const standardSkills = new Set((catalog.skills ?? []).map((skill) => skill.id));
  const taken: Held = { skills: new Set([...others.skills, ...fixed.skills]), tools: new Set([...others.tools, ...fixed.tools]) };
  const openSkills = new Set(duplicates.skillIds);
  const openTools = new Set(duplicates.tools);
  const knownTool = (tool: string) => labels === null || isProficiency("TOOL", tool, labels);

  return rows.map((row) => {
    if (isSkillRow(row)) {
      const replaced = row.replacedSkillId as number;
      const replacement = row.replacementSkillId as number;
      const known = standardSkills.has(replacement) && (standardSkills.has(replaced) || duplicates.skillIds.includes(replaced));
      if (!known) return UNKNOWN_PROFICIENCY;
      if (!openSkills.delete(replaced)) return NOT_A_DUPLICATE;
      if (taken.skills.has(replacement)) return ALREADY_HELD;
      taken.skills.add(replacement);
      return null;
    }
    if (isToolRow(row)) {
      const replaced = row.replacedTool as string;
      const replacement = row.replacementTool as string;
      if (!knownTool(replaced) || !knownTool(replacement)) return UNKNOWN_PROFICIENCY;
      if (!openTools.delete(replaced)) return NOT_A_DUPLICATE;
      if (taken.tools.has(replacement)) return ALREADY_HELD;
      taken.tools.add(replacement);
      return null;
    }
    return UNKNOWN_PROFICIENCY;
  });
}

// ---- equipment (P3) --------------------------------------------------------

// The Finish that grants items: the background changes, on a character that
// was not imported (owner ruling: imported characters get no items).
function grantsItems(backgroundId: number, originalBackgroundId: number | null, imported: boolean): boolean {
  return !imported && backgroundId !== originalBackgroundId;
}

// One entry per row, in row order; null = none chosen, which never blocks.
function equipmentProblems(draft: BackgroundDraft, background: CatalogBackground): DraftFieldError[] {
  const rows = background.equipment ?? [];
  const itemIds = draft.equipmentItemIds ?? [];
  if (itemIds.length !== rows.length) {
    return [{ tab: TAB, field: "background.equipment", message: NOT_ALLOWED_ITEM }];
  }
  const errors: DraftFieldError[] = [];
  rows.forEach((row, i) => {
    const itemId = itemIds[i];
    if (itemId != null && !row.items.some((item) => item.id === itemId)) {
      errors.push({ tab: TAB, field: `background.equipment[${i}]`, message: NOT_ALLOWED_ITEM });
    }
  });
  return errors;
}

// ---- validation ------------------------------------------------------------

// The server's background validation, in its order: the id, the equipment
// (only when items are granted), then the replacements. Nothing is read
// without a background or with backgroundId null. sourcesValid: no CLASS or
// SPECIES error; the replacements wait for it, as on the server.
// originalBackgroundId: the stored character's linked background (null when
// creating). labels: the proficiency constants a replacement tool is checked
// against, when they are loaded.
export function backgroundErrors(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  originalBackgroundId: number | null,
  imported: boolean,
  sourcesValid = true,
  labels: ProficiencyLabelsDTO | null = null,
): DraftFieldError[] {
  const chosen = draft.background;
  if (chosen == null || chosen.backgroundId == null) return [];
  const background = backgroundOf(draft, catalog);
  if (background === null) {
    return [{ tab: TAB, field: "background.backgroundId", message: UNKNOWN_BACKGROUND }];
  }
  const errors: DraftFieldError[] = [];
  if (grantsItems(background.id, originalBackgroundId, imported)) {
    errors.push(...equipmentProblems(chosen, background));
  }
  const rows = replacementsOf(chosen);
  if (sourcesValid && rows.length > 0) {
    replacementProblems(rows, background, heldByOthers(draft, catalog, labels), catalog, labels).forEach((message, i) => {
      if (message !== null) errors.push({ tab: TAB, field: `background.replacements[${i}]`, message });
    });
  }
  return errors;
}

// ---- trimming --------------------------------------------------------------

function skillName(catalog: CharacterCatalog, id: number | null): string {
  return (catalog.skills ?? []).find((skill) => skill.id === id)?.name ?? "a skill";
}

function toolName(labels: ProficiencyLabelsDTO | null, tool: string): string {
  return proficiencyLabelsFor(labels, "TOOL")?.[tool] ?? tool;
}

function nameOf(
  catalog: CharacterCatalog,
  labels: ProficiencyLabelsDTO | null,
  skillId: number | null,
  tool: string | null,
): string {
  return tool != null ? toolName(labels, tool) : skillName(catalog, skillId);
}

// A row's equipment entry after a trim: an entry that is none or still an item
// of its row stays; any other becomes the row's only item, or none for a choice.
function trimmedEquipment(list: (number | null)[], background: CatalogBackground): (number | null)[] {
  return (background.equipment ?? []).map((row, i) => {
    const entry = list[i];
    if (entry === undefined) return defaultItem(row.items);
    return entry === null || row.items.some((item) => item.id === entry) ? entry : defaultItem(row.items);
  });
}

function defaultItem(items: { id: number }[]): number | null {
  return items.length === 1 ? items[0].id : null;
}

// P4: a replacement whose duplicate has gone (or that no longer holds) is
// dropped, with a notice naming it; the equipment list is brought to one entry
// per row (an empty one, as the editor data carries it, silently). Returns the
// same draft when nothing changes.
export function trimBackground(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  labels: ProficiencyLabelsDTO | null = null,
): { draft: CharacterDraft; notices: string[] } {
  const chosen = draft.background;
  const background = backgroundOf(draft, catalog);
  if (chosen == null || background === null) return { draft, notices: [] };

  const notices: string[] = [];
  const rows = replacementsOf(chosen);
  let replacements = rows;
  // As on the server, the replacements are read only while the classes and the
  // species are valid: a half-filled form keeps them.
  if (rows.length > 0 && classesAndSpeciesValid(draft, catalog)) {
    const messages = replacementProblems(rows, background, heldByOthers(draft, catalog, labels), catalog, labels);
    replacements = rows.filter((_, i) => messages[i] === null);
    rows.forEach((row, i) => {
      const message = messages[i];
      if (message === null) return;
      const replaced = nameOf(catalog, labels, row?.replacedSkillId ?? null, row?.replacedTool ?? null);
      const replacement = nameOf(catalog, labels, row?.replacementSkillId ?? null, row?.replacementTool ?? null);
      const reason = message === NOT_A_DUPLICATE ? `${replaced} is no longer a duplicate`
        : message === ALREADY_HELD ? `you already have ${replacement}`
        : "it is no longer valid";
      notices.push(`Removed the replacement of ${replaced} by ${replacement}: ${reason}.`);
    });
  }

  const list = chosen.equipmentItemIds ?? [];
  const equipment = trimmedEquipment(list, background);
  const equipmentChanged = equipment.length !== list.length || equipment.some((entry, i) => entry !== list[i]);
  if (equipmentChanged && list.length > 0) {
    notices.push(`Reset the equipment choices of ${background.name}: its equipment changed.`);
  }

  if (replacements.length === rows.length && !equipmentChanged) return { draft, notices };
  return {
    draft: { ...draft, background: { ...chosen, replacements, equipmentItemIds: equipment } },
    notices,
  };
}

// ---- unfinished items (never an error) -------------------------------------

// A duplicate nobody replaced yet, and (on a change, native characters) every
// equipment choice row with no item chosen.
export function unfinishedBackgroundItems(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  originalBackgroundId: number | null,
  imported = false,
  labels: ProficiencyLabelsDTO | null = null,
): UnfinishedItem[] {
  const chosen = draft.background;
  const background = backgroundOf(draft, catalog);
  if (chosen == null || background === null) return [];
  const items: UnfinishedItem[] = [];

  const rows = replacementsOf(chosen);
  const duplicates = backgroundDuplicates(draft, catalog, labels);
  const replacedSkills = new Set(rows.map((row) => row?.replacedSkillId));
  const replacedTools = new Set(rows.map((row) => row?.replacedTool));
  for (const id of duplicates.skillIds) {
    if (!replacedSkills.has(id)) {
      items.push({ tab: TAB, text: `${background.name}: replace ${skillName(catalog, id)}, which you already have` });
    }
  }
  for (const tool of duplicates.tools) {
    if (!replacedTools.has(tool)) {
      items.push({ tab: TAB, text: `${background.name}: replace ${toolName(labels, tool)}, which you already have` });
    }
  }

  if (grantsItems(background.id, originalBackgroundId, imported)) {
    const list = chosen.equipmentItemIds ?? [];
    (background.equipment ?? []).forEach((row, i) => {
      if (row.items.length > 1 && (list[i] ?? null) === null) {
        items.push({ tab: TAB, text: `${background.name}: ${row.label ?? row.items.map((item) => item.name).join(" or ")} (0/1)` });
      }
    });
  }
  return items;
}

// ---- switching -------------------------------------------------------------

function featureIds(features: FeatureDTO[] | undefined, ids: Set<number>) {
  for (const feature of features ?? []) {
    ids.add(feature.id);
    featureIds(feature.options, ids);
  }
}

// Picks the background (null = none). The new one starts with its fixed
// equipment rows filled and its choice rows unchosen, and no replacements;
// the old background's picks go with it. Picking the current one changes
// nothing.
export function setBackground(draft: CharacterDraft, catalog: CharacterCatalog, id: number | null): CharacterDraft {
  if ((draft.background?.backgroundId ?? null) === id) return draft;
  const old = backgroundOf(draft, catalog);
  let picks = draft.picks;
  if (old !== null) {
    const ids = new Set<number>();
    featureIds(old.features, ids);
    picks = (picks ?? []).filter((pick) => !ids.has(pick.featureId));
  }
  if (id === null) return { ...draft, picks, background: null };
  const next = (catalog.backgrounds ?? []).find((background) => background.id === id);
  return {
    ...draft,
    picks,
    background: {
      backgroundId: id,
      replacements: [],
      equipmentItemIds: (next?.equipment ?? []).map((row) => defaultItem(row.items)),
    },
  };
}
