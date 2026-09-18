import {
  DAMAGE_TYPES,
  DamageType,
  DICE,
  Die,
  MAIN_ABILITIES,
  MainAbility,
} from "@/types/ClassesTypes";
import {
  WEAPON_MASTERIES,
  WEAPON_MASTERY_LABELS,
  WEAPON_PROPERTIES,
  WEAPON_PROPERTY_LABELS,
  WeaponMastery,
} from "@/types/InventoryTypes";
import {
  ArmorFormState,
  DamageRowState,
  newDamageRow,
  toggleWeaponProperty,
  WeaponFormState,
} from "./itemForm";

const inputClass =
  "mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none disabled:opacity-40";
const labelClass = "flex-1 text-xs tracking-wide text-gray-500";
const fieldsetClass = "flex flex-col gap-3 border border-[#1E1E1E] p-3";
const legendClass = "px-1 text-xs uppercase tracking-wide text-gray-500";

interface ArmorFieldsSectionProps {
  armor: ArmorFormState;
  onChange: (patch: Partial<ArmorFormState>) => void;
}

export function ArmorFieldsSection({ armor, onChange }: ArmorFieldsSectionProps) {
  return (
    <fieldset className={fieldsetClass}>
      <legend className={legendClass}>Armor</legend>
      <div className="flex gap-3">
        <label className={labelClass}>
          Base AC
          <input
            type="number"
            min={0}
            value={armor.baseAC}
            onChange={(e) => onChange({ baseAC: e.target.value })}
            className={inputClass}
          />
        </label>
        <label className={labelClass}>
          Flat bonus
          <input
            type="number"
            value={armor.flatBonus}
            onChange={(e) => onChange({ flatBonus: e.target.value })}
            className={inputClass}
          />
        </label>
      </div>
      <div className="flex gap-3">
        <label className={labelClass}>
          Ability
          <select
            value={armor.ability}
            onChange={(e) => {
              const ability = e.target.value as MainAbility | "";
              // A cap means nothing without an ability.
              onChange(ability ? { ability } : { ability, maxAbilityBonus: "" });
            }}
            className={inputClass}
          >
            <option value="">None</option>
            {MAIN_ABILITIES.map((ability) => (
              <option key={ability} value={ability}>
                {ability}
              </option>
            ))}
          </select>
        </label>
        <label className={labelClass}>
          Max ability bonus
          <input
            type="number"
            min={0}
            placeholder="no cap"
            disabled={!armor.ability}
            value={armor.maxAbilityBonus}
            onChange={(e) => onChange({ maxAbilityBonus: e.target.value })}
            className={inputClass}
          />
        </label>
      </div>
      <div className="flex items-end gap-3">
        <label className={labelClass}>
          STR requirement
          <input
            type="number"
            min={0}
            placeholder="none"
            value={armor.strRequirement}
            onChange={(e) => onChange({ strRequirement: e.target.value })}
            className={inputClass}
          />
        </label>
        <label className="flex flex-1 items-center gap-2 pb-1 text-xs tracking-wide text-gray-500">
          <input
            type="checkbox"
            checked={armor.stealthDisadvantage}
            onChange={(e) => onChange({ stealthDisadvantage: e.target.checked })}
          />
          Stealth disadvantage
        </label>
      </div>
    </fieldset>
  );
}

interface WeaponFieldsSectionProps {
  weapon: WeaponFormState;
  onChange: (patch: Partial<WeaponFormState>) => void;
}

