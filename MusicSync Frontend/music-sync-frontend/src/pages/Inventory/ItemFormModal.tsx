import { useState } from "react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import {
  ARMOR_CLASSIFICATION_LABELS,
  BaseArmorDTO,
  BaseWeaponDTO,
  CatalogItemDTO,
  CatalogItemRequestDTO,
  hasAttunementOnlyAbilities,
  ITEM_CATEGORIES,
  ITEM_CATEGORY_LABELS,
  ITEM_TYPE_LABELS,
  ITEM_TYPES,
  ItemCategory,
  ItemType,
  RARITIES,
  RARITY_LABELS,
  Rarity,
  SUPPORTED_ARMOR_CLASSIFICATIONS,
} from "@/types/InventoryTypes";
import {
  applyBaseArmor,
  applyBaseWeapon,
  ArmorFormState,
  buildCreateRequest,
  buildUpdateRequest,
  emptyItemFormState,
  ItemFormBases,
  ItemFormState,
  itemToFormState,
  sectionDiffersFromBase,
  validateItemForm,
  WeaponFormState,
} from "./itemForm";
import { ArmorFieldsSection, WeaponFieldsSection } from "./ItemFormSections";
import { WEAPON_GROUPS, weaponGroupLabel } from "./itemFormat";

export interface ItemFormModalProps {
  // Edit this item when set; create a new one otherwise.
  item?: CatalogItemDTO;
  baseArmors: BaseArmorDTO[];
  baseWeapons: BaseWeaponDTO[];
  onClose: () => void;
  onSubmit: (dto: CatalogItemRequestDTO) => Promise<void>;
}

const inputClass =
  "mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none";
const labelClass = "flex-1 text-xs tracking-wide text-gray-500";

