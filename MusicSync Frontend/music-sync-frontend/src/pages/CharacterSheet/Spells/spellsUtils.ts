import {
  GrantedSpell,
  ResolvedUpcast,
  Spellbook,
  SpellBudget,
  SpellbookClass,
  SpellbookEntry,
  SpellcastingValues,
  SpellSlots,
} from "@/types/CharacterSheetTypes";
import { ActionType, SpellAccessType } from "@/types/ClassesTypes";
import { CastingTime, SpellDamage, SpellDTO, SpellSchool } from "@/types/SpellsTypes";

// Every pure rule behind the character-sheet Spells views (spells-e4 Task 2).
// No components read the DOM here -- see SpellRow/SpellView/SpellSelectionView
// (Tasks 3-5) for the rendering side.

// --- Filtering ---------------------------------------------------------------

export interface SpellFilters {
  name: string;
  level: number | null;
  castingTime: CastingTime | null;
  school: SpellSchool | null;
}

export const EMPTY_SPELL_FILTERS: SpellFilters = {
  name: "",
  level: null,
  castingTime: null,
  school: null,
};

export function applyFilters(entries: SpellbookEntry[], filters: SpellFilters): SpellbookEntry[] {
  const name = filters.name.trim().toLowerCase();
  return entries.filter((entry) => {
    if (name && !entry.spell.name.toLowerCase().includes(name)) return false;
    // level 0 (Cantrip) is a real filter value, not an absent one -- check
    // `!== null`, never truthiness.
    if (filters.level !== null && entry.spell.level !== filters.level) return false;
    if (filters.castingTime !== null && entry.spell.castingTime !== filters.castingTime) return false;
    if (filters.school !== null && entry.spell.school !== filters.school) return false;
    return true;
  });
}

// --- Level bucketing ----------------------------------------------------------

export interface SpellLevelBucket {
  level: number;
  entries: SpellbookEntry[];
}

export function bucketByLevel(entries: SpellbookEntry[]): SpellLevelBucket[] {
  const byLevel = new Map<number, SpellbookEntry[]>();
  for (const entry of entries) {
    const bucket = byLevel.get(entry.spell.level);
    if (bucket) {
      bucket.push(entry);
    } else {
      byLevel.set(entry.spell.level, [entry]);
    }
  }

  return Array.from(byLevel.entries())
    .sort(([a], [b]) => a - b) // ascending, so cantrips (level 0) come first
    .map(([level, levelEntries]) => ({
      level,
      entries: [...levelEntries].sort((a, b) => a.spell.name.localeCompare(b.spell.name)),
    }));
}

// --- Damage formatting --------------------------------------------------------

interface DamageBase {
  dieAmount: number | null;
  dieType: ResolvedUpcast["dieType"];
  flatDamage: number | null;
  quantityOfCasts: number | null;
}

// Mirrors the backend's SpellUpcastResolver.baseDamageOf: the first FLAT row
// whose die isn't "NONE", falling back to the first FLAT row at all (for a
// flat-only SRD spell like a bare "20"). Only used when `resolved` is null --
// see formatDamage below.
function baseFromDamages(damages: SpellDamage[]): DamageBase {
  const flatRows = damages.filter((row) => row.valueSource === "FLAT");
  const chosen = flatRows.find((row) => row.die !== "NONE") ?? flatRows[0] ?? null;
  if (!chosen) return { dieAmount: null, dieType: null, flatDamage: null, quantityOfCasts: null };
  return {
    dieAmount: chosen.amount,
    dieType: chosen.die,
    flatDamage: chosen.baseDamage,
    quantityOfCasts: chosen.castQuantity,
  };
}

function formatBase(base: DamageBase): string | null {
  let dicePart: string | null = null;
  if (base.dieAmount !== null && base.dieAmount > 0 && base.dieType !== null && base.dieType !== "NONE") {
    dicePart = `${base.dieAmount}${base.dieType.toLowerCase()}`;
    if (base.flatDamage) {
      dicePart += base.flatDamage > 0 ? `+${base.flatDamage}` : `${base.flatDamage}`;
    }
  }

  let result = dicePart;
  if (result === null && base.flatDamage !== null && base.flatDamage !== 0) {
    result = `${base.flatDamage}`;
  }
  if (result !== null && base.quantityOfCasts !== null && base.quantityOfCasts > 1) {
    result = `${base.quantityOfCasts} x ${result}`;
  }
  return result;
}

