import { ChevronDown, ChevronRight, Pencil, Trash2 } from "lucide-react";
import {
  ActionDTO,
  EffectRequestDTO,
  FEATURE_KIND_LABELS,
  FeatureDTO,
  PassiveRequestDTO,
  SkillDefinitionDTO,
  SpellSummaryDTO,
} from "@/types/ClassesTypes";
import type { FeatTreeContext, SelectionClassOption } from "@/types/FeatsTypes";
import { formatUsesFormula } from "@/pages/CharacterSheet/BattleView/useFormula";
import ActionList from "./ActionList";
import PassiveSection from "./PassiveSection";
import PickCountsEditor from "./PickCountsEditor";
import { selectionSummary } from "./selectionFields";
import { FeatureTreeApi } from "./FeatureTree";

// The read display: a feature's uses formula, or the legacy maxUses/regainAt
// shape for a feature saved before the formula editor existed (never both --
// see FeatureFormModal's legacy load). null when the feature has no uses at
// all, so the row stays quiet.
function usesSummary(feature: FeatureDTO): string | null {
  if (feature.usesSource == null && feature.maxUses == null) return null;
  const summary = formatUsesFormula({
    usesSource: feature.usesSource ?? "FLAT",
    usesFlat: feature.usesSource != null ? feature.usesFlat : feature.maxUses,
    usesAbility: feature.usesAbility,
    usesPerLevelMultiplier: feature.usesPerLevelMultiplier,
    useRows: feature.useRows,
    regainAt: feature.regainAt,
  });
  return summary === "no uses" ? null : summary;
}

function deleteConfirmText(feature: FeatureDTO, featMode?: FeatTreeContext): string {
  switch (feature.kind) {
    case "CHOICE": {
      // An ABILITY or SPELLS Selection has no options (P4), so don't imply it does.
      const selectionType = feature.selectionType ?? "OPTIONS";
      if (featMode && selectionType !== "OPTIONS") {
        return `Delete "${feature.name}" and every Action, Passive and Effect under it?`;
      }
      return `Delete "${feature.name}", all its options, and every Action, Passive and Effect under them?`;
    }
    case "SUBCLASS_SELECTION":
      return `Delete "${feature.name}"? Subclasses depend on it; this fails while the class has subclasses.`;
    default:
      // An OPTION with nested Selections (feats D6) loses them too.
      if (featMode && feature.kind === "OPTION" && feature.options.length > 0) {
        return `Delete "${feature.name}", its nested Selections, and every Action, Passive and Effect under it?`;
      }
      return `Delete "${feature.name}" and every Action, Passive and Effect under it?`;
  }
}

// One feature row plus its expanded body, rendered by kind:
// GRANTED / OPTION -- description, actions, passives;
// CHOICE -- description, read-only pick counts, then its options as nested
//   cards (each an OPTION with its own actions and passives);
// SUBCLASS_SELECTION -- description and a link to the subclasses.
// Every mutation is routed through `api`, already bound to this feature's
// owner (a class or a subclass) by FeatureTree.
export interface FeatureCardProps {
  feature: FeatureDTO;
  readOnly: boolean;
  // Feature and option ids share one id space, so one set covers both.
  expandedIds: Set<number>;
  onToggle: (featureId: number) => void;
  onEdit: (feature: FeatureDTO) => void;
  onDelete: (feature: FeatureDTO) => void;
  onAddAction: (feature: FeatureDTO) => void;
  onEditAction: (feature: FeatureDTO, action: ActionDTO) => void;
  onDeleteAction: (feature: FeatureDTO, action: ActionDTO) => void;
  onAddOption: (choice: FeatureDTO) => void;
  onOpenSubclasses?: () => void;
  api: FeatureTreeApi;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
  onError: (message: string | null) => void;
  // Feats: no level in the label, CHOICE shown as a Selection (D5, D7).
  featMode?: FeatTreeContext;
  // Backgrounds: no level in the label and no pick-count levels.
  levelless?: boolean;
  // 0 for the root's own features and the options of its Selections, 1 inside
  // a nested Selection. Feats D6 caps nesting at Feat -> Selection -> Option
  // -> Selection, so only depth-0 options offer "+ Selection".
  selectionDepth?: number;
  onAddSelection?: (option: FeatureDTO) => void;
  // Only a class's own tree may flag a proficiency grant first-class-only (A11).
  allowFirstClassOnly?: boolean;
  // B3a: the classes a SPELLS choice's summary names on a class, subclass or
  // species tree (a feat's tree gets them through featMode).
  spellClasses?: SelectionClassOption[];
}

