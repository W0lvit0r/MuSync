import { useMemo, useState } from "react";
import { ItemAbilityHandlers } from "@/hooks/useItemCatalog";
import { buildEffectLookups } from "@/pages/DmSpace/effectUtils";
import { SkillDefinitionDTO, SpellSummaryDTO } from "@/types/ClassesTypes";
import {
  BaseArmorDTO,
  BaseWeaponDTO,
  CatalogItemDTO,
  CatalogItemRequestDTO,
  isGlobalItem,
} from "@/types/InventoryTypes";
import ItemAbilitiesEditor from "./ItemAbilitiesEditor";
import { SourceBadge } from "./ItemBadges";
import ItemDetailsBody from "./ItemDetailsBody";
import ItemFormModal from "./ItemFormModal";

export interface ItemDetailPaneProps {
  item: CatalogItemDTO;
  baseArmors: BaseArmorDTO[];
  baseWeapons: BaseWeaponDTO[];
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
  onUpdateItem: (dto: CatalogItemRequestDTO) => Promise<void>;
  onDeleteItem: () => Promise<void>;
  handlers: ItemAbilityHandlers;
}

// The catalog's detail column. Global (seeded) items are read-only; campaign
// items get edit/delete and the abilities editor.
export default function ItemDetailPane({
  item,
  baseArmors,
  baseWeapons,
  skillDefinitions,
  spells,
  referenceError,
  onUpdateItem,
  onDeleteItem,
  handlers,
}: ItemDetailPaneProps) {
  const [editing, setEditing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const lookups = useMemo(
    () => buildEffectLookups(skillDefinitions, spells),
    [skillDefinitions, spells],
  );
  const global = isGlobalItem(item);

  async function handleDelete() {
    if (!window.confirm(`Delete "${item.name}"?`)) return;
    setError(null);
    try {
      await onDeleteItem();
    } catch (err) {
      setError((err as Error).message);
    }
  }

  return (
    <div className="flex-1 px-8 py-6">
      <div className="mb-4 flex items-start justify-between gap-4">
        <div className="flex items-center gap-3">
          <h2 className="text-xl tracking-wide">{item.name}</h2>
          <SourceBadge global={global} />
        </div>
        {!global && (
          <div className="flex gap-3">
            <button
              onClick={() => setEditing(true)}
              className="border border-[#2A2A2A] bg-[#151515] px-3 py-1.5 text-sm text-[#EDEDED] transition hover:bg-[#1E1E1E]"
            >
              Edit item
            </button>
            <button
              onClick={handleDelete}
              className="border border-[#2A2A2A] bg-[#111111] px-3 py-1.5 text-sm text-gray-400 transition hover:text-red-400"
            >
              Delete item
            </button>
          </div>
        )}
      </div>

      {global && <p className="mb-3 text-xs text-gray-500">Global item — read-only.</p>}
      {error && (
        <p role="alert" className="mb-3 text-xs text-red-500">
          {error}
        </p>
      )}

      <ItemDetailsBody item={item} lookups={lookups} showAbilities={global} />

      {!global && (
        <div className="mt-6">
          <ItemAbilitiesEditor
            item={item}
            skillDefinitions={skillDefinitions}
            spells={spells}
            referenceError={referenceError}
            handlers={handlers}
            onError={setError}
          />
        </div>
      )}

      {editing && (
        <ItemFormModal
          item={item}
          baseArmors={baseArmors}
          baseWeapons={baseWeapons}
          onClose={() => setEditing(false)}
          onSubmit={onUpdateItem}
        />
      )}
    </div>
  );
}
