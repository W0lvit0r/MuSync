import { ReactNode } from "react";
import { EffectLookups } from "@/pages/DmSpace/effectUtils";
import {
  ArmorStatsDTO,
  CatalogItemDTO,
  WEAPON_MASTERY_LABELS,
  WEAPON_PROPERTY_LABELS,
  WeaponStatsDTO,
} from "@/types/InventoryTypes";
import ItemAbilitiesView from "./ItemAbilitiesView";
import { AttunementBadge, RarityBadge } from "./ItemBadges";
import {
  formatDamages,
  formatGp,
  formatModifier,
  formatRange,
  formatVersatile,
  formatWeight,
  itemKindLabel,
} from "./itemFormat";

interface ItemDetailsBodyProps {
  item: CatalogItemDTO;
  attuned?: boolean;
  lookups: EffectLookups;
  // The DM editor renders its own abilities section instead.
  showAbilities?: boolean;
}

export default function ItemDetailsBody({
  item,
  attuned,
  lookups,
  showAbilities = true,
}: ItemDetailsBodyProps) {
  const facts = [formatGp(item.value), formatWeight(item.weight)].filter(
    (fact): fact is string => fact !== null,
  );

  return (
    <div className="flex flex-col gap-3">
      <div>
        <p className="text-xs text-gray-500">{itemKindLabel(item)}</p>
        <div className="mt-1 flex flex-wrap items-center gap-2">
          <RarityBadge rarity={item.rarity} />
          {item.isAttunable && <AttunementBadge />}
          {facts.length > 0 && <span className="text-xs text-gray-400">{facts.join(" · ")}</span>}
        </div>
      </div>
      {item.description && (
        <p className="whitespace-pre-line text-sm text-gray-400">{item.description}</p>
      )}
      {item.armor && <ArmorStats armor={item.armor} />}
      {item.weapon && <WeaponStats weapon={item.weapon} />}
      {showAbilities && <ItemAbilitiesView item={item} attuned={attuned} lookups={lookups} />}
    </div>
  );
}

function StatList({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div role="list" aria-label={label} className="flex flex-col gap-1 border border-[#1E1E1E] p-3">
      {children}
    </div>
  );
}

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <div role="listitem" className="flex justify-between gap-4 text-xs">
      <span className="text-gray-500">{label}</span>
      <span className="text-right text-gray-300">{value}</span>
    </div>
  );
}

function ArmorStats({ armor }: { armor: ArmorStatsDTO }) {
  const ability = armor.ability
    ? `${armor.ability} (${armor.maxAbilityBonus === null ? "no cap" : `max ${armor.maxAbilityBonus}`})`
    : "None";
  return (
    <StatList label="Armor stats">
      <Stat label="Base AC" value={String(armor.baseAC)} />
      <Stat label="Ability" value={ability} />
      <Stat label="Flat bonus" value={formatModifier(armor.flatBonus)} />
      <Stat
        label="STR requirement"
        value={armor.strRequirement === null ? "None" : String(armor.strRequirement)}
      />
      <Stat label="Stealth" value={armor.stealthDisadvantage ? "Disadvantage" : "—"} />
    </StatList>
  );
}

function WeaponStats({ weapon }: { weapon: WeaponStatsDTO }) {
  const properties = weapon.properties.map((p) => WEAPON_PROPERTY_LABELS[p]).join(", ");
  return (
    <StatList label="Weapon stats">
      <Stat label="Attack ability" value={weapon.attackAbility} />
      <Stat label="Attack modifier" value={formatModifier(weapon.attackModifier)} />
      <Stat label="Damage" value={formatDamages(weapon.damages)} />
      <Stat label="Versatile" value={formatVersatile(weapon) ?? "—"} />
      <Stat label="Properties" value={properties || "None"} />
      <Stat label="Range" value={formatRange(weapon.normalRange, weapon.longRange) ?? "Melee"} />
      <Stat
        label="Mastery"
        value={weapon.mastery === null ? "—" : WEAPON_MASTERY_LABELS[weapon.mastery]}
      />
    </StatList>
  );
}
