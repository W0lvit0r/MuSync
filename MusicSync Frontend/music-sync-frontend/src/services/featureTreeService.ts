import { api } from "@/services/authService";
import {
  ActionRequestDTO,
  EffectRequestDTO,
  EffectType,
  FeatureRequestDTO,
  OptionRequestDTO,
  PassiveRequestDTO,
} from "@/types/ClassesTypes";

// A class, a subclass, a species, a feat and a background share one
// feature-tree API shape (backend FeatureTreeOperations); only the root
// segment differs.
export type FeatureTreeRoot = { kind: "class" | "subclass" | "species" | "feat" | "background"; id: number };

const ROOT_SEGMENT: Record<FeatureTreeRoot["kind"], string> = {
  class: "classes",
  subclass: "subclasses",
  species: "species",
  feat: "feats",
  background: "backgrounds",
};

export function rootPath(campaignId: number, root: FeatureTreeRoot): string {
  return `/${campaignId}/${ROOT_SEGMENT[root.kind]}/${root.id}`;
}

export async function treeCreateFeature<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  dto: FeatureRequestDTO,
): Promise<T> {
  const response = await api.post<T>(`${rootPath(campaignId, root)}/features`, dto, {
    params: { userId: dmId },
  });
  return response.data;
}

export async function treeUpdateFeature<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  featureId: number,
  dto: FeatureRequestDTO,
): Promise<T> {
  const response = await api.put<T>(
    `${rootPath(campaignId, root)}/features/${featureId}`,
    dto,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function treeDeleteFeature<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  featureId: number,
): Promise<T> {
  const response = await api.delete<T>(
    `${rootPath(campaignId, root)}/features/${featureId}`,
    { params: { userId: dmId } },
  );
  return response.data;
}

// An OPTION is created under its CHOICE's own route, so its body carries no
// kind (the route implies OPTION) and no pickCounts.
export async function treeCreateOption<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  choiceId: number,
  dto: OptionRequestDTO,
): Promise<T> {
  const response = await api.post<T>(
    `${rootPath(campaignId, root)}/features/${choiceId}/options`,
    dto,
    { params: { userId: dmId } },
  );
  return response.data;
}

// Feats D6: a nested Selection (a CHOICE) under an OPTION of a feat's
// top-level Selection. Feats only; the body is a full CHOICE request.
export async function treeCreateSelection<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  optionId: number,
  dto: FeatureRequestDTO,
): Promise<T> {
  const response = await api.post<T>(
    `${rootPath(campaignId, root)}/features/${optionId}/selections`,
    dto,
    { params: { userId: dmId } },
  );
  return response.data;
}

// Defense-in-depth: the attack-only fields must never be sent when
// isAttack is false, matching the design spec's contract. ActionFormModal
// already builds its request body conditionally, but the service strips
// them again here so any other future caller gets the same guarantee.
export function stripAttackOnlyFields(dto: ActionRequestDTO): ActionRequestDTO {
  if (dto.isAttack) return dto;
  const {
    mainAbility,
    range,
    durationAmount,
    durationUnit,
    damages,
    attackModifier,
    ...rest
  } = dto;
  return rest;
}

