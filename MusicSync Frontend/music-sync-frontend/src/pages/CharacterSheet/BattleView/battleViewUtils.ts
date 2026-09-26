import { ACTION_TYPES, ActionType, RegainAt, UsesSource, UseRowDTO } from "@/types/ClassesTypes";
import { CharacterActionDTO, InventoryItemDTO, WeaponStatsDTO } from "@/types/InventoryTypes";
import { Ability, CharacterDTO, ClassDTO, ModifiedValueDTO } from "@/types/CharacterSheetTypes";
import { featureCounterKey } from "@/hooks/useUseState";
import { abilityModifier } from "@/pages/CharacterSheet/abilitiesSavingThrowsUtils";
import { modifiedValue } from "@/pages/CharacterSheet/modifiedValueUtils";
import { levelBasisFor, resolveMaxUses } from "./useFormula";

// --- Shapes the components consume -----------------------------------------

// A top-level row plus any of its own sub-entries. "Has sub-entries" means
// another row in the same list names this row's action as its
// parentActionId -- see buildActionTree.
export interface BattleActionNode {
  row: CharacterActionDTO;
  children: CharacterActionDTO[];
}

export type BattleSubsection = "ATTACKS" | "ABILITIES" | "ITEMS";

export interface BattleViewSegment {
  actionType: ActionType;
  // Weapon attacks, deduped by catalog item. Flat -- attacks don't nest.
  attacks: CharacterActionDTO[];
  // FEATURE rows, nested under their parent action.
  abilities: BattleActionNode[];
  // ITEM rows that are not weapon attacks, nested under their parent action.
  items: BattleActionNode[];
}

// One Feature's shared use-pool. A Feature can grant several actions (even
// across action types), each its own CharacterActionDTO row, but they all
// draw from the same maxUses -- group them so a use-counter reads the pool
// once rather than once per row.
//
// E2 sheet-parity Task 8: also carries the raw uses-formula fields (Task 2's
// resolveMaxUses/levelBasisFor resolve these into an actual number -- that
// needs a levelBasis and an ability-modifier function this pure grouping
// utility doesn't have, so it only carries the ingredients through) plus
// characterFeatId and featureUsed, both needed by useUseState's seed.
export interface FeatureUseGroup {
  featureId: number;
  featureName: string | null;
  featureMaxUses: number | null;
  featureRegainAt: RegainAt | null;
  characterFeatId: number | null;
  featureUsed: number | null;
  // C1: unprefixed, matching the wire field names on CharacterActionDTO
  // (usesSource/usesFlat/usesAbility/usesPerLevelMultiplier/useRows) and
  // UsesFormulaFields' own shape -- see the DTO's field-doc comment.
  usesSource: UsesSource | null;
  usesFlat: number | null;
  usesAbility: Ability | null;
  usesPerLevelMultiplier: number | null;
  useRows: UseRowDTO[] | null;
  rows: CharacterActionDTO[];
}

// --- Visibility --------------------------------------------------------------

// requiresAttunement is always false on FEATURE rows (ActionDTO's comment:
// "Item actions only; always false for class Feature actions."), so this
// only ever hides ITEM rows.
export function isAttunementBlocked(
  row: CharacterActionDTO,
  entriesById: Map<number, InventoryItemDTO>,
): boolean {
  if (!row.action.requiresAttunement) return false;
  if (row.inventoryEntryId === null) return false;
  const entry = entriesById.get(row.inventoryEntryId);
  if (!entry) return false;
  return !entry.attuned;
}

export function filterVisibleActions(
  actions: CharacterActionDTO[],
  entriesById: Map<number, InventoryItemDTO>,
): CharacterActionDTO[] {
  return actions.filter((row) => !isAttunementBlocked(row, entriesById));
}

// --- Splitting by action type ------------------------------------------------

export function groupActionsByType(
  actions: CharacterActionDTO[],
): Record<ActionType, CharacterActionDTO[]> {
  const buckets = Object.fromEntries(
    ACTION_TYPES.map((type) => [type, [] as CharacterActionDTO[]]),
  ) as Record<ActionType, CharacterActionDTO[]>;
  for (const row of actions) {
    buckets[row.action.actionType].push(row);
  }
  return buckets;
}

// --- Routing to subsections --------------------------------------------------

// FEATURE rows are always Abilities; ITEM rows are Attacks when the action
// is the item's generated weapon attack, Items otherwise.
export function routeToSubsection(row: CharacterActionDTO): BattleSubsection {
  if (row.sourceType === "FEATURE") return "ABILITIES";
  return row.action.weaponAttack ? "ATTACKS" : "ITEMS";
}

// --- Dedupe attacks by catalog item ------------------------------------------