// Bonus rows are ABILITY_MODIFIER ("+ CHA") or PROFICIENCY_BONUS ("+ PB").
// FLAT rows are never rendered as bonuses: when `resolved` is present it
// already includes the base, and when it isn't, the base came from a FLAT
// row -- rendering FLAT rows as bonuses would double-count it.
function formatBonusRow(row: SpellDamage): string | null {
  if (row.valueSource === "ABILITY_MODIFIER" && row.abilityRef) return `+ ${row.abilityRef}`;
  if (row.valueSource === "PROFICIENCY_BONUS") return "+ PB";
  return null;
}

// `resolved` (a spell's values in effect at its cast level) is populated
// only for cantrips -- the backend sets it to null for every levelled spell.
// For those, the base is derived from the spell's own damage rows the same
// way the backend does (see baseFromDamages). Bonus rows are always read
// from `damages` directly, regardless of where the base came from.
export function formatDamage(resolved: ResolvedUpcast | null, damages: SpellDamage[]): string | null {
  const base: DamageBase = resolved
    ? {
        dieAmount: resolved.dieAmount,
        dieType: resolved.dieType,
        flatDamage: resolved.flatDamage,
        quantityOfCasts: resolved.quantityOfCasts,
      }
    : baseFromDamages(damages);

  const basePart = formatBase(base);
  const bonusParts = damages.map(formatBonusRow).filter((part): part is string => part !== null);
  const parts = [basePart, ...bonusParts].filter((part): part is string => part !== null);

  // No dice, no flat damage and no bonus: null, never "" or a placeholder
  // dash -- mechanics data is absent for most spells until curation lands.
  return parts.length > 0 ? parts.join(" ") : null;
}

// --- Casting-time abbreviation (Task 3 ruling R3) -------------------------------

// The row shows a short abbreviation with the full label as its `title` --
// ACTION/BONUS_ACTION/REACTION collapse to a fixed letter (the amount is
// meaningless for these), MINUTE/HOUR keep the amount since rituals and
// 10-minute casts need it ("1 min", "10 min", "8 h").
export function formatCastingTimeShort(spell: SpellDTO): string {
  if (spell.castingTime === "MINUTE") return `${spell.castingTimeAmount} min`;
  if (spell.castingTime === "HOUR") return `${spell.castingTimeAmount} h`;
  const shortLabels: Record<"ACTION" | "BONUS_ACTION" | "REACTION", string> = {
    ACTION: "A",
    BONUS_ACTION: "BA",
    REACTION: "R",
  };
  return shortLabels[spell.castingTime];
}

// --- Mechanics formatting ------------------------------------------------------

function formatSigned(value: number): string {
  return value >= 0 ? `+${value}` : `${value}`;
}

// `spellcasting` is nullable: an entry whose class isn't in `book.classes`
// (A4) has no spellcasting block at all. Derived from attackRoll/saveAbility,
// not `classification` -- classification is a coarser summary of the same
// two facts and isn't needed here.
export function formatMechanics(spell: SpellDTO, spellcasting: SpellcastingValues | null): string[] {
  const parts: string[] = [];

  if (spell.attackRoll) {
    const attackBonus = spellcasting?.attackBonus ?? null;
    if (attackBonus !== null) parts.push(formatSigned(attackBonus));
  }

  if (spell.saveAbility) {
    const saveDC = spellcasting?.saveDC ?? null;
    parts.push(saveDC !== null ? `${spell.saveAbility} ${saveDC}` : spell.saveAbility);
  }

  return parts;
}

// --- Budget labels --------------------------------------------------------------

// A Sorcerer (a known caster) must never see the word "Prepared".
export function budgetLabel(budget: SpellBudget): string {
  return budget.prepared ? "Prepared" : "Known";
}

