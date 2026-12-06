import { useCallback, useEffect, useState } from "react";
import { getErrorMessage } from "@/services/classesService";
import { getSkillDefinitions } from "@/services/characterSheetService";
import { getSpells } from "@/services/spellsService";
import {
  createCatalogItem,
  createItemAction,
  createItemEffect,
  createItemPassive,
  deleteCatalogItem,
  deleteItemAction,
  deleteItemEffect,
  deleteItemPassive,
  getBaseArmors,
  getBaseWeapons,
  getCatalog,
  updateCatalogItem,
  updateItemAction,
  updateItemEffect,
  updateItemPassive,
} from "@/services/inventoryService";
import {
  ActionRequestDTO,
  EffectRequestDTO,
  EffectType,
  PassiveRequestDTO,
  SkillDefinitionDTO,
  SpellSummaryDTO,
} from "@/types/ClassesTypes";
import {
  BaseArmorDTO,
  BaseWeaponDTO,
  CatalogItemDTO,
  CatalogItemRequestDTO,
} from "@/types/InventoryTypes";

export interface UseItemCatalogResult {
  catalog: CatalogItemDTO[];
  baseArmors: BaseArmorDTO[];
  baseWeapons: BaseWeaponDTO[];
  loading: boolean;
  error: string | null;
  // Reference data for the Effect editor and effect summaries. A failure
  // here is non-fatal, like in useClassesData.
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
  createItem: (dto: CatalogItemRequestDTO) => Promise<CatalogItemDTO>;
  updateItem: (itemId: number, dto: CatalogItemRequestDTO) => Promise<void>;
  deleteItem: (itemId: number) => Promise<void>;
  createAction: (itemId: number, dto: ActionRequestDTO) => Promise<void>;
  updateAction: (itemId: number, actionId: number, dto: ActionRequestDTO) => Promise<void>;
  deleteAction: (itemId: number, actionId: number) => Promise<void>;
  createPassive: (itemId: number, dto: PassiveRequestDTO) => Promise<void>;
  updatePassive: (itemId: number, passiveId: number, dto: PassiveRequestDTO) => Promise<void>;
  deletePassive: (itemId: number, passiveId: number) => Promise<void>;
  createEffect: (itemId: number, passiveId: number, dto: EffectRequestDTO) => Promise<void>;
  updateEffect: (
    itemId: number,
    passiveId: number,
    effectType: EffectType,
    effectId: number,
    dto: EffectRequestDTO,
  ) => Promise<void>;
  deleteEffect: (
    itemId: number,
    passiveId: number,
    effectType: EffectType,
    effectId: number,
  ) => Promise<void>;
}

