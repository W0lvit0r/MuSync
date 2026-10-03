import { useEffect, useState } from "react";
import {
  ActionRequestDTO,
  CASTER_PROGRESSION_LABELS,
  ClassDTO,
  ClassEntryDTO,
  ClassSpellBudgetRowDTO,
  EffectRequestDTO,
  EffectType,
  FeatureRequestDTO,
  isGlobalClass,
  OptionRequestDTO,
  PassiveRequestDTO,
  SkillDefinitionDTO,
  SpellSummaryDTO,
  SubclassGroupDTO,
  UpdateClassRequestDTO,
} from "@/types/ClassesTypes";
import { useProficiencyLabels } from "@/hooks/useProficiencyLabels";
import FeatureFormModal from "./FeatureFormModal";
import ClassRulesEditor from "./ClassRulesEditor";
import ClassBudgetsEditor from "./ClassBudgetsEditor";
import ClassReplacesPicker from "./ClassReplacesPicker";
import ClassEntryAssignment from "./ClassEntryAssignment";
import FeatureTree, { FeatureTreeApi } from "./FeatureTree";

export interface ClassDetailProps {
  cls: ClassDTO;
  onUpdateClass: (classId: number, dto: UpdateClassRequestDTO) => Promise<void>;
  onUpdateBudgets: (classId: number, rows: ClassSpellBudgetRowDTO[]) => Promise<void>;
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
  // Every global class, for the replaces picker.
  globals: ClassDTO[];
  onSetReplaces: (classId: number, replacesClassId: number | null) => Promise<void>;
  onCopy: (classId: number) => Promise<ClassDTO>;
  // Every class (global and homebrew), for class-entry assignment.
  allClasses: ClassDTO[];
  classEntries: ClassEntryDTO[];
  classEntriesError: string | null;
  onAssignClassEntry: (entryId: number, classId: number) => Promise<void>;
  onCreateOption: (classId: number, choiceId: number, dto: OptionRequestDTO) => Promise<void>;
  // Opens the Subclasses view filtered to this class (F1).
  onOpenSubclasses: (classId: number) => void;
  // Every subclass group in the campaign, for class-entry subclass assignment.
  subclassGroups: SubclassGroupDTO[];
  // The groups' load error, shown above the class-entry assignment.
  subclassGroupsError?: string | null;
  onAssignSubclass: (entryId: number, subclassId: number | null) => Promise<void>;
}

