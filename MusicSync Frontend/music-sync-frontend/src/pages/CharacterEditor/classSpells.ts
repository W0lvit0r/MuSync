import type {
  CatalogSpell,
  CharacterCatalog,
  CharacterDraft,
  ClassEntryDraft,
  DraftFieldError,
  PreparedFormula,
} from "@/types/CharacterEditorTypes";
import type { Ability } from "@/types/CharacterSheetTypes";
import type { UnfinishedItem } from "./EditorTabBar";
import { derivedScores, type StoredScoreParts } from "./scorePreview";

// Character creation B3b: the spells a class entry chooses in the editor.
// Mirrors the server's ClassSpellRules (which entries choose, from which
// list, how many) and ClassSpellDraftRules (the checks and their messages,
// verbatim). The catalogue's spell numbers and the member spell list stand in
// for the server's lookups.
//
// BLOCK NEW, KEEP EXISTING (T9): a spell among the entry's stored chosen
// spells is never checked, trimmed or dropped here, whatever rule it breaks;
// only the player removes it.

// What the rules read from the stored character; fixed for the editor
// session. Every map is keyed by the linked class id, as the save matches
// entries (P7), so an entry of another class starts empty.
export interface SpellContext {
  // The stored chosen spells of each class entry.
  baseline: Record<number, number[]>;
  // P5: the ability each stored entry casts with (an imported row wins).
  abilities: Record<number, Ability>;
  // The stored subclass of each entry; `abilities` holds while it is unchanged.
  subclassIds: Record<number, number | null>;
  // T8: chosen spells the draft cannot see -- spell id -> the name of the
  // unlinked class entry they sit on, "" for one without a class.
  chosenElsewhere: Record<number, string>;
}

// The spell context of a character being created.
export const NO_SPELL_CONTEXT: SpellContext = { baseline: {}, abilities: {}, subclassIds: {}, chosenElsewhere: {} };

// One class entry that chooses spells (P3), with its numbers at its level.
export interface SpellBlock {
  // The entry's position in the draft's classes.
  index: number;
  classId: number;
  className: string;
  ability: Ability | null;
  // The class whose list applies (P1): the one a casting subclass names
  // (Wizard for an Eldritch Knight), else the entry's class.
  listClassId: number;
  listClassName: string;
  // null = unknown, so no limit. maxCantrips 0 = the class has no cantrips.
  maxCantrips: number | null;
  maxSpells: number | null;
  // A formula class's sum, e.g. "Int +3 + level 3"; null for a table class
  // and while the score is unknown.
  formulaText: string | null;
  maxSpellLevel: number;
  // The class computes its spell count (a prepared caster).
  prepared: boolean;
  // The entry's chosen spells when the editor was opened (P7).
  stored: number[];
  // The entry's list in the draft; the stored one while the draft has none.
  chosen: number[];
}

const ABILITY_LABELS: Record<Ability, string> = {
  STR: "Str", DEX: "Dex", CON: "Con", INT: "Int", WIS: "Wis", CHA: "Cha",
};

// An ability as the formula text names it ("Int").
export function abilityLabel(ability: Ability): string {
  return ABILITY_LABELS[ability];
}