// --- Selection view grouping (Amendments A1/A3/A4, rulings R5) -----------------

export interface SelectionGroups {
  listed: SpellbookEntry[];
  unlisted: SpellbookEntry[];
  prepared: SpellbookEntry[];
  other: SpellbookEntry[];
}

// Exported for the Spell View (spells-e4 Task 4 ruling R1): a spell prepared
// through two classes is two rows (spec: "each with its own numbers"), so
// React keys and expansion-state membership must be keyed by (spell.id,
// classId), never by spell.id alone -- that would collide the two rows and
// expand them together.
export function entryKey(entry: SpellbookEntry): string {
  return `${entry.spell.id}:${entry.classId ?? "null"}`;
}

// An entry belongs to the "other" fallback group when its classId is null
// (a legacy class-less row) or isn't one of the character's own classes (a
// non-caster class entry) -- A4. Such an entry is never dropped just because
// its class is unrecognised.
function isUnrecognisedClass(entry: SpellbookEntry, knownClassIds: Set<number>): boolean {
  return entry.classId === null || !knownClassIds.has(entry.classId);
}

// `available` is the union of every selectable entry for a class, prepared
// ones included (A1) -- so the left list and the unlisted heading both
// additionally exclude already-prepared entries; the prepared pane reads
// `prepared` instead, which is the authoritative copy. `other` merges both
// source lists and de-duplicates by (spell.id, classId), since a prepared
// other-class entry appears in both.
//
// `listed`/`unlisted`/`prepared` additionally require the entry's own class
// to be recognised (not `isUnrecognisedClass`), not just that it matches
// `selectedClassId`. Without that, a `classId: null` entry would match a
// `selectedClassId` of `null` (the before-a-class-is-selected state) --
// or an unrecognised `selectedClassId` would match an entry carrying that
// same unrecognised id -- and appear in both a per-class group and `other`.
// An unrecognised-class entry belongs to `other` and nowhere else.
export function selectionGroups(spellbook: Spellbook, selectedClassId: number | null): SelectionGroups {
  const knownClassIds = new Set(spellbook.classes.map((cls) => cls.classId));
  const isForSelectedClass = (entry: SpellbookEntry) =>
    entry.classId === selectedClassId && !isUnrecognisedClass(entry, knownClassIds);

  const listed = spellbook.available.filter(
    (entry) => isForSelectedClass(entry) && !entry.unlisted && !entry.prepared,
  );
  const unlisted = spellbook.available.filter(
    (entry) => isForSelectedClass(entry) && entry.unlisted && !entry.prepared,
  );
  const prepared = spellbook.prepared.filter(isForSelectedClass);

  const otherByKey = new Map<string, SpellbookEntry>();
  for (const entry of [...spellbook.available, ...spellbook.prepared]) {
    if (isUnrecognisedClass(entry, knownClassIds)) otherByKey.set(entryKey(entry), entry);
  }

  return { listed, unlisted, prepared, other: Array.from(otherByKey.values()) };
}

// A9 / Task 5 ruling R6: true when the entry's classId is non-null AND one of
// the character's own classes. Deliberately NOT `spellcastingFor(...) ===
// null` -- a class can exist with a null spellcasting block, and that isn't
// "unlinked". This is the one definition both the "Not linked to a class"
// row marker and canPrepare read, so the two can never disagree.
export function isLinkedToClass(entry: SpellbookEntry, spellbook: Spellbook): boolean {
  return entry.classId !== null && spellbook.classes.some((cls) => cls.classId === entry.classId);
}

// The PUT route requires a class the character actually casts through (A4) --
// an entry with no classId, or one not in `spellbook.classes`, can't be
// prepared from here even though it must still be shown and unpreparable.
export function canPrepare(entry: SpellbookEntry, spellbook: Spellbook): boolean {
  return isLinkedToClass(entry, spellbook);
}

// --- Selection view counters and wording (spells-e4 Task 5) ----------------------

export interface BudgetCounterValue {
  value: string;
  over: boolean;
}

