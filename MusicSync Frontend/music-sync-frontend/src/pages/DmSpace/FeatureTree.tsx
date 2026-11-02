import { useState } from "react";
import {
  ActionDTO,
  ActionRequestDTO,
  EffectRequestDTO,
  EffectType,
  FeatureDTO,
  FeatureRequestDTO,
  OptionRequestDTO,
  PassiveRequestDTO,
  SkillDefinitionDTO,
  SpellSummaryDTO,
} from "@/types/ClassesTypes";
import { useProficiencyLabels } from "@/hooks/useProficiencyLabels";
import type { FeatTreeContext, SelectionClassOption } from "@/types/FeatsTypes";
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
  createOption: (choiceId: number, dto: OptionRequestDTO) => Promise<void>;
  // Feats only (D6): a nested Selection under an OPTION of a top-level
  // Selection. Class, subclass and species APIs leave it out.
  createSelection?: (optionId: number, dto: FeatureRequestDTO) => Promise<void>;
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
  // Shown on a SUBCLASS_SELECTION feature as "Manage subclasses →".
  onOpenSubclasses?: () => void;
  // Lowest level a (non-option) feature edit may use, e.g. a subclass's
  // selection level.
  minLevel?: number;
  // The level field's label, e.g. "Character level" for a species (species D8).
  levelLabel?: string;
  // A feat's tree (feats D5-D7): no levels, Selections instead of Choices.
  featMode?: FeatTreeContext;
  // A background's tree: parts have no level (no label prefix, no level field),
  // and a Choice stays flat (no nested Selections).
  levelless?: boolean;
  // A class's own tree (A11): proficiency grants may be first-class-only.
  // Subclass, species and feat trees leave it off.
  allowFirstClassOnly?: boolean;
  // B3a: the classes a SPELLS Selection on a class, subclass or species
  // feature can name (a feat's tree gets them through featMode).
  spellClasses?: SelectionClassOption[];
}

export default function FeatureTree({
  features,
  readOnly,
  api,
  skillDefinitions,
  spells,
  referenceError,
  onOpenSubclasses,
  minLevel,
  levelLabel,
  featMode,
  levelless = false,
  allowFirstClassOnly = false,
  spellClasses,
}: FeatureTreeProps) {
  const { labels: proficiencyLabels } = useProficiencyLabels();
  const [expandedIds, setExpandedIds] = useState<Set<number>>(new Set());
  const [editingFeature, setEditingFeature] = useState<FeatureDTO | null>(null);
  const [choiceForNewOption, setChoiceForNewOption] = useState<FeatureDTO | null>(null);
  const [optionForNewSelection, setOptionForNewSelection] = useState<FeatureDTO | null>(null);
  const [actionModalFeature, setActionModalFeature] = useState<FeatureDTO | null>(null);
  const [editingAction, setEditingAction] = useState<{ feature: FeatureDTO; action: ActionDTO } | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  // Mirrors FeatureCard's own usesSource/maxUses check (the read display's
  // "no uses configured" gate) -- an action's useCost > 1 is only legal
  // when its owning feature actually has uses.
  function featureHasUses(feature: FeatureDTO): boolean {
    return feature.usesSource != null || feature.maxUses != null;
  }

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
            expandedIds={expandedIds}
            onToggle={toggleExpand}
            onEdit={(f) => setEditingFeature(f)}
            onDelete={(f) => handleDeleteFeature(f.id)}
            onAddAction={(f) => setActionModalFeature(f)}
            onEditAction={(f, action) => setEditingAction({ feature: f, action })}
            onDeleteAction={(f, action) => handleDeleteAction(f.id, action.id)}
            onAddOption={(choice) => setChoiceForNewOption(choice)}
            onOpenSubclasses={onOpenSubclasses}
            api={api}
            skillDefinitions={skillDefinitions}
            spells={spells}
            referenceError={referenceError}
            onError={setActionError}
            featMode={featMode}
            levelless={levelless}
            allowFirstClassOnly={allowFirstClassOnly}
            spellClasses={spellClasses}
            onAddSelection={featMode ? (option) => setOptionForNewSelection(option) : undefined}
          />
        ))}
      </div>

      {editingFeature && (
        <FeatureFormModal
          initial={editingFeature}
          variant={editingFeature.kind === "OPTION" ? "option" : "feature"}
          minLevel={editingFeature.kind === "OPTION" ? undefined : minLevel}
          levelLabel={levelLabel}
          featMode={featMode}
          levelless={levelless}
          skills={skillDefinitions}
          proficiencyLabels={proficiencyLabels}
          classFeature={allowFirstClassOnly}
          spellClasses={spellClasses}
          onClose={() => setEditingFeature(null)}
          onSubmit={(dto) => api.updateFeature(editingFeature.id, dto)}
        />
      )}

      {choiceForNewOption && (
        <FeatureFormModal
          variant="option"
          onClose={() => setChoiceForNewOption(null)}
          onSubmit={(dto) => {
            const withUses = dto.usesSource !== undefined;
            return api.createOption(choiceForNewOption.id, {
              name: dto.name ?? "",
              description: dto.description,
              ...(withUses
                ? {
                    usesSource: dto.usesSource,
                    regainAt: dto.regainAt,
                    useRows: dto.useRows,
                    ...(dto.usesFlat !== undefined ? { usesFlat: dto.usesFlat } : {}),
                    ...(dto.usesAbility !== undefined ? { usesAbility: dto.usesAbility } : {}),
                    ...(dto.usesPerLevelMultiplier !== undefined
                      ? { usesPerLevelMultiplier: dto.usesPerLevelMultiplier }
                      : {}),
                  }
                : {}),
            });
          }}
        />
      )}

      {/* Invariant: every featMode caller supplies api.createSelection (FeatDetail passes a FeatTreeApi where it's required). */}
      {optionForNewSelection && featMode && api.createSelection && (
        <FeatureFormModal
          allowedKinds={["CHOICE"]}
          featMode={featMode}
          skills={skillDefinitions}
          proficiencyLabels={proficiencyLabels}
          onClose={() => setOptionForNewSelection(null)}
          onSubmit={(dto) => api.createSelection!(optionForNewSelection.id, dto)}
        />
      )}

      {actionModalFeature && (
        <ActionFormModal
          siblingActions={actionModalFeature.actions}
          featureHasUses={featureHasUses(actionModalFeature)}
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
          featureHasUses={featureHasUses(editingAction.feature)}
          onClose={() => setEditingAction(null)}
          onSubmit={(dto) =>
            api.updateAction(editingAction.feature.id, editingAction.action.id, dto)
          }
        />
      )}
    </>
  );
}
