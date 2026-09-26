import { ActionDTO, ActionType, DamageScalingRowDTO, DamageType, Die, ValueSource } from "@/types/ClassesTypes";
import {
  ARMOR_CLASSIFICATION_LABELS,
  ARMOR_TYPE_LABELS,
  ArmorStatsDTO,
  CatalogItemDTO,
  ITEM_CATEGORY_LABELS,
  ITEM_TYPE_LABELS,
  WEAPON_PROPERTY_LABELS,
  WEAPON_TYPE_LABELS,
  WeaponStatsDTO,
} from "@/types/InventoryTypes";
// E2 sheet-parity Task 9: the same scaling math Task 2 built for a Feature's
// damage rows applies verbatim to an action's own DamageDTO.scalingRows --
// reused rather than reimplemented. Importing across pages/CharacterSheet
// into pages/Inventory is already an established pattern here (spellsUtils
// and ActionSegment cross-import the other way).
import { resolveScaledDamage } from "@/pages/CharacterSheet/BattleView/useFormula";

export const ACTION_TYPE_LABELS: Record<ActionType, string> = {
  ACTION: "Action",
  BONUS_ACTION: "Bonus action",
  REACTION: "Reaction",
  FREE_ACTION: "Free action",
};

export function formatNumber(n: number): string {
  return String(Number(n.toFixed(2)));
}

export function formatGp(value: number | null): string | null {
  return value === null ? null : `${formatNumber(value)} gp`;
}

export function formatWeight(weight: number | null): string | null {
  return weight === null ? null : `${formatNumber(weight)} lb`;
}

export function formatModifier(n: number): string {
  return n < 0 ? `${n}` : `+${n}`;
}

// "" when no dice are rolled (die NONE or amount 0).
export function formatDice(die: Die, amount: number): string {
  return die === "NONE" || amount === 0 ? "" : `${amount}${die.toLowerCase()}`;
}

interface DamageLike {
  die: Die;
  amount: number;
  baseDamage: number | null;
  damageType: DamageType;
  // E2 sheet-parity Task 9. Both optional: the item catalog's own display
  // (no character context) never sets either, and formatDamage/formatDamages
  // behave exactly as before Task 9 when they're absent.
  valueSource?: ValueSource;
  scalingRows?: DamageScalingRowDTO[];
}

// `levelBasis` is the sheet-only ingredient (AttackRow passes
// levelBasisFor(row, classes, totalLevel); the item catalog's own display
// never has a character to resolve one against, so it stays undefined
// there). Two independent things read it:
//  - `scalingRows` (Sneak-Attack-style rows): resolved via Task 2's
//    resolveScaledDamage, same as a Feature's own damage scaling. Skipped
//    entirely when levelBasis is undefined -- the row renders its base
//    amount/die/baseDamage unchanged, exactly as before this task.
//  - `valueSource: "LEVEL"`: the row's flat bonus IS the character's level,
//    not baseDamage (baseDamage is meaningless/unset for a LEVEL row) --
//    rendered "+<levelBasis>" when a basis is known, or the bare label
//    "level" in the no-character item-catalog context (pinned by
//    itemFormat.test.ts). ABILITY_MODIFIER/PROFICIENCY_BONUS/FLAT rows are
//    untouched by this branch -- their baseDamage already carries the
//    resolved number, same as before Task 9.
export function formatDamage(damage: DamageLike, levelBasis?: number): string {
  let die = damage.die;
  let amount = damage.amount;
  let baseDamage = damage.baseDamage;

  if (levelBasis !== undefined && damage.scalingRows && damage.scalingRows.length > 0) {
    const resolved = resolveScaledDamage({ amount, die, flatDamage: baseDamage }, damage.scalingRows, levelBasis);
    amount = resolved.amount;
    die = resolved.die ?? die;
    baseDamage = resolved.flatDamage;
  }

  const dice = formatDice(die, amount);

  let amountText: string;
  if (damage.valueSource === "LEVEL") {
    // F2: with dice present, match FLAT's own spacing ("1d6 + 5", sign and
    // number separated) rather than "1d6 +5" -- the bare no-dice case
    // ("+5"/"level") is untouched, same as FLAT's own bare-number case.
    if (levelBasis === undefined) {
      amountText = dice ? `${dice} level` : "level";
    } else {
      amountText = dice ? `${dice} + ${levelBasis}` : `+${levelBasis}`;
    }
  } else {
    const flat = baseDamage ?? 0;
    if (!dice) amountText = String(flat);
    else if (flat === 0) amountText = dice;
    else amountText = `${dice} ${flat < 0 ? "-" : "+"} ${Math.abs(flat)}`;
  }

  return `${amountText} ${damage.damageType.toLowerCase()}`;
}

