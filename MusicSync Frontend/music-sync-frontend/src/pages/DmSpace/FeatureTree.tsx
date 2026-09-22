import { useState } from "react";
import {
  ActionDTO,
  ActionRequestDTO,
  EffectRequestDTO,
  EffectType,
  FeatureDTO,
  FeatureRequestDTO,
  PassiveRequestDTO,
  SkillDefinitionDTO,
  SpellSummaryDTO,
} from "@/types/ClassesTypes";
import ActionFormModal from "./ActionFormModal";
import FeatureFormModal from "./FeatureFormModal";
import FeatureCard from "./FeatureCard";

// One class/subclass's feature tree already lives behind a single API shape
// (backend FeatureTreeOperations); this is that shape's UI-side mirror, with
// every call pre-bound to the tree's owner by the caller (ClassDetail /
// SubclassDetail).
export interface FeatureTreeApi {
  updateFeature: (featureId: number, dto: FeatureRequestDTO) => Promise<void>;
  deleteFeature: (featureId: number) => Promise<void>;
  createAction: (featureId: number, dto: ActionRequestDTO) => Promise<void>;
  updateAction: (featureId: number, actionId: number, dto: ActionRequestDTO) => Promise<void>;
  deleteAction: (featureId: number, actionId: number) => Promise<void>;
  createPassive: (featureId: number, dto: PassiveRequestDTO) => Promise<void>;
  updatePassive: (featureId: number, passiveId: number, dto: PassiveRequestDTO) => Promise<void>;
  deletePassive: (featureId: number, passiveId: number) => Promise<void>;
  createEffect: (featureId: number, passiveId: number, dto: EffectRequestDTO) => Promise<void>;
  updateEffect: (
    featureId: number,
    passiveId: number,
    effectType: EffectType,
    effectId: number,
    dto: EffectRequestDTO,
  ) => Promise<void>;
  deleteEffect: (
    featureId: number,
    passiveId: number,
    effectType: EffectType,
    effectId: number,
  ) => Promise<void>;
}

export interface FeatureTreeProps {
  features: FeatureDTO[];
  readOnly: boolean;
  api: FeatureTreeApi;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
}

export default function FeatureTree({
  features,
  readOnly,
  api,
  skillDefinitions,
  spells,
  referenceError,
}: FeatureTreeProps) {
  const [expandedIds, setExpandedIds] = useState<Set<number>>(new Set());
  const [editingFeature, setEditingFeature] = useState<FeatureDTO | null>(null);
  const [actionModalFeature, setActionModalFeature] = useState<FeatureDTO | null>(null);
  const [editingAction, setEditingAction] = useState<{ feature: FeatureDTO; action: ActionDTO } | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  function toggleExpand(id: number) {
    setExpandedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  }

  async function handleDeleteFeature(featureId: number) {
    setActionError(null);
    try {
      await api.deleteFeature(featureId);
    } catch (err) {
      setActionError((err as Error).message);
    }
  }

  async function handleDeleteAction(featureId: number, actionId: number) {
    setActionError(null);
    try {
      await api.deleteAction(featureId, actionId);
    } catch (err) {
      setActionError((err as Error).message);
    }
  }

  return (
    <>
      {actionError && <p className="mb-4 text-xs text-red-500">{actionError}</p>}

      <div className="flex flex-col gap-2">
        {features.map((feature) => (
          <FeatureCard
            key={feature.id}
            feature={feature}
            readOnly={readOnly}
            expanded={expandedIds.has(feature.id)}
            onToggle={() => toggleExpand(feature.id)}
            onEdit={(f) => setEditingFeature(f)}
            onDelete={(f) => handleDeleteFeature(f.id)}
            onAddAction={(f) => setActionModalFeature(f)}
            onEditAction={(f, action) => setEditingAction({ feature: f, action })}
            onDeleteAction={(f, action) => handleDeleteAction(f.id, action.id)}
            api={api}
            skillDefinitions={skillDefinitions}
            spells={spells}
            referenceError={referenceError}
            onError={setActionError}
          />
        ))}
      </div>

      {editingFeature && (
        <FeatureFormModal
          initial={editingFeature}
          onClose={() => setEditingFeature(null)}
          onSubmit={(dto) => api.updateFeature(editingFeature.id, dto)}
        />
      )}

      {actionModalFeature && (
        <ActionFormModal
          siblingActions={actionModalFeature.actions}
          onClose={() => setActionModalFeature(null)}
          onSubmit={(dto) => api.createAction(actionModalFeature.id, dto)}
        />
      )}

      {editingAction && (
        <ActionFormModal
          initial={editingAction.action}
          siblingActions={editingAction.feature.actions.filter(
            (a) => a.id !== editingAction.action.id,
          )}
          onClose={() => setEditingAction(null)}
          onSubmit={(dto) =>
            api.updateAction(editingAction.feature.id, editingAction.action.id, dto)
          }
        />
      )}
    </>
  );
}