// P3: a linked entry gets a block when, at its level, its cantrip number or
// its highest spell level is above 0, or it has stored chosen spells. A
// subclass that casts on its own answers with its own rows and names the
// list (P4, P1); a level without a row has no numbers. `scores`: the final
// scores of the score preview.
export function spellBlocks(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  context: SpellContext,
  scores: Record<Ability, number | null>,
): SpellBlock[] {
  const blocks: SpellBlock[] = [];
  const entries: (ClassEntryDraft | null)[] = draft.classes ?? [];
  entries.forEach((entry, index) => {
    const cls = entry == null ? undefined : catalog.classes.find((c) => c.id === entry.classId);
    if (entry == null || !cls) return;
    const subclass = entry.subclassId == null ? undefined : cls.subclasses.find((s) => s.id === entry.subclassId);
    const caster = subclass && (subclass.spellLimits ?? []).length > 0 ? subclass : undefined;
    const row = ((caster ?? cls).spellLimits ?? []).find((limit) => limit.level === entry.level);
    const maxCantrips = row?.cantrips ?? null;
    const maxSpellLevel = row?.maxSpellLevel ?? 0;
    const stored = context.baseline[cls.id] ?? [];
    if (!((maxCantrips ?? 0) > 0 || maxSpellLevel > 0 || stored.length > 0)) return;

    // P5: the server's answer while the subclass is the stored one, else the
    // catalogue's -- subclass first, then class.
    const subclassUnchanged = cls.id in context.subclassIds
      && (context.subclassIds[cls.id] ?? null) === (entry.subclassId ?? null);
    const ability = (subclassUnchanged ? context.abilities[cls.id] : undefined)
      ?? subclass?.spellcastingAbility ?? cls.spellcastingAbility ?? null;
    const formula = cls.preparedFormula ?? "NONE";
    const prepared = formula !== "NONE";
    const sum = prepared ? formulaSum(formula, entry.level, ability, scores) : null;
    const listClassId = caster?.spellListClassId ?? cls.id;
    blocks.push({
      index,
      classId: cls.id,
      className: cls.name,
      ability,
      listClassId,
      listClassName: catalog.classes.find((c) => c.id === listClassId)?.name ?? cls.name,
      maxCantrips,
      maxSpells: prepared ? sum?.max ?? null : row?.spells ?? null,
      formulaText: sum?.text ?? null,
      maxSpellLevel,
      prepared,
      stored,
      chosen: entry.spellIds ?? stored,
    });
  });
  return blocks;
}

// spellBlocks with the draft's scores as the sheet will derive them: the
// score preview plus the player's own score bonuses (`stored`: the feat
// context holds the import adjustments and those bonuses), so a prepared
// caster's number equals the sheet's.
export function draftSpellBlocks(
  draft: CharacterDraft,
  catalog: CharacterCatalog,
  context: SpellContext,
  stored: StoredScoreParts,
): SpellBlock[] {
  return spellBlocks(draft, catalog, context, derivedScores(draft, catalog, stored));
}

// T7 (SpellBudgetCalculator): ability modifier + the level, half the level
// rounded down or up, never below 1. Null while the score is unknown.
function formulaSum(
  formula: PreparedFormula,
  level: number,
  ability: Ability | null,
  scores: Record<Ability, number | null>,
): { max: number; text: string } | null {
  const score = ability == null ? null : scores[ability] ?? null;
  if (ability == null || score == null) return null;
  const modifier = Math.floor((score - 10) / 2);
  const effective = formula === "HALF_DOWN" ? Math.floor(level / 2)
    : formula === "HALF_UP" ? Math.ceil(level / 2)
      : level;
  const sign = modifier < 0 ? "-" : "+";
  return {
    max: Math.max(1, modifier + effective),
    text: `${ABILITY_LABELS[ability]} ${sign}${Math.abs(modifier)} + ${formula === "LEVEL" ? "level" : "half level"} ${effective}`,
  };
}

// ---- checks ----------------------------------------------------------------

// T8 (ClassSpellDraftRules.chosenElsewhere): the class another entry chooses
// the spell through -- the first one in draft order -- else what is chosen
// outside the draft's entries ("" = without a class). Null when it is free.
function chosenThrough(
  block: SpellBlock,
  spellId: number,
  blocks: SpellBlock[],
  chosenElsewhere: Record<number, string>,
): string | null {
  const other = blocks.find((b) => b.index !== block.index && b.chosen.includes(spellId));
  return other ? other.className : chosenElsewhere[spellId] ?? null;
}

// Check 4: the list of the block's list class holds the spell.
function onList(block: SpellBlock, spell: CatalogSpell): boolean {
  return (spell.classIds ?? []).includes(block.listClassId);
}

