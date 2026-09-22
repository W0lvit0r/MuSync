import { ChevronDown, ChevronRight, Pencil, Trash2 } from "lucide-react";
import {
  ActionDTO,
  EffectRequestDTO,
  FeatureDTO,
  PassiveRequestDTO,
  SkillDefinitionDTO,
  SpellSummaryDTO,
} from "@/types/ClassesTypes";
import ActionList from "./ActionList";
import PassiveSection from "./PassiveSection";
import { FeatureTreeApi } from "./FeatureTree";

// One feature row plus its expanded body (description, actions, passives).
// Every mutation is routed through `api`, already bound to this feature's
// owner (a class or a subclass) by FeatureTree.
export interface FeatureCardProps {
  feature: FeatureDTO;
  readOnly: boolean;
  expanded: boolean;
  onToggle: () => void;
  onEdit: (feature: FeatureDTO) => void;
  onDelete: (feature: FeatureDTO) => void;
  onAddAction: (feature: FeatureDTO) => void;
  onEditAction: (feature: FeatureDTO, action: ActionDTO) => void;
  onDeleteAction: (feature: FeatureDTO, action: ActionDTO) => void;
  api: FeatureTreeApi;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
  onError: (message: string | null) => void;
}

export default function FeatureCard({
  feature,
  readOnly,
  expanded,
  onToggle,
  onEdit,
  onDelete,
  onAddAction,
  onEditAction,
  onDeleteAction,
  api,
  skillDefinitions,
  spells,
  referenceError,
  onError,
}: FeatureCardProps) {
  return (
    <div className="border border-[#1E1E1E]">
      <div
        onClick={onToggle}
        className="group flex cursor-pointer items-center gap-2 px-4 py-3 hover:bg-[#141414]"
      >
        {expanded ? (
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
        {!readOnly && (
          <>
            <button
              aria-label={`Edit feature ${feature.name}`}
              onClick={(e) => {
                e.stopPropagation();
                onEdit(feature);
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
                  onDelete(feature);
                }
              }}
              className="hidden shrink-0 group-hover:block"
            >
              <Trash2 className="size-3 text-gray-400 hover:text-red-400" />
            </button>
          </>
        )}
      </div>

      {expanded && (
        <div className="border-t border-[#1E1E1E] px-4 py-2">
          <p className="pb-2 text-xs text-gray-500">{feature.description}</p>
          {!readOnly && (
            <div className="flex justify-end pb-2">
              <button
                onClick={() => onAddAction(feature)}
                className="text-xs text-gray-400 hover:text-[#EDEDED]"
              >
                + Add Action
              </button>
            </div>
          )}
          <ActionList
            readOnly={readOnly}
            actions={feature.actions}
            onEdit={(action) => onEditAction(feature, action)}
            onDelete={(action) => {
              if (window.confirm(`Delete "${action.name}"?`)) {
                onDeleteAction(feature, action);
              }
            }}
          />
          <PassiveSection
            readOnly={readOnly}
            passives={feature.passives}
            skillDefinitions={skillDefinitions}
            spells={spells}
            referenceError={referenceError}
            onCreatePassive={(dto: PassiveRequestDTO) => api.createPassive(feature.id, dto)}
            onUpdatePassive={(passiveId, dto: PassiveRequestDTO) =>
              api.updatePassive(feature.id, passiveId, dto)
            }
            onDeletePassive={(passiveId) => api.deletePassive(feature.id, passiveId)}
            onCreateEffect={(passiveId, dto: EffectRequestDTO) =>
              api.createEffect(feature.id, passiveId, dto)
            }
            onUpdateEffect={(passiveId, effectType, effectId, dto: EffectRequestDTO) =>
              api.updateEffect(feature.id, passiveId, effectType, effectId, dto)
            }
            onDeleteEffect={(passiveId, effectType, effectId) =>
              api.deleteEffect(feature.id, passiveId, effectType, effectId)
            }
            onError={onError}
          />
        </div>
      )}
    </div>
  );
}