// The backend returns one row per inventory entry, so two copies of the same
// weapon produce two identical attack rows. Collapse to the first
// occurrence per catalog item.
export function dedupeAttacksByCatalogItem(
  rows: CharacterActionDTO[],
): CharacterActionDTO[] {
  const seen = new Set<number | string>();
  const result: CharacterActionDTO[] = [];
  for (const row of rows) {
    const key = row.catalogItemId ?? `no-catalog-item-${row.action.id}`;
    if (seen.has(key)) continue;
    seen.add(key);
    result.push(row);
  }
  return result;
}

// --- Nesting sub-entries under their parent ----------------------------------

// Identity of the "source" a row's action belongs to: an inventory entry
// for ITEM rows, or a Feature occurrence (its class entry) for FEATURE
// rows. parentActionId is only meaningful among actions from the same
// source -- mirrors what the old CharacterActionsPanel did with
// inventoryEntryId, generalized to cover FEATURE rows too.
function sourceKey(row: CharacterActionDTO): string {
  return row.sourceType === "ITEM"
    ? `ITEM-${row.inventoryEntryId}`
    : `FEATURE-${row.featureId}-${row.classEntryId}-${row.characterFeatId ?? ""}`;
}

// Unique per row within one character's list; also the React key.
export function rowKey(row: CharacterActionDTO): string {
  return `${sourceKey(row)}-${row.action.id}`;
}

// A row is top-level unless its parentActionId names another row's action
// from the same source in this same list. A parentActionId that is null,
// or points outside the list, leaves the row top-level.
export function buildActionTree(rows: CharacterActionDTO[]): BattleActionNode[] {
  const present = new Set(rows.map(rowKey));

  const isTopLevel = (row: CharacterActionDTO): boolean => {
    if (row.action.parentActionId === null) return true;
    const parentKey = `${sourceKey(row)}-${row.action.parentActionId}`;
    return !present.has(parentKey);
  };

  return rows.filter(isTopLevel).map((row) => ({
    row,
    children: rows.filter(
      (candidate) =>
        sourceKey(candidate) === sourceKey(row) &&
        candidate.action.parentActionId === row.action.id,
    ),
  }));
}

// --- Feature grouping for use-counters ---------------------------------------

// Group FEATURE rows by (featureId, characterFeatId). One Feature can grant
// several actions (even of different action types), but a two-use Feature
// must still show as a two-use pool, not two uses per action it grants --
// and the key is per (featureId, characterFeatId), not featureId alone,
// because a repeatable feat's two copies (feats F1) grant the SAME
// Feature (same featureId) through two different character_feats rows, and
// must spend and rest independently. The key is built with useUseState's own
// featureCounterKey, the same string this Map's grouping and the hook's
// spend/refund/rest all key off of -- there is only one key scheme for a
// Feature counter, defined once, in one place.
export function groupFeatureRowsByFeatureId(
  actions: CharacterActionDTO[],
): Map<string, FeatureUseGroup> {
  const groups = new Map<string, FeatureUseGroup>();
  for (const row of actions) {
    if (row.sourceType !== "FEATURE" || row.featureId === null) continue;
    const characterFeatId = row.characterFeatId ?? null;
    const key = featureCounterKey(row.featureId, characterFeatId);
    const existing = groups.get(key);
    if (existing) {
      existing.rows.push(row);
    } else {
      groups.set(key, {
        featureId: row.featureId,
        featureName: row.featureName,
        featureMaxUses: row.featureMaxUses,
        featureRegainAt: row.featureRegainAt,
        characterFeatId,
        featureUsed: row.featureUsed ?? null,
        usesSource: row.usesSource ?? null,
        usesFlat: row.usesFlat ?? null,
        usesAbility: row.usesAbility ?? null,
        usesPerLevelMultiplier: row.usesPerLevelMultiplier ?? null,
        useRows: row.useRows ?? null,
        rows: [row],
      });
    }
  }
  return groups;
}

// --- Which row shows a Feature's use-counter ---------------------------------

// A Feature yields one CharacterActionDTO row per action it grants, and
// featureMaxUses repeats identically on every one of them -- rendering a
// hexagon counter off row.featureMaxUses per row would draw a two-use
// Feature's counters two, three, however-many-actions-it-grants times over.
// Pooling is a whole-subsection concern, not a single-row one: walk every
// row in the subsection's tree (top-level and nested), group by featureId
// with groupFeatureRowsByFeatureId, and designate only the first row of
// each group -- in traversal order -- as the one that draws the counter.
export function selectFeatureUseCounterRows(
  nodes: BattleActionNode[],
): Set<CharacterActionDTO> {
  const flatRows: CharacterActionDTO[] = [];
  for (const node of nodes) {
    flatRows.push(node.row, ...node.children);
  }

  const groups = groupFeatureRowsByFeatureId(flatRows);
  const shown = new Set<CharacterActionDTO>();
  for (const group of groups.values()) {
    shown.add(group.rows[0]);
  }
  return shown;
}

// --- Resolving a Feature's actual max uses (Task 8) --------------------------

