import { useEffect, useState } from "react";
import { ChevronDown, ChevronRight, Pencil, Trash2 } from "lucide-react";
import {
  ActionDTO,
  ActionRequestDTO,
  CASTER_PROGRESSION_LABELS,
  CASTER_PROGRESSIONS,
  CasterProgression,
  ClassDTO,
  EffectRequestDTO,
  EffectType,
  FeatureDTO,
  FeatureRequestDTO,
  PassiveRequestDTO,
  SkillDefinitionDTO,
  SpellSummaryDTO,
  UpdateClassRequestDTO,
} from "@/types/ClassesTypes";
import ActionFormModal from "./ActionFormModal";
import FeatureFormModal from "./FeatureFormModal";
import ActionList from "./ActionList";
import PassiveSection from "./PassiveSection";
import { buildUpdateClassPayload } from "./classDetailUtils";

export interface ClassDetailProps {
  cls: ClassDTO;
  onUpdateClass: (classId: number, dto: UpdateClassRequestDTO) => Promise<void>;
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
  onUpdateClass,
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

  // Local caster-progression draft. "touched" tracks whether the DM has
  // actually changed the dropdown -- see buildUpdateClassPayload for why
  // that matters: an untouched null must stay null, never harden into NONE.
  const [progression, setProgression] = useState<CasterProgression | null>(cls.casterProgression);
  const [progressionTouched, setProgressionTouched] = useState(false);
  const [progressionError, setProgressionError] = useState<string | null>(null);
  const [savingProgression, setSavingProgression] = useState(false);

  useEffect(() => {
    setProgression(cls.casterProgression);
    setProgressionTouched(false);
    setProgressionError(null);
  }, [cls.id]);

  async function handleSaveProgression() {
    setProgressionError(null);
    setSavingProgression(true);
    try {
      await onUpdateClass(
        cls.id,
        buildUpdateClassPayload(cls.name, progression, progressionTouched),
      );
      setProgressionTouched(false);
    } catch (err) {
      setProgressionError((err as Error).message);
    } finally {
      setSavingProgression(false);
    }
  }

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

      <div className="mb-4">
        <div className="flex items-center gap-3">
          <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
            Caster progression
            <select
              value={progression ?? "NONE"}
              onChange={(e) => {
                setProgression(e.target.value as CasterProgression);
                setProgressionTouched(true);
              }}
              className="border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
            >
              {CASTER_PROGRESSIONS.map((p) => (
                <option key={p} value={p}>
                  {CASTER_PROGRESSION_LABELS[p]}
                </option>
              ))}
            </select>
          </label>
          <button
            onClick={handleSaveProgression}
            disabled={savingProgression}
            className="border border-[#2A2A2A] bg-[#151515] px-3 py-1 text-xs tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
          >
            {savingProgression ? "Saving..." : "Save Progression"}
          </button>
        </div>
        {progressionError && <p className="mt-2 text-xs text-red-500">{progressionError}</p>}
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
                  {`Level ${feature.level} — ${feature.name}`}
                </span>
                {feature.maxUses != null && (
                  <span className="text-xs text-gray-500">
                    {`${feature.maxUses}× / ${feature.regainAt}`}
                  </span>
                )}
                <button
                  aria-label={`Edit feature ${feature.name}`}
                  onClick={(e) => {
                    e.stopPropagation();
                    setEditingFeature(feature);
                  }}
                  className="hidden shrink-0 group-hover:block"
                >
                  <Pencil className="size-3 text-gray-400 hover:text-[#EDEDED]" />
                </button>
                <button
                  aria-label={`Delete feature ${feature.name}`}
                  onClick={(e) => {
                    e.stopPropagation();
                    if (
                      window.confirm(
                        `Delete "${feature.name}" and every Action, Passive and Effect under it?`,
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
                  <p className="pb-2 text-xs text-gray-500">{feature.description}</p>
                  <div className="flex justify-end pb-2">
                    <button
                      onClick={() => setActionModalFeature(feature)}
                      className="text-xs text-gray-400 hover:text-[#EDEDED]"
                    >
                      + Add Action
                    </button>
                  </div>
                  <ActionList
                    actions={feature.actions}
                    onEdit={(action) => setEditingAction({ feature, action })}
                    onDelete={(action) => {
                      if (window.confirm(`Delete "${action.name}"?`)) {
                        handleDeleteAction(cls.id, feature.id, action.id);
                      }
                    }}
                  />
                  <PassiveSection
                    passives={feature.passives}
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
