import { useEffect, useState } from "react";
import type { SelectionClassOption } from "@/types/FeatsTypes";
import {
  CASTER_PROGRESSIONS,
  CASTER_PROGRESSION_LABELS,
  CasterProgression,
  ClassSpellBudgetRowDTO,
  MAIN_ABILITIES,
  MainAbility,
  SkillDefinitionDTO,
  SpellSummaryDTO,
  SubclassDTO,
  isReadOnlySubclass,
} from "@/types/ClassesTypes";
import type { SubclassTreeApi } from "@/hooks/useSubclassesData";
import ClassBudgetsEditor from "./ClassBudgetsEditor";
import { useProficiencyLabels } from "@/hooks/useProficiencyLabels";
import FeatureFormModal from "./FeatureFormModal";
import FeatureTree from "./FeatureTree";

// The select's sentinel for "no override" -- distinct from every real
// CasterProgression value, which are all non-empty enum names.
const INHERIT_VALUE = "";

export interface SubclassDetailProps {
  // The occurrence selected in the list: its `inherited` flag is the one
  // of the group it was picked from.
  subclass: SubclassDTO;
  // The group's selection level, a hint for the create and edit modals. The backend
  // minimum can be higher; its 400 message shows inline in the modal.
  selectionLevel: number;
  onRename: (name: string) => Promise<void>;
  onDelete: () => Promise<void>;
  api: SubclassTreeApi;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  // The classes a SPELLS Selection can name.
  spellClasses?: SelectionClassOption[];
  referenceError: string | null;
  // Caster-progression override (Task 7). Selecting a real value PUTs it;
  // selecting "Inherit from class" always clears through the dedicated
  // DELETE route -- a PUT can never send null to mean "clear."
  onSetCasterProgression: (casterProgression: CasterProgression) => Promise<void>;
  onClearCasterProgression: () => Promise<void>;
  // Own spellcasting ability. Only a real ability can be PUT; Inherit on
  // either select clears both through onClearCasterProgression.
  onSetSpellcastingAbility: (ability: MainAbility) => Promise<void>;
  // The class whose spell list a casting subclass uses; null = its class's list.
  onSetSpellListClass: (classId: number | null) => Promise<void>;
  // The subclass's real spell-budget rows, fetched by the caller (the
  // group listing this subclass came from never carries them -- see
  // useSubclassesData.loadSubclassBudgets) and cached there.
  // budgetsLoaded distinguishes "not fetched yet" from "genuinely no rows,"
  // remounting the budgets editor once real data replaces the initial []
  // (ClassBudgetsEditor only re-syncs from its cls.id, not its budgets).
  // Saving is gated on budgetsLoaded (via ClassBudgetsEditor's `disabled`
  // prop): while it's false -- still loading, or the load failed -- a Save
  // click must not be able to PUT the still-blank [] and wipe stored rows.
  budgets: ClassSpellBudgetRowDTO[];
  budgetsLoaded: boolean;
  // The caller's most recent load-failure message, or null once a load has
  // succeeded. A failure keeps budgetsLoaded false forever until a retry
  // succeeds, so this is shown instead of a silent blank editor.
  budgetsError: string | null;
  onRetryLoadBudgets: () => void;
  onSaveBudgets: (rows: ClassSpellBudgetRowDTO[]) => Promise<void>;
}