// The DM's item catalog. userId is null until the caller knows who is
// logged in; nothing is loaded before that.
export function useItemCatalog(
  campaignId: number,
  userId: number | null,
): UseItemCatalogResult {
  const [catalog, setCatalog] = useState<CatalogItemDTO[]>([]);
  const [baseArmors, setBaseArmors] = useState<BaseArmorDTO[]>([]);
  const [baseWeapons, setBaseWeapons] = useState<BaseWeaponDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [skillDefinitions, setSkillDefinitions] = useState<SkillDefinitionDTO[]>([]);
  const [spells, setSpells] = useState<SpellSummaryDTO[]>([]);
  const [referenceError, setReferenceError] = useState<string | null>(null);

  useEffect(() => {
    if (userId === null) return;
    const uid = userId;
    let cancelled = false;

    async function loadCatalog() {
      setLoading(true);
      setError(null);
      try {
        const [items, armors, weapons] = await Promise.all([
          getCatalog(campaignId, uid),
          getBaseArmors(campaignId, uid),
          getBaseWeapons(campaignId, uid),
        ]);
        if (cancelled) return;
        setCatalog(items);
        setBaseArmors(armors);
        setBaseWeapons(weapons);
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load the item catalog:", err);
        setError(getErrorMessage(err, "Failed to load the item catalog."));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    async function loadReferenceData() {
      setReferenceError(null);
      try {
        const [skills, spellList] = await Promise.all([
          getSkillDefinitions(),
          getSpells(campaignId, uid),
        ]);
        if (cancelled) return;
        setSkillDefinitions(skills);
        setSpells(spellList);
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load spells/skills:", err);
        setReferenceError("Failed to load spells and skills.");
      }
    }

    loadCatalog();
    loadReferenceData();

    return () => {
      cancelled = true;
    };
  }, [campaignId, userId]);

  const replaceItem = useCallback((updated: CatalogItemDTO) => {
    setCatalog((prev) =>
      prev.some((i) => i.id === updated.id)
        ? prev.map((i) => (i.id === updated.id ? updated : i))
        : [...prev, updated],
    );
  }, []);

  async function send<T>(fallback: string, request: (uid: number) => Promise<T>): Promise<T> {
    if (userId === null) throw new Error("Not logged in.");
    try {
      return await request(userId);
    } catch (err) {
      throw new Error(getErrorMessage(err, fallback));
    }
  }

  // Every item/ability route answers with the full refreshed item.
  async function mutateItem(
    fallback: string,
    request: (uid: number) => Promise<CatalogItemDTO>,
  ): Promise<void> {
    replaceItem(await send(fallback, request));
  }

  return {
    catalog,
    baseArmors,
    baseWeapons,
    loading,
    error,
    skillDefinitions,
    spells,
    referenceError,
    createItem: async (dto) => {
      const created = await send("Failed to create item.", (uid) =>
        createCatalogItem(campaignId, uid, dto),
      );
      replaceItem(created);
      return created;
    },
    updateItem: (itemId, dto) =>
      mutateItem("Failed to save item.", (uid) => updateCatalogItem(campaignId, uid, itemId, dto)),
    deleteItem: async (itemId) => {
      await send("Failed to delete item.", (uid) => deleteCatalogItem(campaignId, uid, itemId));
      setCatalog((prev) => prev.filter((i) => i.id !== itemId));
    },
    createAction: (itemId, dto) =>
      mutateItem("Failed to create action.", (uid) => createItemAction(campaignId, uid, itemId, dto)),
    updateAction: (itemId, actionId, dto) =>
      mutateItem("Failed to save action.", (uid) =>
        updateItemAction(campaignId, uid, itemId, actionId, dto),
      ),
    deleteAction: (itemId, actionId) =>
      mutateItem("Failed to delete action.", (uid) =>
        deleteItemAction(campaignId, uid, itemId, actionId),
      ),
    createPassive: (itemId, dto) =>
      mutateItem("Failed to create passive.", (uid) => createItemPassive(campaignId, uid, itemId, dto)),
    updatePassive: (itemId, passiveId, dto) =>
      mutateItem("Failed to save passive.", (uid) =>
        updateItemPassive(campaignId, uid, itemId, passiveId, dto),
      ),
    deletePassive: (itemId, passiveId) =>
      mutateItem("Failed to delete passive.", (uid) =>
        deleteItemPassive(campaignId, uid, itemId, passiveId),
      ),
    createEffect: (itemId, passiveId, dto) =>
      mutateItem("Failed to create effect.", (uid) =>
        createItemEffect(campaignId, uid, itemId, passiveId, dto),
      ),
    updateEffect: (itemId, passiveId, effectType, effectId, dto) =>
      mutateItem("Failed to save effect.", (uid) =>
        updateItemEffect(campaignId, uid, itemId, passiveId, effectType, effectId, dto),
      ),
    deleteEffect: (itemId, passiveId, effectType, effectId) =>
      mutateItem("Failed to delete effect.", (uid) =>
        deleteItemEffect(campaignId, uid, itemId, passiveId, effectType, effectId),
      ),
  };
}

// The ability mutators of one item, in the callback shapes PassiveSection and
// the item editor expect.
export interface ItemAbilityHandlers {
  createAction: (dto: ActionRequestDTO) => Promise<void>;
  updateAction: (actionId: number, dto: ActionRequestDTO) => Promise<void>;
  deleteAction: (actionId: number) => Promise<void>;
  createPassive: (dto: PassiveRequestDTO) => Promise<void>;
  updatePassive: (passiveId: number, dto: PassiveRequestDTO) => Promise<void>;
  deletePassive: (passiveId: number) => Promise<void>;
  createEffect: (passiveId: number, dto: EffectRequestDTO) => Promise<void>;
  updateEffect: (
    passiveId: number,
    effectType: EffectType,
    effectId: number,
    dto: EffectRequestDTO,
  ) => Promise<void>;
  deleteEffect: (passiveId: number, effectType: EffectType, effectId: number) => Promise<void>;
}

export function bindItemHandlers(
  catalog: UseItemCatalogResult,
  itemId: number,
): ItemAbilityHandlers {
  return {
    createAction: (dto) => catalog.createAction(itemId, dto),
    updateAction: (actionId, dto) => catalog.updateAction(itemId, actionId, dto),
    deleteAction: (actionId) => catalog.deleteAction(itemId, actionId),
    createPassive: (dto) => catalog.createPassive(itemId, dto),
    updatePassive: (passiveId, dto) => catalog.updatePassive(itemId, passiveId, dto),
    deletePassive: (passiveId) => catalog.deletePassive(itemId, passiveId),
    createEffect: (passiveId, dto) => catalog.createEffect(itemId, passiveId, dto),
    updateEffect: (passiveId, effectType, effectId, dto) =>
      catalog.updateEffect(itemId, passiveId, effectType, effectId, dto),
    deleteEffect: (passiveId, effectType, effectId) =>
      catalog.deleteEffect(itemId, passiveId, effectType, effectId),
  };
}