// Check 5: a cantrip needs a cantrip number that is not a known 0, a spell
// a level the entry casts.
function castable(block: SpellBlock, spell: CatalogSpell): boolean {
  return spell.level === 0 ? block.maxCantrips !== 0 : spell.level <= block.maxSpellLevel;
}

// Checks 1 to 5 of a spell that is new to the entry: the first failing one,
// with the server's message, or null.
function problem(
  block: SpellBlock,
  spellId: number | null,
  blocks: SpellBlock[],
  spells: Map<number, CatalogSpell>,
  chosenElsewhere: Record<number, string>,
): string | null {
  const spell = spellId == null ? undefined : spells.get(spellId);
  if (spellId == null || !spell) return "Unknown spell.";
  if (block.chosen.filter((id) => id === spellId).length > 1) return "This is already chosen.";
  const elsewhere = chosenThrough(block, spellId, blocks, chosenElsewhere);
  if (elsewhere != null) {
    return elsewhere === "" ? "Already chosen without a class." : `Already chosen through ${elsewhere}.`;
  }
  // The class whose list applies, e.g. Wizard for an Eldritch Knight.
  if (!onList(block, spell)) return `Not on the ${block.listClassName} spell list.`;
  if (castable(block, spell)) return null;
  return spell.level === 0
    ? `${block.className} has no cantrips.`
    : `${block.className} can't cast level ${spell.level} spells yet.`;
}

interface Counts {
  cantrips: number;
  spells: number;
  newCantrip: boolean;
  newSpell: boolean;
}

// Check 6's counting (ClassSpellDraftRules.countProblems): each id once, an
// id the spell list does not know not at all. The server looks its spells up
// by id, so it does count a STORED spell that is missing from the member
// spell list (one the campaign can no longer see); the client can therefore
// undercount such an entry, and the server's count stays the judge.
function countKinds(block: SpellBlock, ids: (number | null)[], spells: Map<number, CatalogSpell>): Counts {
  const counts: Counts = { cantrips: 0, spells: 0, newCantrip: false, newSpell: false };
  for (const id of new Set(ids)) {
    const spell = id == null ? undefined : spells.get(id);
    if (id == null || !spell) continue;
    const isNew = !block.stored.includes(id);
    if (spell.level === 0) {
      counts.cantrips++;
      counts.newCantrip ||= isNew;
    } else {
      counts.spells++;
      counts.newSpell ||= isNew;
    }
  }
  return counts;
}

// The server's checks 1 to 6 over the blocks, with its messages and field
// addresses (P6): one error per new spell (the first failing check) in the
// order of the entries and of each list; when there is none, per entry the
// count -- an error only when the list holds more of a kind than the number
// AND at least one of that kind is new. Nothing without the spell list: the
// server judges.
export function classSpellErrors(
  blocks: SpellBlock[],
  spells: Map<number, CatalogSpell> | null,
  chosenElsewhere: Record<number, string>,
): DraftFieldError[] {
  if (spells == null) return [];
  const errors: DraftFieldError[] = [];
  for (const block of blocks) {
    for (const spellId of new Set<number | null>(block.chosen)) {
      if (spellId != null && block.stored.includes(spellId)) continue; // T9
      const message = problem(block, spellId, blocks, spells, chosenElsewhere);
      if (message) errors.push({ tab: "SPELLS", field: `classes[${block.index}].spells[${spellId}]`, message });
    }
  }
  // The server counts on the saved character, so only once checks 1 to 5 pass.
  if (errors.length > 0) return errors;
  for (const block of blocks) {
    const counts = countKinds(block, block.chosen, spells);
    const field = `classes[${block.index}].spells`;
    if (block.maxCantrips != null && counts.newCantrip && counts.cantrips > block.maxCantrips) {
      errors.push({
        tab: "SPELLS", field, message: `Too many cantrips: ${counts.cantrips} of ${block.maxCantrips}.`,
      });
    }
    if (block.maxSpells != null && counts.newSpell && counts.spells > block.maxSpells) {
      errors.push({ tab: "SPELLS", field, message: `Too many spells: ${counts.spells} of ${block.maxSpells}.` });
    }
  }
  return errors;
}