export default function ItemFormModal({
  item,
  baseArmors,
  baseWeapons,
  onClose,
  onSubmit,
}: ItemFormModalProps) {
  const [form, setForm] = useState<ItemFormState>(() =>
    item ? itemToFormState(item) : emptyItemFormState(),
  );
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const bases: ItemFormBases = { armors: baseArmors, weapons: baseWeapons };
  // The BE refuses to switch isAttunable off while such entries exist (409).
  const attunableLocked =
    item !== undefined && item.isAttunable && hasAttunementOnlyAbilities(item);

  const armorGroups = SUPPORTED_ARMOR_CLASSIFICATIONS.map((classification) => ({
    label: ARMOR_CLASSIFICATION_LABELS[classification],
    bases: baseArmors.filter((b) => b.classification === classification),
  })).filter((group) => group.bases.length > 0);
  const weaponGroups = WEAPON_GROUPS.map((label) => ({
    label,
    bases: baseWeapons.filter((b) => weaponGroupLabel(b.martial, b.ranged) === label),
  })).filter((group) => group.bases.length > 0);

  function patch(fields: Partial<ItemFormState>) {
    setForm((prev) => ({ ...prev, ...fields }));
  }

  function patchArmor(fields: Partial<ArmorFormState>) {
    setForm((prev) => ({ ...prev, armor: { ...prev.armor, ...fields } }));
  }

  function patchWeapon(fields: Partial<WeaponFormState>) {
    setForm((prev) => ({ ...prev, weapon: { ...prev.weapon, ...fields } }));
  }

  function confirmReplace(name: string): boolean {
    return (
      !sectionDiffersFromBase(form, bases) ||
      window.confirm(`Replace your changes with the values of ${name}?`)
    );
  }

  function pickBaseArmor(id: number) {
    const base = baseArmors.find((b) => b.id === id);
    if (!base || !confirmReplace(base.name)) return;
    setForm(applyBaseArmor(form, base));
  }

  function pickBaseWeapon(id: number) {
    const base = baseWeapons.find((b) => b.id === id);
    if (!base || !confirmReplace(base.name)) return;
    setForm(applyBaseWeapon(form, base));
  }

  async function handleSubmit() {
    const invalid = validateItemForm(form);
    if (invalid) {
      setError(invalid);
      return;
    }
    const dto = item ? buildUpdateRequest(form, item) : buildCreateRequest(form, bases);
    if (item && Object.keys(dto).length === 0) {
      onClose();
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await onSubmit(dto);
      onClose();
    } catch (err) {
      setError((err as Error).message || "Failed to save item.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <ModalShell wide>
      <div className="flex items-center justify-between">
        <h2 className="text-lg tracking-wide text-[#EDEDED]">
          {item ? `Edit ${item.name}` : "Create Item"}
        </h2>
        <button
          aria-label="Close"
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          ✕
        </button>
      </div>

      <div className="mt-4 flex flex-col gap-3">
        <label className="text-xs tracking-wide text-gray-500">
          Name
          <input
            type="text"
            value={form.name}
            onChange={(e) => patch({ name: e.target.value })}
            className={inputClass}
          />
        </label>

        <label className="text-xs tracking-wide text-gray-500">
          Description
          <textarea
            rows={3}
            value={form.description}
            onChange={(e) => patch({ description: e.target.value })}
            className={`${inputClass} resize-y`}
          />
        </label>

        <div className="flex gap-3">
          {item ? (
            <div className={labelClass}>
              <span>Category</span>
              <p className="mt-1 py-1 text-sm text-[#EDEDED]">
                {ITEM_CATEGORY_LABELS[form.category]}
              </p>
            </div>
          ) : (
            <label className={labelClass}>
              Category
              <select
                value={form.category}
                onChange={(e) => patch({ category: e.target.value as ItemCategory })}
                className={inputClass}
              >
                {ITEM_CATEGORIES.map((category) => (
                  <option key={category} value={category}>
                    {ITEM_CATEGORY_LABELS[category]}
                  </option>
                ))}
              </select>
            </label>
          )}

          {form.category === "GENERAL_ITEM" && (
            <label className={labelClass}>
              Item type
              <select
                value={form.itemType}
                onChange={(e) => patch({ itemType: e.target.value as ItemType })}
                className={inputClass}
              >
                {ITEM_TYPES.map((itemType) => (
                  <option key={itemType} value={itemType}>
                    {ITEM_TYPE_LABELS[itemType]}
                  </option>
                ))}
              </select>
            </label>
          )}

          {form.category === "ARMOR" && (
            <label className={labelClass}>
              Base armor
              <select
                value={form.baseArmorId ?? ""}
                onChange={(e) => pickBaseArmor(Number(e.target.value))}
                className={inputClass}
              >
                <option value="" disabled>
                  Pick a base armor
                </option>
                {armorGroups.map((group) => (
                  <optgroup key={group.label} label={group.label}>
                    {group.bases.map((base) => (
                      <option key={base.id} value={base.id}>
                        {base.name}
                      </option>
                    ))}
                  </optgroup>
                ))}
              </select>
            </label>
          )}

          {form.category === "WEAPON" && (
            <label className={labelClass}>
              Base weapon
              <select
                value={form.baseWeaponId ?? ""}
                onChange={(e) => pickBaseWeapon(Number(e.target.value))}
                className={inputClass}
              >
                <option value="" disabled>
                  Pick a base weapon
                </option>
                {weaponGroups.map((group) => (
                  <optgroup key={group.label} label={group.label}>
                    {group.bases.map((base) => (
                      <option key={base.id} value={base.id}>
                        {base.name}
                      </option>
                    ))}
                  </optgroup>
                ))}
              </select>
            </label>
          )}
        </div>

        <div className="flex gap-3">
          <label className={labelClass}>
            Rarity
            <select
              value={form.rarity}
              onChange={(e) => patch({ rarity: e.target.value as Rarity })}
              className={inputClass}
            >
              {RARITIES.map((rarity) => (
                <option key={rarity} value={rarity}>
                  {RARITY_LABELS[rarity]}
                </option>
              ))}
            </select>
          </label>
          <label className={labelClass}>
            Value (gp)
            <input
              type="number"
              min={0}
              step="0.01"
              value={form.value}
              onChange={(e) => patch({ value: e.target.value })}
              className={inputClass}
            />
          </label>
          <label className={labelClass}>
            Weight (lb)
            <input
              type="number"
              min={0}
              step="0.1"
              value={form.weight}
              onChange={(e) => patch({ weight: e.target.value })}
              className={inputClass}
            />
          </label>
        </div>

        <div>
          <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
            <input
              type="checkbox"
              checked={form.isAttunable}
              disabled={attunableLocked}
              onChange={(e) => patch({ isAttunable: e.target.checked })}
            />
            Attunable
          </label>
          {attunableLocked && (
            <p className="mt-1 text-xs text-gray-600">
              Remove the attunement-only actions and passives first.
            </p>
          )}
        </div>

        {form.category === "ARMOR" && form.baseArmorId !== null && (
          <ArmorFieldsSection armor={form.armor} onChange={patchArmor} />
        )}
        {form.category === "WEAPON" && form.baseWeaponId !== null && (
          <WeaponFieldsSection weapon={form.weapon} onChange={patchWeapon} />
        )}
      </div>

      {error && <p className="mt-3 text-xs text-red-500">{error}</p>}

      <div className="mt-4 flex justify-end gap-3">
        <button
          onClick={onClose}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Cancel
        </button>
        <button
          onClick={handleSubmit}
          disabled={submitting}
          className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
        >
          {submitting ? "Saving..." : "Save"}
        </button>
      </div>
    </ModalShell>
  );
}