export interface BudgetCounters {
  // "Prepared"/"Known" from budgetLabel; null when the budget -- and so the
  // class kind -- is unknown.
  caption: string | null;
  cantrips: BudgetCounterValue;
  spells: BudgetCounterValue;
}

function counterValue(count: number, max: number | null): BudgetCounterValue {
  if (max === null) return { value: `${count} / —`, over: false };
  return { value: `${count} / ${max}`, over: count > max };
}

// R3: the counts are the server's own (A8) -- never the rendered rows. A null
// budget (homebrew, no seeded rows) reads "— / —" for both counters: the spec
// says the counter "never guesses a number", and that includes the count
// half, which would sit above a "—" it can't be compared to. This is a
// deliberate exception to the plan's general no-placeholder-dash rule.
// Counters inform, they don't enforce: `over` only drives a warning colour.
export function budgetCounters(cls: SpellbookClass): BudgetCounters {
  const { budget } = cls;
  if (budget === null) {
    const unknown = { value: "— / —", over: false };
    return { caption: null, cantrips: unknown, spells: unknown };
  }
  return {
    caption: budgetLabel(budget),
    cantrips: counterValue(cls.preparedCantrips, budget.maxCantrips),
    spells: counterValue(cls.preparedSpells, budget.maxSpells),
  };
}

// R4: the right column's heading follows the class kind -- a hard-coded
// "Prepared" would break the Sorcerer rule on every known caster's screen.
// Neutral when the kind is unknown.
export function chosenHeading(budget: SpellBudget | null): string {
  return budget ? budgetLabel(budget) : "Chosen spells";
}

// R4: screen-reader users hear the arrows' names, so those follow the class
// kind too. Neutral Add/Remove when the kind is unknown (null budget), for
// the same reason chosenHeading is neutral there.
export function actionLabel(
  budget: SpellBudget | null,
  direction: "prepare" | "unprepare",
  spellName: string,
): string {
  const verbs = budget === null ? ["Add", "Remove"] : budget.prepared ? ["Prepare", "Unprepare"] : ["Learn", "Forget"];
  return `${direction === "prepare" ? verbs[0] : verbs[1]} ${spellName}`;
}

// R5: another `prepared` entry for the same spell through a DIFFERENT class
// (a class-less legacy row counts as different). Runs against the payload
// already in memory -- no extra request. `available` is ignored: an
// unprepared entry holds no budget slot.
export function preparedThroughOtherClass(
  spellbook: Spellbook,
  spellId: number,
  classId: number,
): SpellbookEntry | null {
  return spellbook.prepared.find((entry) => entry.spell.id === spellId && entry.classId !== classId) ?? null;
}

// R5: the confirmation names the other class -- or says "without a class
// link", never "null" -- and says a second slot is spent (spec).
//
// Review F1: the existing holding is ALWAYS "chosen", never described in
// the other class's own vocabulary. "already prepared through Wizard" would
// show "prepared" to a Sorcerer who has the Sorcerer selected, breaking R4;
// "chosen" is still accurate for a Wizard, since a prepared spell is a
// chosen one. Only the second sentence's verb varies, following the
// SELECTED class: a known caster reads "Learning", not "Preparing".
export function duplicatePrepareMessage(other: SpellbookEntry, selectedBudget: SpellBudget | null): string {
  const where = other.className !== null ? `through ${other.className}` : "without a class link";
  const verb = selectedBudget === null ? "Adding" : selectedBudget.prepared ? "Preparing" : "Learning";
  return `${other.spell.name} is already chosen ${where}. ${verb} it again uses a second slot of your spell budget.`;
}

// --- Change trail (A5) -----------------------------------------------------------

function defaultDateFormat(iso: string): string {
  return new Date(iso).toLocaleDateString();
}