// Why one more spell can't be added to the block, as a short reason for a
// disabled Add, or null when it fits: checks 2 to 6 in the server's order. A
// stored spell the player removed can be put back whatever rule it breaks;
// only the count can stand in its way.
export function addProblem(
  block: SpellBlock,
  spell: CatalogSpell,
  blocks: SpellBlock[],
  spells: Map<number, CatalogSpell>,
  chosenElsewhere: Record<number, string>,
): string | null {
  if (block.chosen.includes(spell.id)) return "Already chosen";
  if (!block.stored.includes(spell.id)) {
    const elsewhere = chosenThrough(block, spell.id, blocks, chosenElsewhere);
    if (elsewhere != null) return elsewhere === "" ? "Chosen without a class" : `Chosen through ${elsewhere}`;
    if (!onList(block, spell)) return `Not on the ${block.listClassName} list`;
    if (!castable(block, spell)) return spell.level === 0 ? "No cantrips" : "Level too high";
  }
  const counts = countKinds(block, [...block.chosen, spell.id], spells);
  const full = spell.level === 0
    ? block.maxCantrips != null && counts.newCantrip && counts.cantrips > block.maxCantrips
    : block.maxSpells != null && counts.newSpell && counts.spells > block.maxSpells;
  return full ? "Class is full" : null;
}

// The spells the block can choose from: every spell that passes checks 4
// and 5 (on the list class's list, castable), plus every stored spell of the
// block whatever its list or level -- addProblem lets a removed one be put
// back (T9). By level, then name. Chosen spells stay in; the count and check
// 3 are not applied -- addProblem gives those as the reason of a disabled Add.
export function availableSpells(block: SpellBlock, spells: CatalogSpell[]): CatalogSpell[] {
  return spells
    .filter((spell) => block.stored.includes(spell.id) || (onList(block, spell) && castable(block, spell)))
    .sort((a, b) => a.level - b.level || a.name.localeCompare(b.name));
}

// The block's chosen cantrips and spells as the checks count them (each id
// once, an id the spell list does not know not at all), for the counters.
export function spellCounts(block: SpellBlock, spells: Map<number, CatalogSpell>): { cantrips: number; spells: number } {
  const counts = countKinds(block, block.chosen, spells);
  return { cantrips: counts.cantrips, spells: counts.spells };
}

// The tag of a chosen spell that breaks a rule it is exempt from (T9).
export function storedWarning(block: SpellBlock, spell: CatalogSpell): string | null {
  if (!onList(block, spell)) return `Not on the ${block.listClassName} list`;
  return spell.level > 0 && spell.level > block.maxSpellLevel ? "Level too high" : null;
}

// ---- trimming, unfinished items --------------------------------------------

function names(ids: number[], spells: Map<number, CatalogSpell>): string {
  return ids.map((id) => spells.get(id)?.name ?? `Spell #${id}`).join(", ");
}

// T11: a spell added in this editor session that stops fitting goes, with a
// notice naming it -- one that is off the list or not castable any more
// (level lowered, class or subclass changed), then, while the entry holds
// more of a kind than its number, the last added new ones (score lowered).
// An entry that lost its block loses what was added to it. A spell in the
// baseline of its class id is NEVER removed. `blocks`: the draft's own.
// Without the spell list nothing is trimmed. Returns the same draft when
// nothing changes.
export function trimClassSpells(
  draft: CharacterDraft,
  blocks: SpellBlock[],
  spells: Map<number, CatalogSpell> | null,
  baseline: Record<number, number[]>,
  catalog: CharacterCatalog,
): { draft: CharacterDraft; notices: string[] } {
  if (spells == null) return { draft, notices: [] };
  const notices: string[] = [];
  let changed = false;
  const entries: (ClassEntryDraft | null)[] = draft.classes ?? [];
  const classes = entries.map((entry, index) => {
    if (entry == null || entry.spellIds == null) return entry;
    const block = blocks.find((b) => b.index === index);
    const kept = block
      ? trimBlock(block, entry.spellIds, spells, notices)
      : trimWithoutBlock(entry.spellIds, baseline[entry.classId] ?? [], spells, notices,
        catalog.classes.find((c) => c.id === entry.classId)?.name);
    if (kept.length === entry.spellIds.length) return entry;
    changed = true;
    return { ...entry, spellIds: kept };
  });
  return { draft: changed ? { ...draft, classes: classes as ClassEntryDraft[] } : draft, notices };
}