export default function ClassDetail({
  cls,
  onUpdateClass,
  onUpdateBudgets,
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
  globals,
  onSetReplaces,
  onCopy,
  allClasses,
  classEntries,
  classEntriesError,
  onAssignClassEntry,
  onCreateOption,
  onOpenSubclasses,
  subclassGroups,
  subclassGroupsError = null,
  onAssignSubclass,
}: ClassDetailProps) {
  const { labels: proficiencyLabels } = useProficiencyLabels();
  const spellClasses = allClasses.map((c) => ({ id: c.id, name: c.name }));
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [copying, setCopying] = useState(false);
  const [copyError, setCopyError] = useState<string | null>(null);
  // Set when a copy came back without replacing its source. Remembers both
  // ids so the notice stays visible after the view selects the copy, and
  // disappears once the DM moves on to any other class.
  const [copyNotice, setCopyNotice] = useState<{
    sourceId: number;
    copyId: number;
    text: string;
  } | null>(null);

  // A global (SRD) class is shared by every campaign; the backend 404s any
  // edit to it, so every add/edit/delete control is hidden.
  const readOnly = isGlobalClass(cls);
  // A class has at most one SUBCLASS_SELECTION, so it is offered only once.
  const hasSelection = cls.features.some((f) => f.kind === "SUBCLASS_SELECTION");

  const treeApi: FeatureTreeApi = {
    updateFeature: (featureId, dto) => onUpdateFeature(cls.id, featureId, dto),
    deleteFeature: (featureId) => onDeleteFeature(cls.id, featureId),
    createOption: (choiceId, dto) => onCreateOption(cls.id, choiceId, dto),
    createAction: (featureId, dto) => onCreateAction(cls.id, featureId, dto),
    updateAction: (featureId, actionId, dto) => onUpdateAction(cls.id, featureId, actionId, dto),
    deleteAction: (featureId, actionId) => onDeleteAction(cls.id, featureId, actionId),
    createPassive: (featureId, dto) => onCreatePassive(cls.id, featureId, dto),
    updatePassive: (featureId, passiveId, dto) => onUpdatePassive(cls.id, featureId, passiveId, dto),
    deletePassive: (featureId, passiveId) => onDeletePassive(cls.id, featureId, passiveId),
    createEffect: (featureId, passiveId, dto) => onCreateEffect(cls.id, featureId, passiveId, dto),
    updateEffect: (featureId, passiveId, effectType, effectId, dto) =>
      onUpdateEffect(cls.id, featureId, passiveId, effectType, effectId, dto),
    deleteEffect: (featureId, passiveId, effectType, effectId) =>
      onDeleteEffect(cls.id, featureId, passiveId, effectType, effectId),
  };

  useEffect(() => {
    setCopyError(null);
  }, [cls.id]);

  async function handleCopy() {
    setCopyError(null);
    setCopyNotice(null);
    setCopying(true);
    const source = cls;
    try {
      const copy = await onCopy(source.id);
      if (copy.replacesClassId === null) {
        setCopyNotice({
          sourceId: source.id,
          copyId: copy.id,
          text: `Another class in this campaign already replaces ${source.name}, so the copy doesn't replace it.`,
        });
      }
    } catch (err) {
      setCopyError((err as Error).message);
    } finally {
      setCopying(false);
    }
  }

  const visibleCopyNotice =
    copyNotice && (cls.id === copyNotice.sourceId || cls.id === copyNotice.copyId)
      ? copyNotice.text
      : null;

  return (
    <div className="flex-1 px-8 py-6">
      <div className="mb-4 flex items-center justify-between">
        <div className="flex items-center gap-3">
          <h2 className="text-xl tracking-wide">{cls.name}</h2>
          {readOnly && (
            <span className="border border-[#2A2A2A] px-2 py-0.5 text-xs tracking-wide text-gray-500">
              Read-only SRD class
            </span>
          )}
        </div>
        {readOnly ? (
          <button
            onClick={handleCopy}
            disabled={copying}
            className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
          >
            {copying ? "Copying..." : "Copy as homebrew"}
          </button>
        ) : (
          <button
            onClick={() => setShowCreateModal(true)}
            className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
          >
            + Add Feature
          </button>
        )}
      </div>

      {copyError && <p className="mb-4 text-xs text-red-500">{copyError}</p>}
      {visibleCopyNotice && (
        <p className="mb-4 text-xs tracking-wide text-gray-400">{visibleCopyNotice}</p>
      )}

      {readOnly ? (
        <div className="mb-4 flex flex-col gap-1 text-xs tracking-wide text-gray-500">
          <p>{`Hit die: ${cls.hitDie ?? "—"}`}</p>
          <p>{`Main abilities: ${cls.mainAbilities.length > 0 ? cls.mainAbilities.join(", ") : "—"}`}</p>
          <p>{`Saving throws: ${cls.savingThrowProficiencies.length > 0 ? cls.savingThrowProficiencies.join(", ") : "—"}`}</p>
          <p>{`Spellcasting: ${cls.spellcastingAbility ?? "—"}`}</p>
          <p>
            {`Caster progression: ${
              cls.casterProgression ? CASTER_PROGRESSION_LABELS[cls.casterProgression] : "—"
            }`}
          </p>
        </div>
      ) : (
        <>
          <ClassReplacesPicker
            cls={cls}
            globals={globals}
            onSave={(replacesClassId) => onSetReplaces(cls.id, replacesClassId)}
          />
          <ClassRulesEditor cls={cls} onSave={(dto) => onUpdateClass(cls.id, dto)} />
          <ClassBudgetsEditor cls={cls} onSave={(rows) => onUpdateBudgets(cls.id, rows)} />
        </>
      )}

      {subclassGroupsError && (
        <p className="mb-4 text-xs text-red-500">{subclassGroupsError}</p>
      )}

      {classEntriesError ? (
        <p className="mb-4 text-xs text-red-500">{classEntriesError}</p>
      ) : (
        <ClassEntryAssignment
          entries={classEntries}
          classes={allClasses}
          onAssign={onAssignClassEntry}
          subclassGroups={subclassGroups}
          onAssignSubclass={onAssignSubclass}
        />
      )}

      <FeatureTree
        features={cls.features}
        readOnly={readOnly}
        api={treeApi}
        skillDefinitions={skillDefinitions}
        spells={spells}
        referenceError={referenceError}
        onOpenSubclasses={() => onOpenSubclasses(cls.id)}
        allowFirstClassOnly
        spellClasses={spellClasses}
      />

      {showCreateModal && (
        <FeatureFormModal
          skills={skillDefinitions}
          proficiencyLabels={proficiencyLabels}
          spellClasses={spellClasses}
          classFeature
          allowedKinds={hasSelection ? ["GRANTED", "CHOICE"] : ["GRANTED", "CHOICE", "SUBCLASS_SELECTION"]}
          onClose={() => setShowCreateModal(false)}
          onSubmit={(dto) => onCreateFeature(cls.id, dto)}
        />
      )}
    </div>
  );
}