// Never "Unknown", never an empty placeholder: a null changedByName still
// reads as "someone else", and a null changedAt just drops the date rather
// than printing one. The owner is never told they changed their own spell --
// that's `!changedByNonOwner`, which returns null here.
export function trailLabel(
  entry: SpellbookEntry,
  formatDate: (iso: string) => string = defaultDateFormat,
): string | null {
  if (!entry.changedByNonOwner) return null;

  const who = entry.changedByName ?? "someone else";
  const datePart = entry.changedAt !== null ? ` · ${formatDate(entry.changedAt)}` : "";
  return `Changed by ${who}${datePart}`;
}

// --- Spell View rules (spells-e4 Task 4) ----------------------------------------

// R2: the DC/ToHit shown on a row are those of the class the spell was
// prepared through, not a class selected elsewhere -- the Spell View has no
// selected class. Null for a classId of null or one that isn't in
// spellbook.classes (A4); formatMechanics already degrades gracefully for
// that, same as it does for an unrecognised class in the Selection view.
export function spellcastingFor(entry: SpellbookEntry, spellbook: Spellbook): SpellcastingValues | null {
  return spellbook.classes.find((cls) => cls.classId === entry.classId)?.spellcasting ?? null;
}

// R3: the Spell View has no selected class, so the cantrip header sums every
// class's budget from the server's counts (A8) -- never from the rendered
// rows, since those are filtered and the budget isn't. When no class has a
// non-null maxCantrips (all homebrew or unseeded), render the count alone:
// no "/ null", no "/ 0".
export function cantripHeader(spellbook: Spellbook): string {
  const count = spellbook.classes.reduce((sum, cls) => sum + cls.preparedCantrips, 0);
  const maxes = spellbook.classes
    .map((cls) => cls.budget?.maxCantrips)
    .filter((max): max is number => max !== null && max !== undefined);

  if (maxes.length === 0) return `Cantrips · ${count}`;
  const max = maxes.reduce((sum, m) => sum + m, 0);
  return `Cantrips · ${count} / ${max}`;
}

// R5: pluralise a slot count -- "1 slot", "2 slots".
export function formatSlotCount(n: number): string {
  return `${n} slot${n === 1 ? "" : "s"}`;
}

// R7: level-segment headers read "Cantrips", "Level 1", "Level 2"... --
// distinct from formatSpellLevel's "Cantrip"/"Lvl N", which serves the
// filter dropdown instead.
export function spellLevelHeading(level: number): string {
  return level === 0 ? "Cantrips" : `Level ${level}`;
}

// R4/R5: Pact Magic is a slot-pool summary line, not a spell container --
// Warlock spells stay in their ordinary level segments. Null when the
// character has no pact slots, so the view renders no empty group for it.
export function pactMagicLabel(slots: SpellSlots): string | null {
  if (slots.pactSlots === null) return null;
  return `Pact Magic · ${formatSlotCount(slots.pactSlots)} (Level ${slots.pactSlotLevel})`;
}

// --- The modal and the four buttons (spells-e4 Task 6) ---------------------------

// Each battle-view segment opens the modal pre-filtered to its casting time.
// ActionType has FREE_ACTION but CastingTime doesn't, and MINUTE/HOUR spells
// belong to no segment at all -- so Free Action opens unfiltered, which is the
// only entry point those spells have.
export function castingTimeFor(actionType: ActionType): CastingTime | null {
  return actionType === "FREE_ACTION" ? null : actionType;
}

// R3: whether the four segments show their Spells button. The caster rule is
// the server's (`spellbook.caster`) and is never re-derived here. While the
// flag is unknown: loading hides the buttons (no flash in and out), but an
// error SHOWS them -- the modal is where the error and its Retry live, and
// hiding the buttons on a transient failure would silently remove spell
// access.
//
// I1: also shows for a non-caster with at least one granted row -- the
// Tiefling-Barbarian/Magic-Initiate scenario, where `caster` is false (no
// class spellcasting) but the character still has spells to cast/use through
// a species or feat grant. Gating on `caster` alone made those grants
// unreachable: the modal that renders them (SpellsModal -> SpellView's
// Granted section, and SpellSelectionView's) was never openable.
export function showSpellsButton(loading: boolean, error: string | null, spellbook: Spellbook | null): boolean {
  if (loading) return false;
  if (error !== null) return true;
  if (spellbook === null) return false;
  return spellbook.caster === true || grantedRows(spellbook).length > 0;
}