function trimBlock(
  block: SpellBlock,
  ids: number[],
  spells: Map<number, CatalogSpell>,
  notices: string[],
): number[] {
  const isNew = (id: number) => id != null && !block.stored.includes(id);
  // An id the list does not know is left to the validation ("Unknown spell.").
  const disallowed = new Set(ids.filter((id) => {
    const spell = isNew(id) ? spells.get(id) : undefined;
    return spell !== undefined && !(onList(block, spell) && castable(block, spell));
  }));
  let kept = ids.filter((id) => !disallowed.has(id));
  if (disallowed.size > 0) {
    notices.push(`Removed ${names([...disallowed], spells)} from ${block.className}: no longer allowed.`);
  }
  for (const kind of ["cantrips", "spells"] as const) {
    const max = kind === "cantrips" ? block.maxCantrips : block.maxSpells;
    if (max == null) continue;
    const ofKind = (id: number) => {
      const spell = spells.get(id);
      return spell !== undefined && (spell.level === 0) === (kind === "cantrips");
    };
    const surplus: number[] = [];
    let count = new Set(kept.filter(ofKind)).size;
    for (let i = kept.length - 1; i >= 0 && count > max; i--) {
      const id = kept[i];
      if (!isNew(id) || !ofKind(id) || surplus.includes(id)) continue;
      surplus.unshift(id);
      count--;
    }
    if (surplus.length === 0) continue;
    kept = kept.filter((id) => !surplus.includes(id));
    const unit = kind === "cantrips" ? (max === 1 ? "cantrip" : "cantrips") : (max === 1 ? "spell" : "spells");
    notices.push(`Removed ${names(surplus, spells)} from ${block.className}: the class allows ${max} ${unit}.`);
  }
  return kept;
}

// An entry without a block chooses nothing (P3); what it carries was added
// before it lost the block. className: undefined for a class the catalogue
// does not know.
function trimWithoutBlock(
  ids: number[],
  stored: number[],
  spells: Map<number, CatalogSpell>,
  notices: string[],
  className: string | undefined,
): number[] {
  const removed = [...new Set(ids.filter((id) => !stored.includes(id)))];
  if (removed.length === 0) return ids;
  const from = className === undefined ? "" : ` from ${className}`;
  notices.push(`Removed ${names(removed, spells)}${from}: the class can no longer choose spells.`);
  return ids.filter((id) => stored.includes(id));
}

// T10: the unfilled counters ("Wizard: 2 of 3 cantrips"); never an error.
// An unknown number has nothing to fill, and without the spell list nothing
// can be counted.
export function unfinishedSpellItems(blocks: SpellBlock[], spells: Map<number, CatalogSpell> | null): UnfinishedItem[] {
  if (spells == null) return [];
  const items: UnfinishedItem[] = [];
  for (const block of blocks) {
    const counts = countKinds(block, block.chosen, spells);
    if (block.maxCantrips != null && counts.cantrips < block.maxCantrips) {
      items.push({ tab: "SPELLS", text: `${block.className}: ${counts.cantrips} of ${block.maxCantrips} cantrips` });
    }
    if (block.maxSpells != null && counts.spells < block.maxSpells) {
      items.push({ tab: "SPELLS", text: `${block.className}: ${counts.spells} of ${block.maxSpells} spells` });
    }
  }
  return items;
}