export default function SubclassDetail({
  subclass,
  selectionLevel,
  onRename,
  onDelete,
  api,
  skillDefinitions,
  spells,
  spellClasses,
  referenceError,
  onSetCasterProgression,
  onClearCasterProgression,
  onSetSpellcastingAbility,
  onSetSpellListClass,
  budgets,
  budgetsLoaded,
  budgetsError,
  onRetryLoadBudgets,
  onSaveBudgets,
}: SubclassDetailProps) {
  const { labels: proficiencyLabels } = useProficiencyLabels();
  const readOnly = isReadOnlySubclass(subclass);
  const [nameValue, setNameValue] = useState(subclass.name);
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [casterProgressionError, setCasterProgressionError] = useState<string | null>(null);
  const [savingCasterProgression, setSavingCasterProgression] = useState(false);

  useEffect(() => {
    setNameValue(subclass.name);
  }, [subclass.name]);

  const spellListClassId = subclass.spellListClassId ?? null;
  const spellListClassName =
    spellListClassId === null
      ? null
      : spellClasses?.find((c) => c.id === spellListClassId)?.name ?? `Class #${spellListClassId}`;
  const casts = !!subclass.casterProgression && subclass.casterProgression !== "NONE";
  // A stored class missing from the list is kept and shown as "Class #id".
  const missingSpellListClass =
    spellListClassId !== null && !spellClasses?.some((c) => c.id === spellListClassId);

  async function handleRename() {
    const trimmed = nameValue.trim();
    if (!trimmed) {
      setError("Name is required.");
      return;
    }
    if (trimmed.length > 120) {
      setError("Name must be at most 120 characters.");
      return;
    }
    setError(null);
    setSaving(true);
    try {
      await onRename(trimmed);
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSaving(false);
    }
  }

  async function handleDelete() {
    if (!window.confirm(`Delete "${subclass.name}" and every feature under it?`)) return;
    setError(null);
    setDeleting(true);
    try {
      await onDelete();
    } catch (err) {
      setError((err as Error).message);
      setDeleting(false);
    }
  }

  async function handleSpellcastingAbilityChange(value: string) {
    setCasterProgressionError(null);
    setSavingCasterProgression(true);
    try {
      // Inherit goes through the DELETE route: the backend clears the
      // progression and the ability together, even if progression is null.
      if (value === INHERIT_VALUE) {
        await onClearCasterProgression();
      } else {
        await onSetSpellcastingAbility(value as MainAbility);
      }
    } catch (err) {
      setCasterProgressionError((err as Error).message);
    } finally {
      setSavingCasterProgression(false);
    }
  }

  async function handleSpellListChange(value: string) {
    setCasterProgressionError(null);
    setSavingCasterProgression(true);
    try {
      await onSetSpellListClass(value === INHERIT_VALUE ? null : Number(value));
    } catch (err) {
      setCasterProgressionError((err as Error).message);
    } finally {
      setSavingCasterProgression(false);
    }
  }

  async function handleCasterProgressionChange(value: string) {
    setCasterProgressionError(null);
    setSavingCasterProgression(true);
    try {
      if (value === INHERIT_VALUE) {
        await onClearCasterProgression();
      } else {
        await onSetCasterProgression(value as CasterProgression);
      }
    } catch (err) {
      setCasterProgressionError((err as Error).message);
    } finally {
      setSavingCasterProgression(false);
    }
  }

  return (
    <div className="flex-1 px-8 py-6">
      <div className="mb-4 flex items-center justify-between">
        <div className="flex items-center gap-3">
          <h2 className="text-xl tracking-wide">{subclass.name}</h2>
          {readOnly && (
            <span className="border border-[#2A2A2A] px-2 py-0.5 text-xs tracking-wide text-gray-500">
              {subclass.inherited
                ? `Inherited from ${subclass.className} (read-only)`
                : "SRD subclass (read-only)"}
            </span>
          )}
        </div>
        {!readOnly && (
          <div className="flex gap-3">
            <button
              onClick={handleDelete}
              disabled={deleting}
              aria-label="Delete subclass"
              className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A] hover:text-red-400 disabled:cursor-not-allowed disabled:opacity-40"
            >
              Delete
            </button>
            <button
              onClick={() => setShowCreateModal(true)}
              className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
            >
              + Add Feature
            </button>
          </div>
        )}
      </div>

      {!readOnly && (
        <div className="mb-4 flex items-center gap-2">
          <input
            type="text"
            aria-label="Subclass name"
            value={nameValue}
            onChange={(e) => setNameValue(e.target.value)}
            className="w-72 border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
          <button
            onClick={handleRename}
            disabled={saving || nameValue.trim() === subclass.name}
            aria-label="Save name"
            className="border border-[#2A2A2A] bg-[#151515] px-3 py-1 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
          >
            {saving ? "Saving..." : "Save"}
          </button>
        </div>
      )}

      {error && <p className="mb-4 text-xs text-red-500">{error}</p>}

      {spellListClassName && (
        <p className="mb-4 text-sm text-gray-400">{`Spell list: ${spellListClassName}`}</p>
      )}

      {!readOnly && (
        <div className="mb-4 flex items-center gap-2">
          <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
            Caster progression
            <select
              aria-label="Caster progression"
              value={subclass.casterProgression ?? INHERIT_VALUE}
              disabled={savingCasterProgression}
              onChange={(e) => handleCasterProgressionChange(e.target.value)}
              className="border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
            >
              <option value={INHERIT_VALUE}>
                {subclass.spellcastingAbility
                  ? "Inherit from class (also resets spellcasting ability)"
                  : "Inherit from class"}
              </option>
              {CASTER_PROGRESSIONS.map((p) => (
                <option key={p} value={p}>
                  {CASTER_PROGRESSION_LABELS[p]}
                </option>
              ))}
            </select>
          </label>
          <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
            Spellcasting ability
            <select
              aria-label="Spellcasting ability"
              value={subclass.spellcastingAbility ?? INHERIT_VALUE}
              disabled={savingCasterProgression}
              onChange={(e) => handleSpellcastingAbilityChange(e.target.value)}
              className="border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
            >
              <option value={INHERIT_VALUE}>
                Inherit from class (also resets caster progression)
              </option>
              {MAIN_ABILITIES.map((a) => (
                <option key={a} value={a}>
                  {a}
                </option>
              ))}
            </select>
          </label>
          {casts && (
            <label className="flex flex-col gap-0.5 text-xs tracking-wide text-gray-500">
              <span className="flex items-center gap-2">
                Spell list
                <select
                  aria-label="Spell list"
                  value={spellListClassId ?? INHERIT_VALUE}
                  disabled={savingCasterProgression}
                  onChange={(e) => handleSpellListChange(e.target.value)}
                  className="border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
                >
                  <option value={INHERIT_VALUE}>Its class's list</option>
                  {(spellClasses ?? []).map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                  {missingSpellListClass && (
                    <option value={spellListClassId!}>{`Class #${spellListClassId}`}</option>
                  )}
                </select>
              </span>
              <span>The class whose spell list this subclass chooses from.</span>
            </label>
          )}
        </div>
      )}
      {casterProgressionError && (
        <p className="mb-4 text-xs text-red-500">{casterProgressionError}</p>
      )}

      {!readOnly && (
        <>
          {!budgetsLoaded && !budgetsError && (
            <p className="mb-2 text-xs tracking-wide text-gray-500">Loading budgets…</p>
          )}
          {budgetsError && (
            <div className="mb-2 flex items-center gap-2 text-xs text-red-500">
              <span>{budgetsError}</span>
              <button
                onClick={onRetryLoadBudgets}
                className="border border-[#2A2A2A] bg-[#151515] px-2 py-0.5 text-xs tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
              >
                Retry
              </button>
            </div>
          )}
          <ClassBudgetsEditor
            key={`${subclass.id}-${budgetsLoaded}`}
            cls={{ id: subclass.id, budgets }}
            onSave={onSaveBudgets}
            disabled={!budgetsLoaded}
          />
        </>
      )}

      <FeatureTree
        features={subclass.features}
        readOnly={readOnly}
        api={api}
        skillDefinitions={skillDefinitions}
        spells={spells}
        referenceError={referenceError}
        minLevel={selectionLevel}
        spellClasses={spellClasses}
      />

      {showCreateModal && (
        <FeatureFormModal
          spellClasses={spellClasses}
          skills={skillDefinitions}
          proficiencyLabels={proficiencyLabels}
          allowedKinds={["GRANTED", "CHOICE"]}
          minLevel={selectionLevel}
          onClose={() => setShowCreateModal(false)}
          onSubmit={(dto) => api.createFeature(dto)}
        />
      )}
    </div>
  );
}
