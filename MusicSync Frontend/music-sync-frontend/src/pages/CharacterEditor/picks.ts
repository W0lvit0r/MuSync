import { proficiencyLabelsFor } from "@/pages/DmSpace/effectUtils";
import type {
  CatalogSpell,
  CharacterCatalog,
  CharacterDraft,
  DraftFieldError,
  PickDraft,
} from "@/types/CharacterEditorTypes";
import type { Ability, ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import type { FeatureDTO, SelectionType } from "@/types/ClassesTypes";
import type { ProficiencyCategory } from "@/types/FeatsTypes";
import { backgroundOf, replacementSkillIds } from "./backgrounds";
import { featSkillPickIds } from "./feats";
import { spellFits, spellsById } from "./spells";

// Character creation B4/B12: which choices a draft has and how many picks
// each allows, and the pick rules of the spec's validation table. Mirrors the
// server's CharacterChoices (with ActiveFeatureResolver.activeFeatures and
// the pick part of scoreIncreases) and CharacterPickValidator: same function
// order, same messages. The catalogue stands in for the server's lookups,
// the member spell list (B3a) for its spell lookups.

// The member spell list by id; null while it is not loaded.
export type SpellIndex = Map<number, CatalogSpell> | null;

// One list of features choices can come from: a class entry's class, its
// subclass, or the species. levelBasis is the entry's level, or the total
// level for the species. B2b: the Feats tab builds one per feat for the pick
// blocks of the feat's own choices (tab FEATS).
export interface ChoiceSource {
  tab: "CLASS" | "SPECIES" | "FEATS" | "BACKGROUND";
  label: string;
  features: FeatureDTO[];
  levelBasis: number;
  firstClass: boolean;
}

export interface OpenChoice {
  feature: FeatureDTO;
  source: ChoiceSource;
  allowed: number;
}

// B4: the pick-count row for the highest level reached; 0 before the first row.
export function picksAt(feature: FeatureDTO, levelBasis: number): number {
  let picks = 0;
  for (const row of feature.pickCounts ?? []) {
    if (row.level <= levelBasis) picks = Math.max(picks, row.picks);
  }
  return picks;
}

export function scopeMatches(feature: FeatureDTO, source: ChoiceSource): boolean {
  const scope = feature.classScope;
  if (scope == null || scope === "ANY" || source.tab !== "CLASS") return true;
  return (scope === "FIRST_CLASS") === source.firstClass;
}

// A missing selectionType on a CHOICE means OPTIONS (feats D22).
export function currentType(feature: FeatureDTO): SelectionType {
  return feature.selectionType ?? "OPTIONS";
}

// B1: OPTIONS and PROFICIENCY. B2a D6: ABILITY choices that increase scores.
// B2b F2: FEAT choices (their pick is a feat entry, not a pick).
// B3a: SPELLS choices, and a spellcasting ability with several allowed
// abilities. An OPTIONS choice whose every option nests a choice nobody
// picks (a one-ability spellcasting choice) waits.
export function isPickable(feature: FeatureDTO): boolean {
  const type = currentType(feature);
  if (type === "PROFICIENCY") return true;
  if (type === "FEAT") return true;
  if (type === "SPELLS") return true;
  if (type === "ABILITY") return feature.abilityPurpose === "SCORE_INCREASE" || isPickedSpellcastingSelection(feature);
  if (type !== "OPTIONS") return false;
  const options = optionsOf(feature);
  return options.length === 0 || !options.every(nestsALaterChoice);
}

// B3a P6 (FeatFeatures.isPickedSpellcastingSelection): a spellcasting ability
// with several allowed abilities is the player's pick; with exactly one it is
// filled by the server.
export function isPickedSpellcastingSelection(feature: FeatureDTO): boolean {
  return feature.kind === "CHOICE" && feature.selectionType === "ABILITY"
    && feature.abilityPurpose === "SPELLCASTING" && (feature.abilities ?? []).length > 1;
}

function nestsALaterChoice(option: FeatureDTO): boolean {
  return (option.options ?? []).some((nested) => nested.kind === "CHOICE" && !isPickable(nested));
}

export function optionsOf(feature: FeatureDTO): FeatureDTO[] {
  return (feature.options ?? []).filter((option) => option.kind === "OPTION");
}

// Per class entry the class, then its subclass; then the species and the
// draft's background (C2), both at the total level. Entries without a level
// and unknown ids are skipped.
export function choiceSources(draft: CharacterDraft, catalog: CharacterCatalog): ChoiceSource[] {
  const result: ChoiceSource[] = [];
  let levelSum = 0;
  (draft.classes ?? []).forEach((entry, i) => {
    if (entry == null || typeof entry.level !== "number" || !Number.isFinite(entry.level)) return;
    if (entry.level > 0) levelSum += entry.level;
    const cls = catalog.classes.find((c) => c.id === entry.classId);
    if (!cls) return;
    const firstClass = i === 0;
    result.push({ tab: "CLASS", label: cls.name, features: cls.features ?? [], levelBasis: entry.level, firstClass });
    const subclass = entry.subclassId == null ? undefined : cls.subclasses.find((s) => s.id === entry.subclassId);
    if (subclass) {
      result.push({
        tab: "CLASS", label: subclass.name, features: subclass.features ?? [], levelBasis: entry.level, firstClass,
      });
    }
  });
  const species = draft.speciesId == null ? undefined : catalog.species.find((s) => s.id === draft.speciesId);
  if (species) {
    result.push({
      tab: "SPECIES", label: species.name, features: species.features ?? [], levelBasis: Math.max(1, levelSum),
      firstClass: false,
    });
  }
  const background = backgroundOf(draft, catalog);
  if (background) {
    result.push({
      tab: "BACKGROUND", label: background.name, features: background.features ?? [],
      levelBasis: Math.max(1, levelSum), firstClass: false,
    });
  }
  return result;
}

// Top-level choices that are reached and in scope, each followed by the
// nested choices of its picked options (B12), depth first.
export function openChoices(draft: CharacterDraft, catalog: CharacterCatalog): OpenChoice[] {
  return open(choiceSources(draft, catalog), draft.picks);
}

function open(sources: ChoiceSource[], picks: PickDraft[]): OpenChoice[] {
  const result: OpenChoice[] = [];
  for (const source of sources) {
    for (const feature of source.features) {
      if (feature.kind === "CHOICE" && feature.level <= source.levelBasis && scopeMatches(feature, source)) {
        collect(feature, source, picks, result);
      }
    }
  }
  return result;
}

function collect(feature: FeatureDTO, source: ChoiceSource, picks: PickDraft[], result: OpenChoice[]) {
  if (!isPickable(feature)) return;
  const choice: OpenChoice = { feature, source, allowed: picksAt(feature, source.levelBasis) };
  result.push(choice);
  for (const option of pickedOptions(choice, picks)) {
    for (const nested of option.options ?? []) {
      if (nested.kind === "CHOICE") collect(nested, source, picks, result);
    }
  }
}

// P10: the first `allowed` distinct picked options, in pick order.
function pickedOptions(choice: OpenChoice, picks: PickDraft[]): FeatureDTO[] {
  if (currentType(choice.feature) !== "OPTIONS") return [];
  const byId = new Map(optionsOf(choice.feature).map((option) => [option.id, option]));
  return [...new Set(pickOf(picks, choice.feature.id).optionIds)]
    .map((id) => byId.get(id))
    .filter((option): option is FeatureDTO => option !== undefined)
    .slice(0, choice.allowed);
}

// The open choices by feature id, the first one winning (as on the server).
function openById(sources: ChoiceSource[], picks: PickDraft[]): Map<number, OpenChoice> {
  const result = new Map<number, OpenChoice>();
  for (const choice of open(sources, picks)) {
    if (!result.has(choice.feature.id)) result.set(choice.feature.id, choice);
  }
  return result;
}

// The picks of one choice (PickIndex.ofDraft): entries of the same feature
// are merged in order; an empty entry when there is none. Null-safe.
export function pickOf(picks: PickDraft[], featureId: number): PickDraft {
  const result = emptyPick(featureId);
  for (const pick of picks ?? []) {
    if (pick == null || pick.featureId !== featureId) continue;
    result.optionIds.push(...(pick.optionIds ?? []));
    result.values.push(...(pick.values ?? []));
    result.skillIds.push(...(pick.skillIds ?? []));
    result.abilities.push(...(pick.abilities ?? []).filter((ability) => ability != null));
    result.spellIds.push(...(pick.spellIds ?? []));
  }
  return result;
}

function emptyPick(featureId: number): PickDraft {
  return { featureId, optionIds: [], values: [], skillIds: [], abilities: [], spellIds: [] };
}

// Every pick of the entry, of any kind (PickRules.count).
export function pickCount(pick: PickDraft): number {
  return pick.optionIds.length + pick.values.length + pick.skillIds.length + pick.abilities.length
    + pick.spellIds.length;
}

// The choice feature ids of the picks, in first-appearance order.
export function selectionIds(picks: PickDraft[]): number[] {
  const ids = new Set<number>();
  for (const pick of picks ?? []) {
    if (pick != null && pick.featureId != null) ids.add(pick.featureId);
  }
  return [...ids];
}

export type PickValue =
  | { optionId: number } | { value: string } | { skillId: number } | { ability: Ability } | { spellId: number };

// Removes the value when it is picked. Otherwise a one-pick choice swaps to
// it (radio), a full choice stays as it is (the same array is returned) and
// any other gains it. New entries go last (pick order); empty ones are dropped.
// An ability choice that allows a repeat uses setAbilityPick instead.
export function togglePick(picks: PickDraft[], choice: OpenChoice, value: PickValue): PickDraft[] {
  const featureId = choice.feature.id;
  const current = pickOf(picks, featureId);
  const key = "optionId" in value ? "optionIds" : "value" in value ? "values"
    : "skillId" in value ? "skillIds" : "ability" in value ? "abilities" : "spellIds";
  const item = "optionId" in value ? value.optionId : "value" in value ? value.value
    : "skillId" in value ? value.skillId : "ability" in value ? value.ability : value.spellId;
  const list: (number | string)[] = current[key];

  let next: PickDraft;
  if (list.includes(item)) {
    next = { ...current, [key]: list.filter((picked) => picked !== item) };
  } else if (choice.allowed === 1) {
    next = { ...emptyPick(featureId), [key]: [item] };
  } else if (pickCount(current) >= choice.allowed) {
    return picks;
  } else {
    next = { ...current, [key]: [...list, item] };
  }
  return replaceEntry(picks, next);
}

// B2a D7: one dropdown per pick of an ability choice that allows a repeat
// (+2 is the same ability twice). null clears the pick at `index`; an ability
// replaces it, or is added when `index` is past the end, unless the choice is
// full. The same array is returned when nothing changes.
export function setAbilityPick(
  picks: PickDraft[],
  choice: OpenChoice,
  index: number,
  ability: Ability | null,
): PickDraft[] {
  const current = pickOf(picks, choice.feature.id);
  const abilities = [...current.abilities];
  if (ability === null) {
    if (index >= abilities.length) return picks;
    abilities.splice(index, 1);
  } else if (index < abilities.length) {
    abilities[index] = ability;
  } else if (pickCount(current) >= choice.allowed) {
    return picks;
  } else {
    abilities.push(ability);
  }
  return replaceEntry(picks, { ...current, abilities });
}

// Puts the entry where the feature's first entry is (last when it has none)
// and drops the feature's other entries; an empty entry is left out.
function replaceEntry(picks: PickDraft[], entry: PickDraft): PickDraft[] {
  const result: PickDraft[] = [];
  let placed = pickCount(entry) === 0;
  for (const pick of picks) {
    if (pick.featureId !== entry.featureId) {
      result.push(pick);
    } else if (!placed) {
      result.push(entry);
      placed = true;
    }
  }
  if (!placed) result.push(entry);
  return result;
}

// B6/P12: drops the picks the draft's classes, levels and species no longer
// allow, with one notice per choice and reason. Repeated until nothing
// changes, since a dropped option closes its nested choices. Returns the
// same array when there is nothing to drop.
// B3a S15: `spells` is the member spell list; a picked spell that is not in
// it or no longer fits its choice goes. While it is not loaded (null) every
// picked spell stays as it is.
export function trimPicks(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  spells?: CatalogSpell[] | null,
): { picks: PickDraft[]; notices: string[] } {
  const sources = choiceSources(draft, catalog);
  const skillIds = new Set((catalog.skills ?? []).map((skill) => skill.id));
  const knownSpells = spellsById(spells);
  const notices: string[] = [];
  let names: Map<number, string> | null = null;
  let picks = draft.picks ?? [];
  for (;;) {
    const openChoicesById = openById(sources, picks);
    const next: PickDraft[] = [];
    let changed = false;
    for (const featureId of selectionIds(picks)) {
      const entry = pickOf(picks, featureId);
      const choice = openChoicesById.get(featureId);
      if (!choice) {
        changed = true;
        if (pickCount(entry) > 0) {
          names ??= featureNames(catalog);
          notices.push(`Removed the picks of ${names.get(featureId) ?? "a choice"}: the choice is no longer available.`);
        }
        continue;
      }
      const allowed = allowedPicks(choice.feature, entry, skillIds, knownSpells);
      const disallowed = pickCount(entry) - pickCount(allowed);
      if (disallowed > 0) {
        notices.push(`Removed ${removedText(entry, allowed, knownSpells)} from ${choice.feature.name}: no longer allowed.`);
      }
      const kept = firstPicks(allowed, choice.allowed);
      const surplus = pickCount(allowed) - pickCount(kept);
      if (surplus > 0) {
        notices.push(`Removed ${countText(surplus)} from ${choice.feature.name}: the level allows ${choice.allowed}.`);
      }
      changed ||= disallowed > 0 || surplus > 0;
      if (pickCount(kept) > 0) next.push(kept);
    }
    // A different length: empty, keyless or repeated entries of one feature went.
    if (!changed && next.length === picks.length) return { picks, notices };
    picks = next;
  }
}

// The entry without the picks that are no option of the choice, not in its
// (non-empty) allowed list, not a catalogue skill, or no ability of its list.
// A FEAT choice allows no pick (P6); a two-category choice (F9) has no
// allowed list: skills when either category is SKILL, and any value.
// B3a: a spell choice keeps the spells of the member list that fit it, and
// every picked spell while the list is not loaded (spells null).
export function allowedPicks(
  feature: FeatureDTO,
  entry: PickDraft,
  catalogSkillIds: Set<number>,
  spells: SpellIndex,
): PickDraft {
  const result = emptyPick(entry.featureId);
  if (currentType(feature) === "FEAT") {
    return result;
  } else if (currentType(feature) === "SPELLS") {
    result.spellIds = entry.spellIds.filter((id) => {
      if (spells === null) return true;
      const spell = spells.get(id);
      return spell !== undefined && spellFits(feature, spell);
    });
  } else if (currentType(feature) === "ABILITY") {
    const allowed = feature.abilities ?? [];
    result.abilities = entry.abilities.filter((ability) => allowed.includes(ability));
  } else if (currentType(feature) === "OPTIONS") {
    const own = new Set(optionsOf(feature).map((option) => option.id));
    result.optionIds = entry.optionIds.filter((id) => own.has(id));
  } else if (feature.secondProficiencyCategory != null) {
    const skills = feature.proficiencyCategory === "SKILL" || feature.secondProficiencyCategory === "SKILL";
    result.skillIds = skills ? entry.skillIds.filter((id) => catalogSkillIds.has(id)) : [];
    result.values = [...entry.values];
  } else if (feature.proficiencyCategory === "SKILL") {
    const allowed = feature.allowedSkillIds ?? [];
    result.skillIds = entry.skillIds.filter(
      (id) => catalogSkillIds.has(id) && (allowed.length === 0 || allowed.includes(id)),
    );
  } else {
    const allowed = feature.allowedValues ?? [];
    result.values = entry.values.filter((value) => allowed.length === 0 || allowed.includes(value));
  }
  return result;
}

// The oldest `count` picks of an entry.
export function firstPicks(entry: PickDraft, count: number): PickDraft {
  if (pickCount(entry) <= count) return entry;
  return {
    featureId: entry.featureId,
    optionIds: entry.optionIds.slice(0, count),
    values: entry.values.slice(0, count),
    skillIds: entry.skillIds.slice(0, count),
    abilities: entry.abilities.slice(0, count),
    spellIds: entry.spellIds.slice(0, count),
  };
}

export function countText(count: number): string {
  return count === 1 ? "1 pick" : `${count} picks`;
}

// What a "no longer allowed" notice says went from `entry` (`allowed` is what
// allowedPicks kept of it): the removed spells by name ("Magic Missile,
// Shield") when only spells went and the member list names every one of
// them, else the count ("2 picks").
export function removedText(entry: PickDraft, allowed: PickDraft, spells: SpellIndex): string {
  const removed = pickCount(entry) - pickCount(allowed);
  const kept = new Set(allowed.spellIds);
  const removedSpellIds = entry.spellIds.filter((id) => !kept.has(id));
  const names = removedSpellIds.map((id) => spells?.get(id)?.name);
  if (removedSpellIds.length !== removed || names.some((name) => name === undefined)) return countText(removed);
  return [...new Set(names)].join(", ");
}

// The name of every feature in the catalogue, for the notice of a closed choice.
function featureNames(catalog: CharacterCatalog): Map<number, string> {
  const names = new Map<number, string>();
  const walk = (features: FeatureDTO[] | undefined) => {
    for (const feature of features ?? []) {
      if (!names.has(feature.id)) names.set(feature.id, feature.name);
      walk(feature.options);
    }
  };
  for (const cls of catalog.classes) {
    walk(cls.features);
    for (const subclass of cls.subclasses ?? []) walk(subclass.features);
  }
  for (const species of catalog.species) walk(species.features);
  for (const background of catalog.backgrounds ?? []) walk(background.features);
  return names;
}

// The open choices that still have picks left (B5: never an error). A nested
// choice goes by its top-level feature: "Fighter: Ability Score Improvement (1/2)".
// FEAT choices are listed by unfinishedFeatItems (feats.ts).
export function unfinishedChoices(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
): { tab: ChoiceSource["tab"]; featureId: number; text: string }[] {
  const result: { tab: ChoiceSource["tab"]; featureId: number; text: string }[] = [];
  for (const choice of openChoices(draft, catalog)) {
    if (currentType(choice.feature) === "FEAT") continue;
    const picked = pickCount(pickOf(draft.picks, choice.feature.id));
    if (choice.allowed > 0 && picked < choice.allowed) {
      result.push({
        tab: choice.source.tab,
        featureId: choice.feature.id,
        text: `${choice.source.label}: ${topFeature(choice).name} (${picked}/${choice.allowed})`,
      });
    }
  }
  return result;
}

// B8 (ActiveFeatureResolver.activeFeatures): the source's GRANTED features up
// to its level, plus the picked options of its open choices (recursively
// through picked options), in tree order.
export function activeFeatures(source: ChoiceSource, picks: PickDraft[]): FeatureDTO[] {
  const result: FeatureDTO[] = [];
  for (const feature of source.features) {
    if (feature.level > source.levelBasis) continue;
    if (feature.kind === "GRANTED") {
      result.push(feature);
    } else if (feature.kind === "CHOICE" && scopeMatches(feature, source)) {
      collectPicked(feature, source, picks, result);
    }
  }
  return result;
}

function collectPicked(feature: FeatureDTO, source: ChoiceSource, picks: PickDraft[], result: FeatureDTO[]) {
  if (!isPickable(feature)) return;
  const choice: OpenChoice = { feature, source, allowed: picksAt(feature, source.levelBasis) };
  for (const option of pickedOptions(choice, picks)) {
    result.push(option);
    for (const nested of option.options ?? []) {
      if (nested.kind === "CHOICE") collectPicked(nested, source, picks, result);
    }
  }
}

export interface ScoreIncrease {
  ability: Ability;
  amount: number;
  label: string;
}

export const ABILITY_NAMES: ReadonlySet<string> =new Set<Ability>(["STR", "DEX", "CON", "INT", "WIS", "CHA"]);

// B2a D2 (the pick part of ActiveFeatureResolver.scoreIncreases): +1 per
// ability pick of an open score-increase choice. Picks of closed choices and
// surplus picks are ignored (B1 P10); an ability counts at most twice per
// choice with allowRepeat, once without (D7). The label names where the
// increase comes from: "Fighter level 4", or the species.
export function abilityPickIncreases(draft: CharacterDraft, catalog: CharacterCatalog): ScoreIncrease[] {
  const picks = draft.picks ?? [];
  const result: ScoreIncrease[] = [];
  for (const choice of open(choiceSources(draft, catalog), picks)) {
    const feature = choice.feature;
    // B3a: a picked spellcasting ability is an open ABILITY choice too.
    if (currentType(feature) !== "ABILITY" || feature.abilityPurpose !== "SCORE_INCREASE") continue;
    const label = choice.source.tab === "CLASS"
      ? `${choice.source.label} level ${topFeature(choice).level}`
      : choice.source.label;
    const most = feature.allowRepeat ? 2 : 1;
    const seen = new Map<Ability, number>();
    for (const ability of pickOf(picks, feature.id).abilities.slice(0, choice.allowed)) {
      if (!ABILITY_NAMES.has(ability)) continue; // never throws on a bad stored value
      const count = (seen.get(ability) ?? 0) + 1;
      seen.set(ability, count);
      if (count <= most) result.push({ ability, amount: 1, label });
    }
  }
  return result;
}

// The top-level feature a (possibly nested) choice belongs to: the Ability
// Score Improvement for an ASI's nested "Abilities" choice.
export function topFeature(choice: OpenChoice): FeatureDTO {
  return choice.source.features.find((top) => contains(top, choice.feature.id)) ?? choice.feature;
}

function contains(feature: FeatureDTO, id: number): boolean {
  return feature.id === id || (feature.options ?? []).some((nested) => contains(nested, id));
}

// P3: the SKILL grants of the sources' active features.
function grantedSkillIds(sources: ChoiceSource[], picks: PickDraft[]): Set<number> {
  const ids = new Set<number>();
  for (const source of sources) {
    for (const feature of activeFeatures(source, picks)) addSkillGrants(feature, source.firstClass, ids);
  }
  return ids;
}

function addSkillGrants(feature: FeatureDTO, firstClass: boolean, ids: Set<number>) {
  for (const passive of feature.passives ?? []) {
    for (const effect of passive.effects ?? []) {
      if (effect.effectType === "PROFICIENCY" && effect.category === "SKILL" && effect.skillDefinitionId != null
        && (!effect.firstClassOnly || firstClass)) {
        ids.add(effect.skillDefinitionId);
      }
    }
  }
}

// A SKILL choice whose picks grant the proficiency itself. An Expertise
// choice that requires proficiency does not: two of them must not justify
// each other (P3).
function grantsSkillProficiency(feature: FeatureDTO): boolean {
  return currentType(feature) === "PROFICIENCY" && feature.proficiencyCategory === "SKILL" && !requiresProficiency(feature);
}

export function requiresProficiency(feature: FeatureDTO): boolean {
  return feature.proficiencyLevel === "EXPERTISE" && feature.requiresProficiency === true;
}

// P3/B10: the skills the draft's character is proficient in, as an Expertise
// choice sees them: the baseline (the stored character's own proficiencies),
// the skills the draft's active feats pick (B2b), the SKILL grants of the
// draft's active features and the skills picked in every open SKILL choice
// that grants the proficiency itself, except the choice asking.
export function proficientSkillIds(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  baseline: number[],
  exceptFeatureId?: number,
): Set<number> {
  const sources = choiceSources(draft, catalog);
  return proficient(exceptFeatureId, openById(sources, draft.picks), draft.picks,
    withFeatSkills(draft, catalog, baseline), grantedSkillIds(sources, draft.picks));
}

// The baseline plus the skills of the draft's feats (the server's
// CharacterDraftValidator adds CharacterFeatValidator.skillPicks) and, C2 P4,
// the draft's background replacements, which the server's baseline lacks.
function withFeatSkills(draft: CharacterDraft, catalog: CharacterCatalog, baseline: number[]): number[] {
  return [...(baseline ?? []), ...featSkillPickIds(draft, catalog), ...replacementSkillIds(draft, catalog)];
}

function proficient(
  featureId: number | undefined,
  openChoicesById: Map<number, OpenChoice>,
  picks: PickDraft[],
  baseline: number[],
  granted: Set<number>,
): Set<number> {
  const ids = new Set(granted);
  for (const id of baseline ?? []) ids.add(id);
  openChoicesById.forEach((choice, id) => {
    if (id !== featureId && grantsSkillProficiency(choice.feature)) {
      for (const skillId of pickOf(picks, id).skillIds) ids.add(skillId);
    }
  });
  return ids;
}

export const UNAVAILABLE = "This choice isn't available.";
const UNKNOWN_OPTION = "Unknown option.";
const UNKNOWN_PROFICIENCY = "Unknown proficiency.";
const NOT_ALLOWED = "Not an allowed pick.";
const ALREADY_PICKED = "This is already picked.";
const UNKNOWN_ABILITY = "Unknown ability.";
const UNKNOWN_SPELL = "Unknown spell.";

// Character creation B1: the pick rules of the spec's validation table, one
// error per choice (the first failing rule, P8), in the order of the picks.
// Entries without picks are ignored (P7). knownValues: the proficiency
// constants by category; without them an unknown constant is left to the
// server. spells (B3a): the member spell list; without it an unknown or
// unfitting spell is left to the server.
export function validatePicks(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  baseline: number[],
  knownValues?: ProficiencyLabelsDTO | null,
  spells?: CatalogSpell[] | null,
): DraftFieldError[] {
  const picks = draft.picks ?? [];
  const knownSpells = spellsById(spells);
  const sources = choiceSources(draft, catalog);
  const openChoicesById = openById(sources, picks);
  // P2: the standard skills are the catalogue's.
  const standardSkills = new Set((catalog.skills ?? []).map((skill) => skill.id));
  // Only decides the tab of a pick on a choice that isn't open.
  const speciesFeatureIds = new Set<number>();
  collectIds(catalog.species.find((s) => s.id === draft.speciesId)?.features, speciesFeatureIds);
  const backgroundFeatureIds = new Set<number>();
  collectIds(backgroundOf(draft, catalog)?.features, backgroundFeatureIds);
  const granted = grantedSkillIds(sources, picks);

  const errors: DraftFieldError[] = [];
  for (const featureId of selectionIds(picks)) {
    const entry = pickOf(picks, featureId);
    if (pickCount(entry) === 0) continue; // P7
    const choice = openChoicesById.get(featureId);
    const tab = choice ? choice.source.tab
      : speciesFeatureIds.has(featureId) ? "SPECIES"
      : backgroundFeatureIds.has(featureId) ? "BACKGROUND" : "CLASS";
    const message = choice
      ? pickProblem(choice.feature, choice.allowed, entry, standardSkills, knownValues ?? null,
        () => proficient(featureId, openChoicesById, picks, withFeatSkills(draft, catalog, baseline), granted),
        knownSpells)
      : UNAVAILABLE;
    if (message !== null) errors.push({ tab, field: `picks[${featureId}]`, message });
  }
  return errors;
}

function collectIds(features: FeatureDTO[] | undefined, ids: Set<number>) {
  for (const feature of features ?? []) {
    ids.add(feature.id);
    collectIds(feature.options, ids);
  }
}

// PickRules.problem: the first failing rule of a choice the picks may be
// made on, or null; shared by the character's picks and a feat's picks
// (feats.ts). Each rule is checked for all of the choice's picks before the
// next rule. allowed: the choice's pick count where the picks are made.
export function pickProblem(
  feature: FeatureDTO,
  allowed: number,
  entry: PickDraft,
  standardSkills: Set<number>,
  knownValues: ProficiencyLabelsDTO | null,
  proficientIds: () => Set<number>,
  spells: SpellIndex,
): string | null {
  // B2b P6: a feat is picked in the draft's feats, never here.
  if (currentType(feature) === "FEAT") return UNKNOWN_OPTION;
  if (pickCount(entry) > allowed) return `Pick at most ${allowed}.`;
  const { optionIds, values, skillIds, abilities, spellIds } = entry;
  // Picks of a kind the choice doesn't take.
  const other = (...lists: (number | string)[][]) => lists.some((list) => list.length > 0);
  if (currentType(feature) === "SPELLS") {
    return spellProblem(feature, spellIds, other(optionIds, values, skillIds, abilities), spells);
  }
  if (currentType(feature) === "ABILITY") {
    return abilityProblem(feature, abilities, other(optionIds, values, skillIds, spellIds));
  }
  if (currentType(feature) === "OPTIONS") {
    return optionsProblem(feature, optionIds, other(values, skillIds, abilities, spellIds));
  }
  if (feature.secondProficiencyCategory != null) {
    return twoCategoryProblem(feature, skillIds, values, other(optionIds, abilities, spellIds), standardSkills,
      knownValues);
  }
  if (feature.proficiencyCategory === "SKILL") {
    return skillProblem(feature, skillIds, other(optionIds, values, abilities, spellIds), standardSkills, proficientIds);
  }
  return valueProblem(feature, values, other(optionIds, skillIds, abilities, spellIds), knownValues);
}

// B3a S6: spells of the member list, each fitting the choice; no spell twice.
// Without the list (null) only the kind and a repeat are checked.
function spellProblem(feature: FeatureDTO, spellIds: number[], otherPicks: boolean, spells: SpellIndex): string | null {
  if (otherPicks || (spells !== null && !spellIds.every((id) => spells.has(id)))) return UNKNOWN_SPELL;
  if (spells !== null && !spellIds.every((id) => spellFits(feature, spells.get(id)!))) return NOT_ALLOWED;
  return hasRepeat(spellIds) ? ALREADY_PICKED : null;
}

// B2a D7: an ability of the choice's list; at most once, or twice with
// allowRepeat. B3a: also a spellcasting ability picked among several.
function abilityProblem(feature: FeatureDTO, abilities: string[], otherPicks: boolean): string | null {
  if (otherPicks || !abilities.every((ability) => ABILITY_NAMES.has(ability))) return UNKNOWN_ABILITY;
  const allowed: string[] = feature.abilities ?? [];
  if (!abilities.every((ability) => allowed.includes(ability))) return NOT_ALLOWED;
  const most = feature.allowRepeat ? 2 : 1;
  const tooOften = abilities.some((ability) => abilities.filter((picked) => picked === ability).length > most);
  return tooOften ? ALREADY_PICKED : null;
}

function optionsProblem(feature: FeatureDTO, optionIds: number[], otherPicks: boolean): string | null {
  const own = new Set(optionsOf(feature).map((option) => option.id));
  if (otherPicks || !optionIds.every((id) => own.has(id))) return UNKNOWN_OPTION;
  return hasRepeat(optionIds) ? "This option is already picked." : null;
}

// B2b F9 (P4): skills (standard ones) when either category is SKILL, values
// of a non-SKILL category of the two; no allowed list.
function twoCategoryProblem(
  feature: FeatureDTO,
  skillIds: number[],
  values: string[],
  otherPicks: boolean,
  standardSkills: Set<number>,
  knownValues: ProficiencyLabelsDTO | null,
): string | null {
  const first = feature.proficiencyCategory ?? null;
  const second = feature.secondProficiencyCategory ?? null;
  const skills = first === "SKILL" || second === "SKILL";
  const knownValuesOnly = knownValues === null || values.every((value) =>
    isProficiency(first, value, knownValues) || isProficiency(second, value, knownValues));
  if (otherPicks || (!skills && skillIds.length > 0) || !skillIds.every((id) => standardSkills.has(id))
    || !knownValuesOnly) {
    return UNKNOWN_PROFICIENCY;
  }
  return hasRepeat(skillIds) || hasRepeat(values) ? ALREADY_PICKED : null;
}

function skillProblem(
  feature: FeatureDTO,
  skillIds: number[],
  otherPicks: boolean,
  standardSkills: Set<number>,
  proficientIds: () => Set<number>,
): string | null {
  if (otherPicks || !skillIds.every((id) => standardSkills.has(id))) return UNKNOWN_PROFICIENCY;
  const allowed = feature.allowedSkillIds ?? [];
  if (allowed.length > 0 && !skillIds.every((id) => allowed.includes(id))) return NOT_ALLOWED;
  if (hasRepeat(skillIds)) return ALREADY_PICKED;
  // B10
  if (requiresProficiency(feature)) {
    const ids = proficientIds();
    if (!skillIds.every((id) => ids.has(id))) return "You need proficiency in this skill first.";
  }
  return null;
}

function valueProblem(
  feature: FeatureDTO,
  values: string[],
  otherPicks: boolean,
  knownValues: ProficiencyLabelsDTO | null,
): string | null {
  const category = feature.proficiencyCategory ?? null;
  if (otherPicks || (knownValues !== null && !values.every((value) => isProficiency(category, value, knownValues)))) {
    return UNKNOWN_PROFICIENCY;
  }
  const allowed = feature.allowedValues ?? [];
  if (allowed.length > 0 && !values.every((value) => allowed.includes(value))) return NOT_ALLOWED;
  return hasRepeat(values) ? ALREADY_PICKED : null;
}

// FeatPrerequisites.isProficiency: a constant of the category.
export function isProficiency(
  category: ProficiencyCategory | null,
  value: string,
  knownValues: ProficiencyLabelsDTO,
): boolean {
  const known = category == null ? undefined : proficiencyLabelsFor(knownValues, category);
  return known != null && Object.prototype.hasOwnProperty.call(known, value);
}

function hasRepeat(picked: (number | string)[]): boolean {
  return new Set(picked).size !== picked.length;
}