// levelBasisFor's totalLevel argument -- a class/subclass row uses its own
// class entry's level instead, but a species/feat/item row (no
// classEntryId) falls back to this sum.
export function totalCharacterLevel(classes: ClassDTO[]): number {
  return classes.reduce((sum, cls) => sum + cls.level, 0);
}

type AbilityScores = Pick<
  CharacterDTO,
  "strength" | "dexterity" | "constitution" | "intelligence" | "wisdom" | "charisma"
>;

const ABILITY_SCORE_FIELDS: Record<Ability, keyof AbilityScores> = {
  STR: "strength",
  DEX: "dexterity",
  CON: "constitution",
  INT: "intelligence",
  WIS: "wisdom",
  CHA: "charisma",
};

// Adapts the character's ability scores into the `(a: Ability) => number`
// shape resolveMaxUses expects. Reuses the sheet's own abilityModifier
// (MUSYNC-104: the DTO only carries raw scores, the modifier is always
// computed client-side) over the CALCULATED score (Modifications already
// applied, same as AbilitiesSavingThrows renders) -- never a raw import
// value. A score never imported for this character (null) reads as
// modifier 0, matching resolveMaxUses' own floor behavior rather than
// propagating a "missing" state into a use-counter.
export function abilityModifierFromCharacter(character: AbilityScores): (ability: Ability) => number {
  return (ability: Ability) => {
    const score: ModifiedValueDTO | null = character[ABILITY_SCORE_FIELDS[ability]];
    const value = modifiedValue(score);
    return value === null ? 0 : abilityModifier(value);
  };
}

// The one place a Feature's formula fields turn into an actual number (or
// null/undefined -- see useFormula's resolveMaxUses for what those mean).
// Keyed the same way groupFeatureRowsByFeatureId groups (featureCounterKey),
// so a caller can look a row's resolved max up by the same key it uses for
// useUseState's usedFor/spend/refund.
export function resolveFeatureMaxUsesByKey(
  actions: CharacterActionDTO[],
  classes: ClassDTO[],
  totalLevel: number,
  abilityModifierFn: (ability: Ability) => number,
): Map<string, number | null | undefined> {
  const groups = groupFeatureRowsByFeatureId(actions);
  const result = new Map<string, number | null | undefined>();
  for (const [key, group] of groups) {
    const levelBasis = levelBasisFor(group.rows[0], classes, totalLevel);
    const max = resolveMaxUses(
      {
        usesSource: group.usesSource,
        usesFlat: group.usesFlat,
        usesAbility: group.usesAbility,
        usesPerLevelMultiplier: group.usesPerLevelMultiplier,
        useRows: group.useRows,
      },
      levelBasis,
      abilityModifierFn,
    );
    result.set(key, max);
  }
  return result;
}

// --- Resolving an attack row's weapon -----------------------------------------

// The weapon behind an attack row lives on its inventory entry, not on the
// action itself. inventoryEntryId is nullable on the wire (BE-4), so this
// must not assume it resolves to anything.
export function resolveWeaponForAttackRow(
  row: CharacterActionDTO,
  entriesById: Map<number, InventoryItemDTO>,
): WeaponStatsDTO | null {
  if (row.inventoryEntryId === null) return null;
  return entriesById.get(row.inventoryEntryId)?.catalogItem.weapon ?? null;
}

// --- The "no class abilities yet" hint -----------------------------------------

// True when the character has classes but none is linked to a class
// (global or campaign) -- then no class can supply abilities.
export function hasClassesWithoutClassLink(classes: { classId: number | null }[]): boolean {
  return classes.length > 0 && classes.every((c) => c.classId === null);
}

// --- Putting it together -----------------------------------------------------

// The full pipeline: hide attunement-blocked rows, split by action type,
// route each row to its subsection, dedupe attacks, and nest sub-entries.
// Always returns all four segments, in ACTION_TYPES order, even when a
// segment is entirely empty -- its header still renders.
export function buildBattleViewSegments(
  actions: CharacterActionDTO[],
  entriesById: Map<number, InventoryItemDTO>,
): BattleViewSegment[] {
  const visible = filterVisibleActions(actions, entriesById);
  const byType = groupActionsByType(visible);

  return ACTION_TYPES.map((actionType) => {
    const rows = byType[actionType];
    const attacks: CharacterActionDTO[] = [];
    const abilityRows: CharacterActionDTO[] = [];
    const itemRows: CharacterActionDTO[] = [];

    for (const row of rows) {
      const subsection = routeToSubsection(row);
      if (subsection === "ATTACKS") attacks.push(row);
      else if (subsection === "ABILITIES") abilityRows.push(row);
      else itemRows.push(row);
    }

    return {
      actionType,
      attacks: dedupeAttacksByCatalogItem(attacks),
      abilities: buildActionTree(abilityRows),
      items: buildActionTree(itemRows),
    };
  });
}