export function WeaponFieldsSection({ weapon, onChange }: WeaponFieldsSectionProps) {
  function updateDamage(index: number, patch: Partial<DamageRowState>) {
    onChange({
      damages: weapon.damages.map((d, i) => (i === index ? { ...d, ...patch } : d)),
    });
  }

  return (
    <fieldset className={fieldsetClass}>
      <legend className={legendClass}>Weapon</legend>
      <div className="flex gap-3">
        <label className={labelClass}>
          Attack ability
          <select
            value={weapon.attackAbility}
            onChange={(e) => onChange({ attackAbility: e.target.value as MainAbility })}
            className={inputClass}
          >
            {MAIN_ABILITIES.map((ability) => (
              <option key={ability} value={ability}>
                {ability}
              </option>
            ))}
          </select>
        </label>
        <label className={labelClass}>
          Attack modifier
          <input
            type="number"
            step={1}
            value={weapon.attackModifier}
            onChange={(e) => onChange({ attackModifier: e.target.value })}
            className={inputClass}
          />
        </label>
      </div>

      <div>
        <div className="flex items-center justify-between">
          <span className="text-xs tracking-wide text-gray-500">Damages</span>
          <button
            type="button"
            onClick={() => onChange({ damages: [...weapon.damages, newDamageRow()] })}
            disabled={weapon.damages.length >= 2}
            className="text-xs text-gray-400 hover:text-[#EDEDED] disabled:cursor-not-allowed disabled:opacity-40"
          >
            + Add Damage
          </button>
        </div>
        {weapon.damages.length === 0 && (
          <p className="mt-1 text-xs text-gray-600">No damage.</p>
        )}
        {weapon.damages.map((damage, index) => (
          <div key={index} className="mt-2 flex items-end gap-2">
            <label className="w-16 text-xs tracking-wide text-gray-500">
              {`Damage amount ${index + 1}`}
              <input
                type="number"
                min={0}
                value={damage.amount}
                onChange={(e) => updateDamage(index, { amount: e.target.value })}
                className={inputClass}
              />
            </label>
            <label className={labelClass}>
              {`Damage die ${index + 1}`}
              <select
                value={damage.die}
                onChange={(e) => updateDamage(index, { die: e.target.value as Die })}
                className={inputClass}
              >
                {DICE.map((die) => (
                  <option key={die} value={die}>
                    {die}
                  </option>
                ))}
              </select>
            </label>
            <label className="w-16 text-xs tracking-wide text-gray-500">
              {`Flat damage ${index + 1}`}
              <input
                type="number"
                placeholder="0"
                value={damage.baseDamage}
                onChange={(e) => updateDamage(index, { baseDamage: e.target.value })}
                className={inputClass}
              />
            </label>
            <label className={labelClass}>
              {`Damage type ${index + 1}`}
              <select
                value={damage.damageType}
                onChange={(e) => updateDamage(index, { damageType: e.target.value as DamageType })}
                className={inputClass}
              >
                {DAMAGE_TYPES.map((type) => (
                  <option key={type} value={type}>
                    {type}
                  </option>
                ))}
              </select>
            </label>
            <button
              type="button"
              aria-label={`Remove damage ${index + 1}`}
              onClick={() => onChange({ damages: weapon.damages.filter((_, i) => i !== index) })}
              className="mb-1 text-xs text-gray-400 hover:text-red-400"
            >
              ✕
            </button>
          </div>
        ))}
      </div>

      <div role="group" aria-label="Properties" className="flex flex-wrap gap-x-4 gap-y-1">
        {WEAPON_PROPERTIES.map((property) => (
          <label key={property} className="flex items-center gap-1 text-xs text-gray-400">
            <input
              type="checkbox"
              checked={weapon.properties.includes(property)}
              onChange={(e) =>
                onChange({
                  properties: toggleWeaponProperty(weapon.properties, property, e.target.checked),
                })
              }
            />
            {WEAPON_PROPERTY_LABELS[property]}
          </label>
        ))}
      </div>

      <div className="flex gap-3">
        <label className={labelClass}>
          Normal range (ft)
          <input
            type="number"
            min={0}
            placeholder="melee"
            value={weapon.normalRange}
            onChange={(e) => onChange({ normalRange: e.target.value })}
            className={inputClass}
          />
        </label>
        <label className={labelClass}>
          Long range (ft)
          <input
            type="number"
            min={0}
            placeholder="none"
            value={weapon.longRange}
            onChange={(e) => onChange({ longRange: e.target.value })}
            className={inputClass}
          />
        </label>
      </div>

      <div className="flex gap-3">
        <label className={labelClass}>
          Versatile die
          <select
            value={weapon.versatileDie}
            onChange={(e) => {
              const die = e.target.value as Die | "";
              onChange(
                die
                  ? { versatileDie: die, versatileAmount: weapon.versatileAmount || "1" }
                  : { versatileDie: "", versatileAmount: "" },
              );
            }}
            className={inputClass}
          >
            <option value="">None</option>
            {DICE.filter((die) => die !== "NONE").map((die) => (
              <option key={die} value={die}>
                {die}
              </option>
            ))}
          </select>
        </label>
        <label className={labelClass}>
          Versatile amount
          <input
            type="number"
            min={0}
            disabled={!weapon.versatileDie}
            value={weapon.versatileAmount}
            onChange={(e) => onChange({ versatileAmount: e.target.value })}
            className={inputClass}
          />
        </label>
        <label className={labelClass}>
          Mastery
          <select
            value={weapon.mastery}
            onChange={(e) => onChange({ mastery: e.target.value as WeaponMastery | "" })}
            className={inputClass}
          >
            <option value="">None</option>
            {WEAPON_MASTERIES.map((mastery) => (
              <option key={mastery} value={mastery}>
                {WEAPON_MASTERY_LABELS[mastery]}
              </option>
            ))}
          </select>
        </label>
      </div>
    </fieldset>
  );
}