export function formatDamages(damages: DamageLike[], levelBasis?: number): string {
  return damages.length === 0 ? "no damage" : damages.map((d) => formatDamage(d, levelBasis)).join(" + ");
}

export function formatRange(normal: number | null, long: number | null): string | null {
  if (normal === null) return null;
  return long === null ? `${normal} ft` : `${normal}/${long} ft`;
}

export function formatArmorSummary(armor: ArmorStatsDTO): string {
  let ac = `AC ${armor.baseAC}`;
  if (armor.flatBonus > 0) ac += ` + ${armor.flatBonus}`;
  if (armor.flatBonus < 0) ac += ` - ${Math.abs(armor.flatBonus)}`;
  if (armor.ability) {
    ac += ` + ${armor.ability}`;
    if (armor.maxAbilityBonus !== null) ac += ` (max ${armor.maxAbilityBonus})`;
  }
  const parts = [ac];
  if (armor.strRequirement !== null) parts.push(`STR ${armor.strRequirement}`);
  if (armor.stealthDisadvantage) parts.push("Stealth disadvantage");
  return parts.join(" · ");
}

export function formatVersatile(weapon: WeaponStatsDTO): string | null {
  if (weapon.versatileDie === null || weapon.versatileAmount === null) return null;
  return formatDice(weapon.versatileDie, weapon.versatileAmount) || String(weapon.versatileAmount);
}

export function formatWeaponSummary(weapon: WeaponStatsDTO): string {
  const parts = [formatDamages(weapon.damages)];
  const versatile = formatVersatile(weapon);
  if (versatile) parts.push(`Versatile (${versatile})`);
  const properties = weapon.properties
    .filter((p) => !(versatile && p === "VERSATILE"))
    .map((p) => WEAPON_PROPERTY_LABELS[p]);
  if (properties.length > 0) parts.push(properties.join(", "));
  const range = formatRange(weapon.normalRange, weapon.longRange);
  if (range) parts.push(`Range ${range}`);
  return parts.join(" · ");
}

// A thrown melee weapon's generated attack keeps melee range; its throwing
// range only lives on the item (contract §6.4).
export function formatActionRange(
  action: ActionDTO,
  weapon?: WeaponStatsDTO | null,
): string | null {
  if (action.range === null) return null;
  const base = `${action.range} ft`;
  if (
    weapon &&
    !weapon.ranged &&
    weapon.properties.includes("THROWN") &&
    weapon.normalRange !== null
  ) {
    return `${base} · thrown ${formatRange(weapon.normalRange, weapon.longRange)}`;
  }
  return base;
}

export function formatAttackDetails(
  action: ActionDTO,
  weapon?: WeaponStatsDTO | null,
): string {
  const ability = action.mainAbility ?? "—";
  const parts = [
    action.attackModifier === null
      ? ability
      : `${ability} ${formatModifier(action.attackModifier)}`,
  ];
  const range = formatActionRange(action, weapon);
  if (range) parts.push(range);
  parts.push(formatDamages(action.damages));
  if (action.durationAmount !== null && action.durationUnit !== null) {
    parts.push(`${action.durationAmount} ${action.durationUnit.toLowerCase()}`);
  }
  return parts.join(" · ");
}

export const WEAPON_GROUPS = [
  "Simple melee",
  "Simple ranged",
  "Martial melee",
  "Martial ranged",
];

export function weaponGroupLabel(martial: boolean, ranged: boolean): string {
  return `${martial ? "Martial" : "Simple"} ${ranged ? "ranged" : "melee"}`;
}

export function itemKindLabel(item: CatalogItemDTO): string {
  const category = ITEM_CATEGORY_LABELS[item.category];
  if (item.armor) {
    return `${category} · ${ARMOR_TYPE_LABELS[item.armor.armorType]} · ${ARMOR_CLASSIFICATION_LABELS[item.armor.classification]}`;
  }
  if (item.weapon) {
    return `${category} · ${WEAPON_TYPE_LABELS[item.weapon.weaponType]} · ${weaponGroupLabel(item.weapon.martial, item.weapon.ranged)}`;
  }
  return item.itemType ? `${category} · ${ITEM_TYPE_LABELS[item.itemType]}` : category;
}
