import { api } from "@/services/authService";
import {
  FeatureTreeRoot,
  treeCreateAction,
  treeCreateEffect,
  treeCreateFeature,
  treeCreateOption,
  treeCreatePassive,
  treeDeleteAction,
  treeDeleteEffect,
  treeDeleteFeature,
  treeDeletePassive,
  treeUpdateAction,
  treeUpdateEffect,
  treeUpdateFeature,
  treeUpdatePassive,
} from "@/services/featureTreeService";
import {
  ActionRequestDTO,
  CasterProgression,
  ClassSpellBudgetRowDTO,
  CreateSubclassRequestDTO,
  EffectRequestDTO,
  EffectType,
  FeatureRequestDTO,
  MainAbility,
  OptionRequestDTO,
  PassiveRequestDTO,
  SubclassDTO,
  SubclassGroupDTO,
} from "@/types/ClassesTypes";

function root(subclassId: number): FeatureTreeRoot {
  return { kind: "subclass", id: subclassId };
}

export async function getSubclassGroups(
  campaignId: number,
  dmId: number,
): Promise<SubclassGroupDTO[]> {
  const response = await api.get<SubclassGroupDTO[]>(`/${campaignId}/subclasses`, {
    params: { userId: dmId },
  });
  return response.data;
}

export async function createSubclass(
  campaignId: number,
  dmId: number,
  dto: CreateSubclassRequestDTO,
): Promise<SubclassDTO> {
  const response = await api.post<SubclassDTO>(`/${campaignId}/subclasses`, dto, {
    params: { userId: dmId },
  });
  return response.data;
}

// casterProgression is omitted from the body entirely unless the caller
// passes it explicitly -- the backend's rename PUT treats a present-but-null
// casterProgression as "leave it unchanged," so the FE must never send the
// key just to describe "no change." The dedicated DELETE route (below) is
// the only way to clear it back to null ("inherit from class").
export async function renameSubclass(
  campaignId: number,
  dmId: number,
  subclassId: number,
  name: string,
  casterProgression?: CasterProgression,
): Promise<SubclassDTO> {
  const body =
    casterProgression !== undefined ? { name, casterProgression } : { name };
  const response = await api.put<SubclassDTO>(
    `/${campaignId}/subclasses/${subclassId}`,
    body,
    { params: { userId: dmId } },
  );
  return response.data;
}

// PUT with the name and only the spellcastingAbility: the backend treats a
// null/absent ability as "unchanged," so it can only be set here; it is
// cleared together with the caster progression by the DELETE route below.
export async function setSubclassSpellcastingAbility(
  campaignId: number,
  dmId: number,
  subclassId: number,
  name: string,
  ability: MainAbility,
): Promise<SubclassDTO> {
  const response = await api.put<SubclassDTO>(
    `/${campaignId}/subclasses/${subclassId}`,
    { name, spellcastingAbility: ability },
    { params: { userId: dmId } },
  );
  return response.data;
}

// PUT with the name and only the spell list class. The backend treats a
// null/absent spellListClassId as "unchanged," so null here sends
// clearSpellListClass instead (never both).
export async function setSubclassSpellList(
  campaignId: number,
  dmId: number,
  subclassId: number,
  name: string,
  spellListClassId: number | null,
): Promise<SubclassDTO> {
  const body =
    spellListClassId === null
      ? { name, clearSpellListClass: true }
      : { name, spellListClassId };
  const response = await api.put<SubclassDTO>(
    `/${campaignId}/subclasses/${subclassId}`,
    body,
    { params: { userId: dmId } },
  );
  return response.data;
}

// GET .../subclasses/{subclassId}: unlike getSubclassGroups, this returns
// the subclass's real spell-budget rows (the group listing always attaches
// an empty array -- see SubclassDTO.budgets).
export async function getSubclass(
  campaignId: number,
  dmId: number,
  subclassId: number,
): Promise<SubclassDTO> {
  const response = await api.get<SubclassDTO>(`/${campaignId}/subclasses/${subclassId}`, {
    params: { userId: dmId },
  });
  return response.data;
}

// The only way to clear a subclass's own casterProgression override back to
// null ("inherit from class") -- renameSubclass's null-means-unchanged rule
// means a PUT can never do this. The backend clears the subclass's
// spellcastingAbility in the same call.
export async function clearSubclassCasterProgression(
  campaignId: number,
  dmId: number,
  subclassId: number,
): Promise<SubclassDTO> {
  const response = await api.delete<SubclassDTO>(
    `/${campaignId}/subclasses/${subclassId}/caster-progression`,
    { params: { userId: dmId } },
  );
  return response.data;
}

