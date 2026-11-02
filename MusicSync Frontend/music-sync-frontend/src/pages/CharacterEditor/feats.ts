import { proficiencyLabelsFor } from "@/pages/DmSpace/effectUtils";
import type {
  CatalogFeat,
  CatalogSpell,
  CharacterCatalog,
  CharacterDraft,
  DraftFieldError,
  DraftTab,
  EditorFeat,
  FeatDraft,
  ImportAdjustmentRow,
  PickDraft,
  StoredProficiencies,
} from "@/types/CharacterEditorTypes";
import type { Ability, ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import type { FeatureDTO } from "@/types/ClassesTypes";
import type { FeatPrerequisiteDTO, ProficiencyCategory } from "@/types/FeatsTypes";
import {
  ABILITY_NAMES,
  activeFeatures,
  allowedPicks,
  choiceSources,
  countText,
  currentType,
  firstPicks,
  isPickedSpellcastingSelection,
  openChoices,
  optionsOf,
  pickCount,
  pickOf,
  pickProblem,
  proficientSkillIds,
  removedText,
  requiresProficiency,
  selectionIds,
  topFeature,
  trimPicks,
  UNAVAILABLE,
  type OpenChoice,
  type ScoreIncrease,
  type SpellIndex,
} from "./picks";
import { replacementToolValues, trimBackground } from "./backgrounds";
import { draftSpellBlocks, trimClassSpells, type SpellContext } from "./classSpells";
import { derivedScores } from "./scorePreview";
import { spellsById } from "./spells";

// Character creation B2b: the feat rules of a draft. Mirrors the server's
// CharacterChoices.activeFeats, FeatFeatures (draft side), FeatPrerequisites
// (derived state) and CharacterFeatValidator: same function order, same
// messages. The catalogue stands in for the server's lookups; the context
// for what the server reads from the stored character.

// What the rules need from the stored character (empty when creating).
// adjustments: the import adjustments, which count in the derived scores.
// unlinkedClassLevels and manualScoreBonuses: the class levels and the
// player's own score rows the draft does not carry.
export interface FeatContext {
  imported: boolean;
  storedFeats: EditorFeat[];
  storedProficiencies: StoredProficiencies;
  importedSpellcasting: boolean;
  adjustments: ImportAdjustmentRow[];
  unlinkedClassLevels: number;
  manualScoreBonuses: Partial<Record<Ability, number>>;
}

const UNKNOWN_FEAT = "Unknown feat.";
const CHOICE_TAKEN = "This choice already has a feat.";
const ONLY_ONCE = "This feat can only be taken once.";
const NOT_ATTACHED = "Attach this feat to a choice.";
const PREREQUISITES_UNMET = "You don't meet this feat's prerequisites.";

// ---- choices and active feats (CharacterChoices) ---------------------------

// B2b F2: the open choices of type FEAT, in open-choice order.
export function openFeatChoices(draft: CharacterDraft, catalog: CharacterCatalog): OpenChoice[] {
  return openChoices(draft, catalog).filter((choice) => currentType(choice.feature) === "FEAT");
}

// The open FEAT choices no entry of the draft fills.
export function emptyFeatChoices(draft: CharacterDraft, catalog: CharacterCatalog): OpenChoice[] {
  const used = new Set((draft.feats ?? []).map((entry) => entry?.choiceFeatureId));
  return openFeatChoices(draft, catalog).filter((choice) => !used.has(choice.feature.id));
}

// F4: the entries that count -- every unattached entry, and every entry whose
// FEAT choice is open. Without attached entries the list itself.
export function activeFeats(draft: CharacterDraft, catalog: CharacterCatalog): FeatDraft[] {
  const feats = (draft.feats ?? []).filter((entry) => entry != null);
  if (!feats.some((entry) => entry.choiceFeatureId != null)) return draft.feats ?? [];
  const open = new Set(openFeatChoices(draft, catalog).map((choice) => choice.feature.id));
  return feats.filter((entry) => entry.choiceFeatureId == null || open.has(entry.choiceFeatureId));
}

// B2b (CharacterChoices.grantsSkillProficiency): a PROFICIENCY choice with a
// SKILL category (either of two) whose picks grant the proficiency itself;
// not an Expertise choice that requires proficiency.
export function grantsSkillProficiency(selection: FeatureDTO): boolean {
  return currentType(selection) === "PROFICIENCY"
    && (selection.proficiencyCategory === "SKILL" || selection.secondProficiencyCategory === "SKILL")
    && !requiresProficiency(selection);
}

// B2b (CharacterFeatValidator.skillPicks): the skills the draft's active
// feats pick in choices that grant the proficiency. They count for an
// Expertise choice like the baseline.
export function featSkillPickIds(draft: CharacterDraft, catalog: CharacterCatalog): number[] {
  const ids: number[] = [];
  for (const entry of activeFeats(draft, catalog)) {
    const feat = entry == null ? undefined : catalogFeat(catalog, entry.featId);
    if (!feat) continue;
    for (const selection of featSelections(feat, entry)) {
      if (grantsSkillProficiency(selection)) ids.push(...pickOf(entry.picks ?? [], selection.id).skillIds);
    }
  }
  return ids;
}

// ---- a feat's parts (FeatFeatures) -----------------------------------------

// D8: the one pick-count row's picks; 0 for anything that isn't a Selection.
export function picksNeeded(selection: FeatureDTO): number {
  return selection.pickCounts?.[0]?.picks ?? 0;
}

// D14: a spellcasting-ability Selection.
function isSpellcastingSelection(feature: FeatureDTO): boolean {
  return feature.kind === "CHOICE" && feature.selectionType === "ABILITY" && feature.abilityPurpose === "SPELLCASTING";
}

// B2b P7 / B3a P6 (FeatFeatures.draftPickable): what a draft picks on a
// feat -- options, "+1" abilities, proficiencies, spells and a spellcasting
// ability with several allowed abilities; never the one-ability
// spellcasting pick.
export function isFeatPickable(feature: FeatureDTO): boolean {
  const type = currentType(feature);
  if (type === "ABILITY") return feature.abilityPurpose === "SCORE_INCREASE" || isPickedSpellcastingSelection(feature);
  return type === "OPTIONS" || type === "PROFICIENCY" || type === "SPELLS";
}

// draftSelections: the feat's own Selections, each followed by those under
// its picked options (the first picksNeeded distinct ones, in pick order),
// depth first.
export function featSelections(feat: CatalogFeat, entry: FeatDraft): FeatureDTO[] {
  return selectionsOf(feat, entry.picks ?? []);
}

function selectionsOf(feat: CatalogFeat, picks: PickDraft[]): FeatureDTO[] {
  const result: FeatureDTO[] = [];
  for (const part of feat.features ?? []) {
    if (part.kind === "CHOICE") collectDraft(part, picks, result);
  }
  return result;
}

function collectDraft(selection: FeatureDTO, picks: PickDraft[], result: FeatureDTO[]) {
  result.push(selection);
  const optionIds = pickOf(picks, selection.id).optionIds;
  if (optionIds.length === 0) return;
  const own = new Map(optionsOf(selection).map((option) => [option.id, option]));
  const picked = [...new Set(optionIds)]
    .map((id) => own.get(id))
    .filter((option): option is FeatureDTO => option !== undefined)
    .slice(0, picksNeeded(selection));
  for (const option of picked) {
    for (const nested of option.options ?? []) {
      if (nested.kind === "CHOICE") collectDraft(nested, picks, result);
    }
  }
}

// D18: the feat's GRANTED parts plus every picked option of a Selection, in
// tree order.
export function grantedFeatures(feat: CatalogFeat, entry: FeatDraft): FeatureDTO[] {
  const picked = new Set((entry.picks ?? []).flatMap((pick) => pick?.optionIds ?? []));
  const result: FeatureDTO[] = [];
  for (const part of feat.features ?? []) {
    if (part.kind === "GRANTED") result.push(part);
    else if (part.kind === "CHOICE") collectPickedOptions(part, picked, result);
  }
  return result;
}

function collectPickedOptions(selection: FeatureDTO, picked: Set<number>, result: FeatureDTO[]) {
  for (const option of optionsOf(selection)) {
    if (!picked.has(option.id)) continue;
    result.push(option);
    for (const nested of option.options ?? []) {
      if (nested.kind === "CHOICE") collectPickedOptions(nested, picked, result);
    }
  }
}

// ---- prerequisites (FeatPrerequisites, F6) ---------------------------------

const ABILITY_ORDER: Ability[] = ["STR", "DEX", "CON", "INT", "WIS", "CHA"];

type ProficiencySets = Record<"ARMOR" | "WEAPON" | "TOOL", Set<string>>;

interface PrerequisiteState {
  totalLevel: number;
  scores: Record<Ability, number | null>;
  proficiencies: ProficiencySets;
  spellcasting: boolean;
  otherFeatIds: Set<number>;
}

// F6: the texts of the feat's prerequisites the draft's character doesn't
// meet, in list order. The character is taken without `entry`'s own effects
// (null: the feat is not taken yet); the other feats are the other active
// entries. TEXT is never checked.
export function unmetPrerequisites(
  feat: CatalogFeat,
  entry: FeatDraft | null,
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  context: FeatContext,
  labels?: ProficiencyLabelsDTO | null,
): string[] {
  const prerequisites = feat.prerequisites ?? [];
  if (prerequisites.length === 0) return [];
  const state = derivedState(entry, draft, catalog, context);
  return prerequisites.filter((p) => !met(state, p)).map((p) => describe(p, labels ?? null));
}

function derivedState(
  entry: FeatDraft | null,
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  context: FeatContext,
): PrerequisiteState {
  const without: CharacterDraft = { ...draft, feats: (draft.feats ?? []).filter((other) => other !== entry) };
  const others = activeFeats(without, catalog);
  return {
    totalLevel: totalLevel(draft, context),
    // The player's own rows count outside the cap, as on the derived score.
    scores: derivedScores(without, catalog, context),
    proficiencies: proficiencies(without, catalog, context, others),
    spellcasting: hasSpellcasting(draft, catalog, context, others),
    otherFeatIds: new Set(others.map((other) => other.featId).filter((id): id is number => id != null)),
  };
}

// A11: every class entry's level, linked (the draft's) or not, and at least 1.
function totalLevel(draft: CharacterDraft, context: FeatContext): number {
  let sum = context.unlinkedClassLevels ?? 0;
  for (const entry of draft.classes ?? []) {
    if (entry != null && typeof entry.level === "number" && Number.isFinite(entry.level)) sum += entry.level;
  }
  return Math.max(1, sum);
}

function met(state: PrerequisiteState, p: FeatPrerequisiteDTO): boolean {
  switch (p.type) {
    case "MIN_LEVEL":
      return p.value != null && state.totalLevel >= p.value;
    case "MIN_ABILITY":
      return p.value != null && (p.abilities ?? []).some((ability) => {
        const score = state.scores[ability];
        return score != null && score >= (p.value ?? 0);
      });
    case "SPELLCASTING":
      return state.spellcasting;
    case "PROFICIENCY":
      return hasProficiency(state, p.proficiencyCategory, p.proficiencyValue);
    case "FEAT":
      return p.requiredFeatId != null && state.otherFeatIds.has(p.requiredFeatId);
    case "TEXT":
      return true;
  }
}

// The stored sets, the PROFICIENCY grants of the sources' active features
// (firstClassOnly respected), the value picks of the open choices, and the
// grants and value picks of the other active feats, and the tools the draft's
// background replacements give.
function proficiencies(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  context: FeatContext,
  others: FeatDraft[],
): ProficiencySets {
  const stored = context.storedProficiencies;
  const sets: ProficiencySets = {
    ARMOR: new Set(stored?.armor ?? []),
    WEAPON: new Set(stored?.weapons ?? []),
    TOOL: new Set(stored?.tools ?? []),
  };
  const picks = draft.picks ?? [];
  for (const source of choiceSources(draft, catalog)) {
    for (const feature of activeFeatures(source, picks)) addGrants(feature, source.firstClass, sets);
  }
  for (const choice of openChoices(draft, catalog)) addValuePicks(choice.feature, picks, sets);
  // C2 P4: a replacement tool counts while the background is linked.
  replacementToolValues(draft, catalog).forEach((tool) => sets.TOOL.add(tool));
  for (const other of others) {
    const feat = catalogFeat(catalog, other.featId);
    if (!feat) continue;
    for (const feature of grantedFeatures(feat, other)) addGrants(feature, true, sets);
    for (const selection of featSelections(feat, other)) addValuePicks(selection, other.picks ?? [], sets);
  }
  return sets;
}

function addGrants(feature: FeatureDTO, firstClass: boolean, sets: ProficiencySets) {
  for (const passive of feature.passives ?? []) {
    for (const effect of passive.effects ?? []) {
      if (effect.effectType !== "PROFICIENCY" || effect.value == null || (effect.firstClassOnly && !firstClass)) continue;
      setOf(sets, effect.category)?.add(effect.value);
    }
  }
}

// The values picked on a PROFICIENCY choice count for its category (or
// either of its two).
function addValuePicks(selection: FeatureDTO, picks: PickDraft[], sets: ProficiencySets) {
  if (currentType(selection) !== "PROFICIENCY") return;
  const values = pickOf(picks, selection.id).values;
  for (const category of [selection.proficiencyCategory, selection.secondProficiencyCategory]) {
    const set = setOf(sets, category ?? null);
    if (set) values.forEach((value) => set.add(value));
  }
}

function setOf(sets: ProficiencySets, category: ProficiencyCategory | null): Set<string> | undefined {
  return category === "ARMOR" || category === "WEAPON" || category === "TOOL" ? sets[category] : undefined;
}

// A11 / P3: imported spellcasting rows, a class or subclass of the draft
// that casts, a species with spellcasting abilities, or another active feat
// with an active spellcasting-ability Selection.
function hasSpellcasting(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  context: FeatContext,
  others: FeatDraft[],
): boolean {
  const classCaster = (draft.classes ?? []).some((entry) => {
    const cls = entry == null ? undefined : catalog.classes.find((c) => c.id === entry.classId);
    const subclass = entry?.subclassId == null ? undefined : cls?.subclasses.find((s) => s.id === entry.subclassId);
    return cls?.spellcaster === true || subclass?.spellcaster === true;
  });
  const species = draft.speciesId == null ? undefined : catalog.species.find((s) => s.id === draft.speciesId);
  const featCaster = others.some((other) => {
    const feat = catalogFeat(catalog, other.featId);
    return feat !== undefined && featSelections(feat, other).some(isSpellcastingSelection);
  });
  return context.importedSpellcasting === true || classCaster || species?.spellcaster === true || featCaster;
}

function hasProficiency(state: PrerequisiteState, category: ProficiencyCategory | null, value: string | null): boolean {
  const set = setOf(state.proficiencies, category);
  return set !== undefined && value != null && set.has(value);
}

// A11: the server's describe -- "STR or DEX 13+", "spellcasting",
// "proficiency with Medium Armor", "level 4+", "feat 'Alert'", or the text.
function describe(p: FeatPrerequisiteDTO, labels: ProficiencyLabelsDTO | null): string {
  switch (p.type) {
    case "MIN_LEVEL":
      return `level ${p.value}+`;
    case "MIN_ABILITY":
      return `${ABILITY_ORDER.filter((a) => (p.abilities ?? []).includes(a)).join(" or ")} ${p.value}+`;
    case "SPELLCASTING":
      return "spellcasting";
    case "PROFICIENCY":
      return `proficiency with ${proficiencyLabel(p.proficiencyCategory, p.proficiencyValue, labels)}`;
    case "FEAT":
      return `feat '${p.requiredFeatName ?? "?"}'`;
    case "TEXT":
      return p.text ?? "";
  }
}

function proficiencyLabel(category: ProficiencyCategory | null, value: string | null, labels: ProficiencyLabelsDTO | null): string {
  const known = category == null ? undefined : proficiencyLabelsFor(labels, category);
  return (value != null ? known?.[value] : undefined) ?? value ?? "";
}

// ---- validation (CharacterFeatValidator) -----------------------------------

// No stored row, or the stored row of that id holds another feat.
export function isNewFeat(entry: FeatDraft, context: FeatContext): boolean {
  if (entry.id == null) return true;
  const row = (context.storedFeats ?? []).find((stored) => stored.id === entry.id);
  return !row || row.featId !== entry.featId;
}

// The entry's catalogue feat (null for a kept PDF row without one, P10) and
// whether the entry is a stored row that keeps its feat.
interface Known {
  feat: CatalogFeat | null;
  kept: boolean;
}

// The structural rules of the draft's feats, one error per entry (the first
// failing rule, then the prerequisites of a new feat), then one per choice of
// the entry's own picks. labels: the proficiency constants a value pick is
// checked against, when they are loaded. proficientBaseline (P3): as for
// the character's picks; an Expertise choice of a feat sees the same
// proficient skills as one of a class. spells (B3a): the member spell list
// a spell pick is checked against, when it is loaded.
export function validateFeats(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  context: FeatContext,
  labels?: ProficiencyLabelsDTO | null,
  proficientBaseline?: number[],
  spells?: CatalogSpell[] | null,
): DraftFieldError[] {
  const errors: DraftFieldError[] = [];
  const feats = draft.feats ?? [];
  if (feats.length === 0) return errors;
  const knownSpells = spellsById(spells);
  const openIds = new Set(openFeatChoices(draft, catalog).map((choice) => choice.feature.id));
  const storedRows = new Map((context.storedFeats ?? []).map((row) => [row.id, row]));
  const nativeCharacter = !context.imported;

  const resolved = feats.map((entry) => known(entry, catalog, storedRows));
  // A new feat clashes with every kept row of the same feat, wherever it
  // stands in the list, and with earlier new entries.
  const keptFeats = new Set<number>();
  resolved.forEach((k) => {
    if (k?.kept && k.feat) keptFeats.add(k.feat.id);
  });
  const usedChoices = new Set<number>();
  const newFeats = new Set<number>();
  const standardSkills = new Set((catalog.skills ?? []).map((skill) => skill.id));
  // Asked only by an Expertise choice that requires proficiency.
  const proficient = () => proficientSkillIds(draft, catalog, proficientBaseline ?? []);
  feats.forEach((entry, i) => {
    const field = `feats[${i}]`;
    const k = resolved[i];
    if (k === null) {
      errors.push({ tab: "FEATS", field, message: UNKNOWN_FEAT });
      return;
    }
    const feat = k.feat;
    const choiceId = entry.choiceFeatureId;
    let message: string | null = null;
    if (choiceId != null && !openIds.has(choiceId)) {
      message = UNAVAILABLE;
    } else if (choiceId != null && usedChoices.has(choiceId)) {
      message = CHOICE_TAKEN;
    } else if (feat && !k.kept && !feat.repeatable && (keptFeats.has(feat.id) || newFeats.has(feat.id))) {
      // Only a feat new in this save: two kept PDF rows of one feat stay saveable.
      message = ONLY_ONCE;
    } else if (choiceId == null && nativeCharacter) {
      message = NOT_ATTACHED;
    } else if (feat && isNewFeat(entry, context)
      && unmetPrerequisites(feat, entry, draft, catalog, context, labels).length > 0) {
      // P1: the server checks this once the draft is applied.
      message = PREREQUISITES_UNMET;
    }
    if (choiceId != null) usedChoices.add(choiceId);
    if (feat && !k.kept) newFeats.add(feat.id);
    if (message !== null) {
      errors.push({ tab: "FEATS", field, message });
      return;
    }

    const own = entry.picks ?? [];
    const active = new Map<number, FeatureDTO>();
    if (feat) {
      for (const selection of featSelections(feat, entry)) {
        if (!active.has(selection.id)) active.set(selection.id, selection);
      }
    }
    for (const selectionId of selectionIds(own)) {
      const picked = pickOf(own, selectionId);
      if (pickCount(picked) === 0) continue; // P7 of B1
      const selection = active.get(selectionId);
      const problem = !selection || !isFeatPickable(selection)
        ? UNAVAILABLE
        : pickProblem(selection, picksNeeded(selection), picked, standardSkills, labels ?? null, proficient,
          knownSpells);
      if (problem !== null) errors.push({ tab: "FEATS", field: `${field}.picks[${selectionId}]`, message: problem });
    }
  });
  return errors;
}

// Rule 1: a row id names a stored row; a stored row without a catalogue feat
// can only be kept as it is, without featId (P10); a featId names a feat of
// the catalogue. null: "Unknown feat.".
function known(entry: FeatDraft | null, catalog: CharacterCatalog, storedRows: Map<number, EditorFeat>): Known | null {
  if (entry == null) return null;
  let row: EditorFeat | undefined;
  if (entry.id != null) {
    row = storedRows.get(entry.id);
    if (!row) return null;
  }
  const unlinkedRow = row !== undefined && row.featId == null;
  if (entry.featId == null || unlinkedRow) {
    return entry.featId == null && unlinkedRow ? { feat: null, kept: true } : null;
  }
  const kept = row !== undefined && entry.featId === row.featId;
  const feat = catalogFeat(catalog, entry.featId);
  return feat ? { feat, kept } : null;
}

function catalogFeat(catalog: CharacterCatalog, featId: number | null): CatalogFeat | undefined {
  return featId == null ? undefined : (catalog.feats ?? []).find((feat) => feat.id === featId);
}

// ---- trimming, unfinished items, increases, origin -------------------------

// The catalogue feat's name, else the stored row's (an unlinked PDF feat).
function featName(entry: FeatDraft, catalog: CharacterCatalog, context: FeatContext): string {
  return catalogFeat(catalog, entry.featId)?.name
    ?? (context.storedFeats ?? []).find((row) => row.id === entry.id)?.featName
    ?? "A feat";
}

// F12: an entry whose choice is no longer an open FEAT choice is removed
// (native, or a new entry without a stored row) or detached (a stored row
// of an imported character); an entry's picks are trimmed as trimPicks
// trims the character's (spells: the member spell list, as for trimPicks),
// the feat's name leading the choice's. Returns the same list when there is
// nothing to change.
export function trimFeats(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  context: FeatContext,
  spells?: CatalogSpell[] | null,
): { feats: FeatDraft[]; notices: string[] } {
  const feats = draft.feats ?? [];
  const openIds = new Set(openFeatChoices(draft, catalog).map((choice) => choice.feature.id));
  const skillIds = new Set((catalog.skills ?? []).map((skill) => skill.id));
  const knownSpells = spellsById(spells);
  const notices: string[] = [];
  const result: FeatDraft[] = [];
  let changed = false;
  for (const entry of feats) {
    if (entry == null) {
      changed = true;
      continue;
    }
    const name = featName(entry, catalog, context);
    let next = entry;
    if (entry.choiceFeatureId != null && !openIds.has(entry.choiceFeatureId)) {
      changed = true;
      if (!context.imported || entry.id == null) {
        notices.push(`Removed ${name}: its choice is no longer available.`);
        continue;
      }
      next = { ...entry, choiceFeatureId: null };
      notices.push(`${name} is no longer attached to a choice.`);
    }
    const feat = catalogFeat(catalog, entry.featId);
    if (feat) {
      const picks = trimFeatPicks(feat, next.picks ?? [], skillIds, notices, knownSpells);
      if (picks !== next.picks) {
        next = { ...next, picks };
        changed = true;
      }
    }
    result.push(next);
  }
  return { feats: changed ? result : feats, notices };
}

// trimPicks for one feat's picks: the picks of a choice that is not active
// (or not picked in the draft, P7), those no longer allowed, and the surplus
// go. Repeated until nothing changes; the same array when nothing goes.
function trimFeatPicks(
  feat: CatalogFeat,
  picks: PickDraft[],
  skillIds: Set<number>,
  notices: string[],
  spells: SpellIndex,
): PickDraft[] {
  let current = picks;
  for (;;) {
    const active = new Map<number, FeatureDTO>();
    for (const selection of selectionsOf(feat, current)) {
      if (!active.has(selection.id)) active.set(selection.id, selection);
    }
    const next: PickDraft[] = [];
    let changed = false;
    for (const featureId of selectionIds(current)) {
      const entry = pickOf(current, featureId);
      const selection = active.get(featureId);
      if (!selection || !isFeatPickable(selection)) {
        changed = true;
        if (pickCount(entry) > 0) {
          notices.push(`Removed the picks of ${feat.name} — ${partName(feat, featureId)}: the choice is no longer available.`);
        }
        continue;
      }
      const choiceName = `${feat.name} — ${selection.name}`;
      const allowed = allowedPicks(selection, entry, skillIds, spells);
      const disallowed = pickCount(entry) - pickCount(allowed);
      if (disallowed > 0) {
        notices.push(`Removed ${removedText(entry, allowed, spells)} from ${choiceName}: no longer allowed.`);
      }
      const needed = picksNeeded(selection);
      const kept = firstPicks(allowed, needed);
      const surplus = pickCount(allowed) - pickCount(kept);
      if (surplus > 0) notices.push(`Removed ${countText(surplus)} from ${choiceName}: the level allows ${needed}.`);
      changed ||= disallowed > 0 || surplus > 0;
      if (pickCount(kept) > 0) next.push(kept);
    }
    if (!changed && next.length === current.length) return current;
    current = next;
  }
}

// The name of a part anywhere in the feat's tree.
function partName(feat: CatalogFeat, id: number): string {
  const find = (features: FeatureDTO[] | undefined): string | undefined => {
    for (const feature of features ?? []) {
      if (feature.id === id) return feature.name;
      const nested = find(feature.options);
      if (nested !== undefined) return nested;
    }
    return undefined;
  };
  return find(feat.features) ?? "a choice";
}

// trimPicks, then trimFeats on the trimmed picks. A feat's picks never touch
// the character's picks, so this one pass is the fixpoint of both. B3b: then
// the classes' chosen spells (trimClassSpells) against the lists and castable
// levels of the trimmed draft -- never against its numbers -- when the spell
// context is given; without it every chosen spell would count as new, so
// nothing is trimmed. Returns the same draft when nothing changes.
export function trimDraft(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  context: FeatContext,
  spells?: CatalogSpell[] | null,
  spellContext?: SpellContext,
  labels?: ProficiencyLabelsDTO | null,
): { draft: CharacterDraft; notices: string[] } {
  const picks = trimPicks(draft, catalog, spells);
  const withPicks = picks.picks === draft.picks ? draft : { ...draft, picks: picks.picks };
  const feats = trimFeats(withPicks, catalog, context, spells);
  const withFeats = feats.feats === withPicks.feats ? withPicks : { ...withPicks, feats: feats.feats };
  // C2 P4: the background's replacements read the final picks and feats.
  const background = trimBackground(withFeats, catalog, labels ?? null);
  const result = background.draft;
  const notices = [...picks.notices, ...feats.notices, ...background.notices];
  if (!spellContext) return { draft: result, notices };
  const blocks = draftSpellBlocks(result, catalog, spellContext, context);
  const chosen = trimClassSpells(result, blocks, spellsById(spells), spellContext.baseline, catalog);
  return { draft: chosen.draft, notices: [...notices, ...chosen.notices] };
}

// The feat items of the unfinished list (never an error): every empty open
// feat choice ("Fighter: Ability Score Improvement — Feat (0/1)"), every
// choice of a feat with picks left (B3a: its spell choices too), and every
// unmet prerequisite of a kept feat (a new feat's is an error instead).
export function unfinishedFeatItems(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  context: FeatContext,
  labels?: ProficiencyLabelsDTO | null,
): { tab: DraftTab; text: string }[] {
  const items: { tab: DraftTab; text: string }[] = [];
  for (const choice of emptyFeatChoices(draft, catalog)) {
    if (choice.allowed <= 0) continue;
    const top = topFeature(choice);
    const name = top.id === choice.feature.id ? choice.feature.name : `${top.name} — ${choice.feature.name}`;
    items.push({ tab: choice.source.tab, text: `${choice.source.label}: ${name} (0/${choice.allowed})` });
  }
  for (const entry of draft.feats ?? []) {
    const feat = entry == null ? undefined : catalogFeat(catalog, entry.featId);
    if (!feat) continue;
    for (const selection of featSelections(feat, entry)) {
      if (!isFeatPickable(selection)) continue;
      const needed = picksNeeded(selection);
      const picked = pickCount(pickOf(entry.picks ?? [], selection.id));
      if (picked < needed) items.push({ tab: "FEATS", text: `${feat.name}: ${selection.name} (${picked}/${needed})` });
    }
    if (!isNewFeat(entry, context)) {
      for (const text of unmetPrerequisites(feat, entry, draft, catalog, context, labels)) {
        items.push({ tab: "FEATS", text: `${feat.name}: prerequisite not met — ${text}` });
      }
    }
  }
  return items;
}

// B2a P7 on the draft: +1 per ability pick of an active "+1" Selection of an
// active feat, labelled by the feat. Surplus picks are ignored; an ability
// counts at most twice with allowRepeat, once without.
export function featScoreIncreases(draft: CharacterDraft, catalog: CharacterCatalog): ScoreIncrease[] {
  const result: ScoreIncrease[] = [];
  for (const entry of activeFeats(draft, catalog)) {
    const feat = catalogFeat(catalog, entry.featId);
    if (!feat) continue;
    for (const selection of featSelections(feat, entry)) {
      if (currentType(selection) !== "ABILITY" || selection.abilityPurpose !== "SCORE_INCREASE") continue;
      const most = selection.allowRepeat ? 2 : 1;
      const seen = new Map<Ability, number>();
      for (const ability of pickOf(entry.picks ?? [], selection.id).abilities.slice(0, picksNeeded(selection))) {
        if (!ABILITY_NAMES.has(ability)) continue;
        const count = (seen.get(ability) ?? 0) + 1;
        seen.set(ability, count);
        if (count <= most) result.push({ ability, amount: 1, label: feat.name });
      }
    }
  }
  return result;
}

// D18 on the draft: per active feat its name and what it amounts to (its
// GRANTED parts and picked options), for the passive effects of the preview.
export function activeFeatFeatures(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
): { label: string; features: FeatureDTO[] }[] {
  const result: { label: string; features: FeatureDTO[] }[] = [];
  for (const entry of activeFeats(draft, catalog)) {
    const feat = catalogFeat(catalog, entry?.featId ?? null);
    if (feat) result.push({ label: feat.name, features: grantedFeatures(feat, entry) });
  }
  return result;
}

// Where the entry comes from: "Fighter level 4" (the choice's top-level
// feature's level), "Variant Human", or, unattached, "from the PDF, not
// attached" for a stored row.
export function originOf(entry: FeatDraft, draft: CharacterDraft, catalog: CharacterCatalog): string {
  const choice = entry.choiceFeatureId == null
    ? undefined
    : openFeatChoices(draft, catalog).find((open) => open.feature.id === entry.choiceFeatureId);
  if (!choice) return entry.id != null ? "from the PDF, not attached" : "not attached";
  return choice.source.tab === "CLASS"
    ? `${choice.source.label} level ${topFeature(choice).level}`
    : choice.source.label;
}
