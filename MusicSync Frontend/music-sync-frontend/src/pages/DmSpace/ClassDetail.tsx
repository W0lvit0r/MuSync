import { useState } from "react";
import { ChevronDown, ChevronRight, Pencil, Trash2 } from "lucide-react";
import {
  ActionDTO,
  ActionRequestDTO,
  ClassDTO,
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
import PassiveSection from "./PassiveSection";

export interface ClassDetailProps {
  cls: ClassDTO;
  onCreateFeature: (classId: number, dto: FeatureRequestDTO) => Promise<void>;
  onUpdateFeature: (
    classId: number,
    featureId: number,
    dto: FeatureRequestDTO,
  ) => Promise<void>;
  onDeleteFeature: (classId: number, featureId: number) => Promise<void>;
  onCreateAction: (
    classId: number,
    featureId: number,
    dto: ActionRequestDTO,
  ) => Promise<void>;
  onUpdateAction: (
    classId: number,
    featureId: number,
    actionId: number,
    dto: ActionRequestDTO,
  ) => Promise<void>;
  onDeleteAction: (
    classId: number,
    featureId: number,
    actionId: number,
  ) => Promise<void>;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
  onCreatePassive: (
    classId: number,
    featureId: number,
    dto: PassiveRequestDTO,
  ) => Promise<void>;
  onUpdatePassive: (
    classId: number,
    featureId: number,
    passiveId: number,
    dto: PassiveRequestDTO,
  ) => Promise<void>;
  onDeletePassive: (
    classId: number,
    featureId: number,
    passiveId: number,
  ) => Promise<void>;
  onCreateEffect: (
    classId: number,
    featureId: number,
    passiveId: number,
    dto: EffectRequestDTO,
  ) => Promise<void>;
  onUpdateEffect: (
    classId: number,
    featureId: number,
    passiveId: number,
    effectType: EffectType,
    effectId: number,
    dto: EffectRequestDTO,
  ) => Promise<void>;
  onDeleteEffect: (
    classId: number,
    featureId: number,
    passiveId: number,
    effectType: EffectType,
    effectId: number,
  ) => Promise<void>;
}

export default function ClassDetail({
  cls,
  onCreateFeature,
  onUpdateFeature,
  onDeleteFeature,
  onCreateAction,
  onUpdateAction,
  onDeleteAction,
  skillDefinitions,
  spells,
  referenceError,
  onCreatePassive,
  onUpdatePassive,
  onDeletePassive,
  onCreateEffect,
  onUpdateEffect,
  onDeleteEffect,
}: ClassDetailProps) {
  const [expandedIds, setExpandedIds] = useState<Set<number>>(new Set());
  const [showCreateModal, setShowCreateModal] = useState(false);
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

  async function handleDeleteFeature(classId: number, featureId: number) {
    setActionError(null);
    try {
      await onDeleteFeature(classId, featureId);
    } catch (err) {
      setActionError((err as Error).message);
    }
  }

  async function handleDeleteAction(
    classId: number,
    featureId: number,
    actionId: number,
  ) {
    setActionError(null);
    try {
      await onDeleteAction(classId, featureId, actionId);
    } catch (err) {
      setActionError((err as Error).message);
    }
  }

  return (
    <div className="flex-1 px-8 py-6">
      <div className="mb-4 flex items-center justify-between">
        <h2 className="text-xl tracking-wide">{cls.name}</h2>
        <button
          onClick={() => setShowCreateModal(true)}
          className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
        >
          + Add Feature
        </button>
      </div>

      {actionError && <p className="mb-4 text-xs text-red-500">{actionError}</p>}

      <div className="flex flex-col gap-2">
        {cls.features.map((feature) => {
          const isExpanded = expandedIds.has(feature.id);
          return (
            <div key={feature.id} className="border border-[#1E1E1E]">
              <div
                onClick={() => toggleExpand(feature.id)}
                className="group flex cursor-pointer items-center gap-2 px-4 py-3 hover:bg-[#141414]"
              >
                {isExpanded ? (
                  <ChevronDown className="size-4 shrink-0" />
                ) : (
                  <ChevronRight className="size-4 shrink-0" />
                )}
                <span className="flex-1 text-sm">
                  {`Level ${feature.level} — ${feature.description}`}
                </span>
                {feature.maxUses != null && (
                  <span className="text-xs text-gray-500">
                    {`${feature.maxUses}× / ${feature.regainAt}`}
                  </span>
                )}
                <button
                  aria-label={`Edit feature ${feature.description}`}
                  onClick={(e) => {
                    e.stopPropagation();
                    setEditingFeature(feature);
                  }}
                  className="hidden shrink-0 group-hover:block"
                >
                  <Pencil className="size-3 text-gray-400 hover:text-[#EDEDED]" />
                </button>
                <button
                  aria-label={`Delete feature ${feature.description}`}
                  onClick={(e) => {
                    e.stopPropagation();
                    if (
                      window.confirm(
                        `Delete "${feature.description}" and every Action, Passive and Effect under it?`,
                      )
                    ) {
                      handleDeleteFeature(cls.id, feature.id);
                    }
                  }}
                  className="hidden shrink-0 group-hover:block"
                >
                  <Trash2 className="size-3 text-gray-400 hover:text-red-400" />
                </button>
              </div>

              {isExpanded && (
                <div className="border-t border-[#1E1E1E] px-4 py-2">
                  <div className="flex justify-end pb-2">
                    <button
                      onClick={() => setActionModalFeature(feature)}
                      className="text-xs text-gray-400 hover:text-[#EDEDED]"
                    >
                      + Add Action
                    </button>
                  </div>
                  {feature.actions.length === 0 ? (
                    <p className="py-1 text-xs text-gray-600">No actions yet.</p>
                  ) : (
                    feature.actions
                      .filter((a) => a.parentActionId === null)
                      .map((topAction) => (
                        <div key={topAction.id}>
                          <ActionRow
                            action={topAction}
                            onEdit={() => setEditingAction({ feature, action: topAction })}
                            onDelete={() =>
                              window.confirm(`Delete "${topAction.description}"?`) &&
                              handleDeleteAction(cls.id, feature.id, topAction.id)
                            }
                          />
                          {feature.actions
                            .filter((a) => a.parentActionId === topAction.id)
                            .map((sub) => (
                              <ActionRow
                                key={sub.id}
                                action={sub}
                                indent
                                onEdit={() => setEditingAction({ feature, action: sub })}
                                onDelete={() =>
                                  window.confirm(`Delete "${sub.description}"?`) &&
                                  handleDeleteAction(cls.id, feature.id, sub.id)
                                }
                              />
                            ))}
                        </div>
                      ))
                  )}
                  <PassiveSection
                    feature={feature}
                    skillDefinitions={skillDefinitions}
                    spells={spells}
                    referenceError={referenceError}
                    onCreatePassive={(dto) => onCreatePassive(cls.id, feature.id, dto)}
                    onUpdatePassive={(passiveId, dto) =>
                      onUpdatePassive(cls.id, feature.id, passiveId, dto)
                    }
                    onDeletePassive={(passiveId) =>
                      onDeletePassive(cls.id, feature.id, passiveId)
                    }
                    onCreateEffect={(passiveId, dto) =>
                      onCreateEffect(cls.id, feature.id, passiveId, dto)
                    }
                    onUpdateEffect={(passiveId, effectType, effectId, dto) =>
                      onUpdateEffect(cls.id, feature.id, passiveId, effectType, effectId, dto)
                    }
                    onDeleteEffect={(passiveId, effectType, effectId) =>
                      onDeleteEffect(cls.id, feature.id, passiveId, effectType, effectId)
                    }
                    onError={setActionError}
                  />
                </div>
              )}
            </div>
          );
        })}
      </div>

      {showCreateModal && (
        <FeatureFormModal
          onClose={() => setShowCreateModal(false)}
          onSubmit={(dto) => onCreateFeature(cls.id, dto)}
        />
      )}

      {editingFeature && (
        <FeatureFormModal
          initial={editingFeature}
          onClose={() => setEditingFeature(null)}
          onSubmit={(dto) => onUpdateFeature(cls.id, editingFeature.id, dto)}
        />
      )}

      {actionModalFeature && (
        <ActionFormModal
          siblingActions={actionModalFeature.actions}
          onClose={() => setActionModalFeature(null)}
          onSubmit={(dto) => onCreateAction(cls.id, actionModalFeature.id, dto)}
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
            onUpdateAction(cls.id, editingAction.feature.id, editingAction.action.id, dto)
          }
        />
      )}
    </div>
  );
}

interface ActionRowProps {
  action: ActionDTO;
  indent?: boolean;
  onEdit: () => void;
  onDelete: () => void;
}

function ActionRow({ action, indent, onEdit, onDelete }: ActionRowProps) {
  return (
    <div
      className={`group flex items-center gap-2 py-1 text-sm text-gray-300 ${indent ? "pl-6" : ""}`}
    >
      <span className="flex-1">
        {`${action.actionType} — ${action.description}`}
      </span>
      {action.isAttack && <span className="text-xs text-red-400">ATK</span>}
      <button
        aria-label={`Edit action ${action.description}`}
        onClick={onEdit}
        className="hidden shrink-0 group-hover:block"
      >
        <Pencil className="size-3 text-gray-400 hover:text-[#EDEDED]" />
      </button>
      <button
        aria-label={`Delete action ${action.description}`}
        onClick={onDelete}
        className="hidden shrink-0 group-hover:block"
      >
        <Trash2 className="size-3 text-gray-400 hover:text-red-400" />
      </button>
    </div>
  );
}