// Full-replace of this subclass's own spell-budget rows (mirrors
// classesService.setClassBudgets one for one, under a subclass).
export async function setSubclassBudgets(
  campaignId: number,
  dmId: number,
  subclassId: number,
  rows: ClassSpellBudgetRowDTO[],
): Promise<SubclassDTO> {
  const response = await api.put<SubclassDTO>(
    `/${campaignId}/subclasses/${subclassId}/budgets`,
    { rows },
    { params: { userId: dmId } },
  );
  return response.data;
}

// 409 with a message when a character's class entry still uses it.
export async function deleteSubclass(
  campaignId: number,
  dmId: number,
  subclassId: number,
): Promise<void> {
  await api.delete(`/${campaignId}/subclasses/${subclassId}`, {
    params: { userId: dmId },
  });
}

export async function createSubclassFeature(
  campaignId: number,
  dmId: number,
  subclassId: number,
  dto: FeatureRequestDTO,
): Promise<SubclassDTO> {
  return treeCreateFeature<SubclassDTO>(campaignId, dmId, root(subclassId), dto);
}

export async function updateSubclassFeature(
  campaignId: number,
  dmId: number,
  subclassId: number,
  featureId: number,
  dto: FeatureRequestDTO,
): Promise<SubclassDTO> {
  return treeUpdateFeature<SubclassDTO>(campaignId, dmId, root(subclassId), featureId, dto);
}

export async function deleteSubclassFeature(
  campaignId: number,
  dmId: number,
  subclassId: number,
  featureId: number,
): Promise<SubclassDTO> {
  return treeDeleteFeature<SubclassDTO>(campaignId, dmId, root(subclassId), featureId);
}

export async function createSubclassOption(
  campaignId: number,
  dmId: number,
  subclassId: number,
  choiceId: number,
  dto: OptionRequestDTO,
): Promise<SubclassDTO> {
  return treeCreateOption<SubclassDTO>(campaignId, dmId, root(subclassId), choiceId, dto);
}

export async function createSubclassAction(
  campaignId: number,
  dmId: number,
  subclassId: number,
  featureId: number,
  dto: ActionRequestDTO,
): Promise<SubclassDTO> {
  return treeCreateAction<SubclassDTO>(campaignId, dmId, root(subclassId), featureId, dto);
}

export async function updateSubclassAction(
  campaignId: number,
  dmId: number,
  subclassId: number,
  featureId: number,
  actionId: number,
  dto: ActionRequestDTO,
): Promise<SubclassDTO> {
  return treeUpdateAction<SubclassDTO>(
    campaignId, dmId, root(subclassId), featureId, actionId, dto,
  );
}

export async function deleteSubclassAction(
  campaignId: number,
  dmId: number,
  subclassId: number,
  featureId: number,
  actionId: number,
): Promise<SubclassDTO> {
  return treeDeleteAction<SubclassDTO>(campaignId, dmId, root(subclassId), featureId, actionId);
}

export async function createSubclassPassive(
  campaignId: number,
  dmId: number,
  subclassId: number,
  featureId: number,
  dto: PassiveRequestDTO,
): Promise<SubclassDTO> {
  return treeCreatePassive<SubclassDTO>(campaignId, dmId, root(subclassId), featureId, dto);
}

export async function updateSubclassPassive(
  campaignId: number,
  dmId: number,
  subclassId: number,
  featureId: number,
  passiveId: number,
  dto: PassiveRequestDTO,
): Promise<SubclassDTO> {
  return treeUpdatePassive<SubclassDTO>(
    campaignId, dmId, root(subclassId), featureId, passiveId, dto,
  );
}

export async function deleteSubclassPassive(
  campaignId: number,
  dmId: number,
  subclassId: number,
  featureId: number,
  passiveId: number,
): Promise<SubclassDTO> {
  return treeDeletePassive<SubclassDTO>(
    campaignId, dmId, root(subclassId), featureId, passiveId,
  );
}

export async function createSubclassEffect(
  campaignId: number,
  dmId: number,
  subclassId: number,
  featureId: number,
  passiveId: number,
  dto: EffectRequestDTO,
): Promise<SubclassDTO> {
  return treeCreateEffect<SubclassDTO>(
    campaignId, dmId, root(subclassId), featureId, passiveId, dto,
  );
}

export async function updateSubclassEffect(
  campaignId: number,
  dmId: number,
  subclassId: number,
  featureId: number,
  passiveId: number,
  effectType: EffectType,
  effectId: number,
  dto: EffectRequestDTO,
): Promise<SubclassDTO> {
  return treeUpdateEffect<SubclassDTO>(
    campaignId, dmId, root(subclassId), featureId, passiveId, effectType, effectId, dto,
  );
}

export async function deleteSubclassEffect(
  campaignId: number,
  dmId: number,
  subclassId: number,
  featureId: number,
  passiveId: number,
  effectType: EffectType,
  effectId: number,
): Promise<SubclassDTO> {
  return treeDeleteEffect<SubclassDTO>(
    campaignId, dmId, root(subclassId), featureId, passiveId, effectType, effectId,
  );
}