export async function treeCreateAction<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  featureId: number,
  dto: ActionRequestDTO,
): Promise<T> {
  const response = await api.post<T>(
    `${rootPath(campaignId, root)}/features/${featureId}/actions`,
    stripAttackOnlyFields(dto),
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function treeUpdateAction<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  featureId: number,
  actionId: number,
  dto: ActionRequestDTO,
): Promise<T> {
  const response = await api.put<T>(
    `${rootPath(campaignId, root)}/features/${featureId}/actions/${actionId}`,
    stripAttackOnlyFields(dto),
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function treeDeleteAction<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  featureId: number,
  actionId: number,
): Promise<T> {
  const response = await api.delete<T>(
    `${rootPath(campaignId, root)}/features/${featureId}/actions/${actionId}`,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function treeCreatePassive<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  featureId: number,
  dto: PassiveRequestDTO,
): Promise<T> {
  const response = await api.post<T>(
    `${rootPath(campaignId, root)}/features/${featureId}/passives`,
    dto,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function treeUpdatePassive<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  featureId: number,
  passiveId: number,
  dto: PassiveRequestDTO,
): Promise<T> {
  const response = await api.put<T>(
    `${rootPath(campaignId, root)}/features/${featureId}/passives/${passiveId}`,
    dto,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function treeDeletePassive<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  featureId: number,
  passiveId: number,
): Promise<T> {
  const response = await api.delete<T>(
    `${rootPath(campaignId, root)}/features/${featureId}/passives/${passiveId}`,
    { params: { userId: dmId } },
  );
  return response.data;
}

// Same defense-in-depth as stripAttackOnlyFields: the contract rejects any
// Effect body carrying a field that doesn't belong to its targetType /
// valueSource / accessType, so only the matching ones are ever sent.
export function stripIrrelevantEffectFields(dto: EffectRequestDTO): EffectRequestDTO {
  switch (dto.effectType) {
    case "MODIFICATION": {
      const slot = {
        ADJUSTABLE_VALUE: { adjustableValue: dto.adjustableValue },
        SKILL: { skillDefinitionId: dto.skillDefinitionId },
        SAVING_THROW: { savingThrowAbility: dto.savingThrowAbility },
        SPEED: { speedType: dto.speedType },
        SENSE: { senseType: dto.senseType },
      }[dto.targetType];
      const value =
        dto.valueSource === "FLAT"
          ? { flatValue: dto.flatValue }
          : dto.valueSource === "ABILITY_MODIFIER"
            ? { sourceAbility: dto.sourceAbility }
            : {};
      return {
        effectType: "MODIFICATION",
        targetType: dto.targetType,
        ...slot,
        type: dto.type,
        valueSource: dto.valueSource,
        ...value,
        label: dto.label,
      };
    }
    case "CONDITION":
      return { effectType: "CONDITION", condition: dto.condition, mode: dto.mode };
    case "SPELL":
      return dto.accessType === "LIMITED"
        ? {
            effectType: "SPELL",
            spellId: dto.spellId,
            accessType: "LIMITED",
            maxUses: dto.maxUses,
            regainAt: dto.regainAt,
            useCost: dto.useCost,
          }
        : { effectType: "SPELL", spellId: dto.spellId, accessType: dto.accessType };
    case "PROFICIENCY": {
      // An absent firstClassOnly means "unchanged" on edit, so an explicit
      // false is kept -- otherwise unticking it could never clear the flag.
      const firstClassOnly =
        dto.firstClassOnly !== undefined ? { firstClassOnly: dto.firstClassOnly } : {};
      return dto.category === "SKILL"
        ? {
            effectType: "PROFICIENCY",
            category: "SKILL",
            skillDefinitionId: dto.skillDefinitionId,
            level: dto.level ?? "FULL",
            ...firstClassOnly,
          }
        : { effectType: "PROFICIENCY", category: dto.category, value: dto.value, ...firstClassOnly };
    }
  }
}

export async function treeCreateEffect<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  featureId: number,
  passiveId: number,
  dto: EffectRequestDTO,
): Promise<T> {
  const response = await api.post<T>(
    `${rootPath(campaignId, root)}/features/${featureId}/passives/${passiveId}/effects`,
    stripIrrelevantEffectFields(dto),
    { params: { userId: dmId } },
  );
  return response.data;
}

// {effectType} is part of the PUT/DELETE path because each Effect subtype
// has its own table and id sequence -- an effectId alone is ambiguous.
export async function treeUpdateEffect<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  featureId: number,
  passiveId: number,
  effectType: EffectType,
  effectId: number,
  dto: EffectRequestDTO,
): Promise<T> {
  const response = await api.put<T>(
    `${rootPath(campaignId, root)}/features/${featureId}/passives/${passiveId}/effects/${effectType}/${effectId}`,
    stripIrrelevantEffectFields(dto),
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function treeDeleteEffect<T>(
  campaignId: number,
  dmId: number,
  root: FeatureTreeRoot,
  featureId: number,
  passiveId: number,
  effectType: EffectType,
  effectId: number,
): Promise<T> {
  const response = await api.delete<T>(
    `${rootPath(campaignId, root)}/features/${featureId}/passives/${passiveId}/effects/${effectType}/${effectId}`,
    { params: { userId: dmId } },
  );
  return response.data;
}