export default function FeatureCard(props: FeatureCardProps) {
  const {
    feature,
    readOnly,
    expandedIds,
    onToggle,
    onEdit,
    onDelete,
    onAddAction,
    onEditAction,
    onDeleteAction,
    onAddOption,
    onOpenSubclasses,
    api,
    skillDefinitions,
    spells,
    referenceError,
    onError,
    featMode,
    levelless = false,
    selectionDepth = 0,
    onAddSelection,
    allowFirstClassOnly = false,
    spellClasses = [],
  } = props;
  const expanded = expandedIds.has(feature.id);
  const label = featMode
    ? feature.kind === "CHOICE"
      ? `${feature.name} (Selection)`
      : feature.name
    : levelless
      ? feature.name
      : feature.kind === "SUBCLASS_SELECTION"
      ? `Level ${feature.level} — ${feature.name} (${FEATURE_KIND_LABELS.SUBCLASS_SELECTION})`
      : `Level ${feature.level} — ${feature.name}`;

  return (
    <div className="border border-[#1E1E1E]">
      <div
        onClick={() => onToggle(feature.id)}
        className="group flex cursor-pointer items-center gap-2 px-4 py-3 hover:bg-[#141414]"
      >
        {expanded ? (
          <ChevronDown className="size-4 shrink-0" />
        ) : (
          <ChevronRight className="size-4 shrink-0" />
        )}
        <span className="flex-1 text-sm">{label}</span>
        {usesSummary(feature) != null && (
          <span className="text-xs text-gray-500">{usesSummary(feature)}</span>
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
                if (window.confirm(deleteConfirmText(feature, featMode))) {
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
          {feature.kind === "CHOICE" ? (
            <>
              <div className="pb-2">
                {featMode ? (
                  <p className="text-xs text-gray-400">{selectionSummary(feature, featMode.classes)}</p>
                ) : levelless ? (
                  <p className="text-xs text-gray-400">
                    {(feature.selectionType ?? "OPTIONS") === "OPTIONS"
                      ? `Picks: ${feature.pickCounts[0]?.picks ?? 1}`
                      : selectionSummary(feature, spellClasses)}
                  </p>
                ) : (
                  <>
                    {/* B3a: a spell choice says its class, restrictions and availability. */}
                    {feature.selectionType === "SPELLS" && (
                      <p className="pb-2 text-xs text-gray-400">{selectionSummary(feature, spellClasses)}</p>
                    )}
                    <PickCountsEditor readOnly rows={feature.pickCounts} featureLevel={feature.level} />
                  </>
                )}
              </div>
              {/* P4: ABILITY and SPELLS Selections have no options. */}
              {(feature.selectionType ?? "OPTIONS") === "OPTIONS" && (
                <>
                  <div className="ml-4 flex flex-col gap-2 pb-2">
                    {feature.options.map((option) => (
                      <FeatureCard key={option.id} {...props} feature={option} />
                    ))}
                  </div>
                  {!readOnly && (
                    <div className="flex justify-end pb-2">
                      <button
                        onClick={() => onAddOption(feature)}
                        className="text-xs text-gray-400 hover:text-[#EDEDED]"
                      >
                        + Add Option
                      </button>
                    </div>
                  )}
                </>
              )}
            </>
          ) : feature.kind === "SUBCLASS_SELECTION" ? (
            onOpenSubclasses && (
              <div className="flex justify-end pb-2">
                <button
                  onClick={onOpenSubclasses}
                  className="border border-[#2A2A2A] bg-[#151515] px-3 py-1 text-xs tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
                >
                  Manage subclasses →
                </button>
              </div>
            )
          ) : (
            <>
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
                allowFirstClassOnly={allowFirstClassOnly}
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
              {featMode &&
                feature.kind === "OPTION" &&
                selectionDepth === 0 &&
                (feature.options.length > 0 || (!readOnly && onAddSelection)) && (
                <div className="ml-4 flex flex-col gap-2 pb-2">
                  {feature.options.map((selection) => (
                    <FeatureCard
                      key={selection.id}
                      {...props}
                      feature={selection}
                      selectionDepth={selectionDepth + 1}
                    />
                  ))}
                  {!readOnly && onAddSelection && (
                    <div className="flex justify-end">
                      <button
                        aria-label={`Add a Selection to ${feature.name}`}
                        onClick={() => onAddSelection(feature)}
                        className="text-xs text-gray-400 hover:text-[#EDEDED]"
                      >
                        + Selection
                      </button>
                    </div>
                  )}
                </div>
              )}
            </>
          )}
        </div>
      )}
    </div>
  );
}