// R6: the Selection view's class. Defaults to the first of the character's
// classes, and after every (re)load an id that's no longer one of them resets
// to the first, or null when there are none. Before the spellbook has loaded
// there's nothing to check against, so the current value is kept.
export function resolveSelectedClassId(spellbook: Spellbook | null, current: number | null): number | null {
  if (spellbook === null) return current;
  if (current !== null && spellbook.classes.some((cls) => cls.classId === current)) return current;
  return spellbook.classes[0]?.classId ?? null;
}

// R7: the Selection pane's empty state, naming the class. Only when the
// selected class has nothing in the UNFILTERED payload -- a filter that hides
// everything isn't "the DM authored nothing". Checked against selectionGroups'
// listed, unlisted AND prepared groups: listed/unlisted exclude prepared
// entries (A1), so a class whose every spell is already prepared would
// otherwise be told its DM put nothing on a list. The not-linked `other`
// group is deliberately ignored -- it belongs to no class.
export function emptyClassMessage(spellbook: Spellbook, selectedClassId: number | null): string | null {
  const selectedClass = spellbook.classes.find((cls) => cls.classId === selectedClassId);
  if (!selectedClass) return null;
  const groups = selectionGroups(spellbook, selectedClass.classId);
  if (groups.listed.length > 0 || groups.unlisted.length > 0 || groups.prepared.length > 0) return null;
  return `Your DM hasn't put any ${selectedClass.className} spells on a spell list yet.`;
}

// --- Granted spells (E2 sheet-parity Task 9) --------------------------------

// `granted` is optional on the wire (older payloads); every reader below
// goes through this so "no granted array at all" and "an empty one" behave
// identically -- neither is an error state.
function grantedRows(spellbook: Spellbook): GrantedSpell[] {
  return spellbook.granted ?? [];
}

export function grantedByAccessType(spellbook: Spellbook, accessType: SpellAccessType): GrantedSpell[] {
  return grantedRows(spellbook).filter((row) => row.accessType === accessType);
}

// The right column ("Chosen"/"Prepared") shows these ALONGSIDE the ordinary
// prepared SpellbookEntry list (spec: "also shown in the prepared list") --
// they never sit IN `spellbook.prepared` itself (a granted spell isn't a
// list-backed SpellbookEntry, it has no SpellDTO to carry), so they can't be
// merged into that array. Keeping them a separate rendering source is also
// exactly why they cost nothing against preparedCantrips/preparedSpells --
// those counts come from the server (SpellbookClass), never recomputed from
// what's rendered, so an ALWAYS_PREPARED row was never eligible to inflate
// them in the first place.
export function alwaysPreparedGranted(spellbook: Spellbook): GrantedSpell[] {
  return grantedByAccessType(spellbook, "ALWAYS_PREPARED");
}

// The spell ids an EXPANDED_LIST grant makes selectable -- the Available
// list badges an entry whose spell.id is in this set (its underlying
// SpellbookEntry is unaffected; the badge is purely informational, spec:
// "badged ... in the available list when their spell appears there").
export function expandedListSpellIds(spellbook: Spellbook): Set<number> {
  return new Set(grantedByAccessType(spellbook, "EXPANDED_LIST").map((row) => row.spellId));
}

// R9 (Task 9's own): the Granted section's per-row identity. spellEffectId
// alone isn't unique across a repeatable feat's two copies (same effect,
// different characterFeatId) -- mirrors useUseState's own key scheme so a
// row's React key and its use-counter key agree. B3a P4: a picked row is
// keyed by its pick, in a prefix of its own, never by its spell id (the same
// spell can sit in several rows).
export function grantedRowKey(row: GrantedSpell): string {
  if (row.spellEffectId != null) return `effect-${row.spellEffectId}:${row.characterFeatId ?? ""}`;
  if (row.characterPickId != null) return `pick-${row.characterPickId}`;
  return `featpick-${row.characterFeatPickId}`;
}
