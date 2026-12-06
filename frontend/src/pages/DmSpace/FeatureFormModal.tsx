import { useState } from "react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import { Ability } from "@/types/CharacterSheetTypes";
import {
  FEATURE_KIND_LABELS,
  FeatureDTO,
  FeatureKind,
  FeatureRequestDTO,
  MAIN_ABILITIES,
  PickCountRow,
  REGAIN_AT_OPTIONS,
  RegainAt,
  SkillDefinitionDTO,
  USES_SOURCES,
  USES_SOURCE_LABELS,
  UsesSource,
  UseRowDTO,
  validatePickCounts,
  validateUsesFormula,
} from "@/types/ClassesTypes";
import { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import type { FeatTreeContext, SelectionClassOption } from "@/types/FeatsTypes";
import PickCountsEditor from "./PickCountsEditor";
import SelectionFieldsEditor from "./SelectionFieldsEditor";
import UseRowsEditor from "./UseRowsEditor";
import {
  SelectionFieldsValue,
  defaultSelectionFields,
  selectionFieldsOf,
  selectionRequestFields,
  validateSelection,
} from "./selectionFields";

// Legacy load (backend contract item 13 / brief): a feature saved before the
// uses-formula editor existed carries only maxUses/regainAt. It loads as a
// FLAT formula with usesFlat = maxUses; the wire body never sends maxUses
// again from here on.
function initialUsesSource(f?: FeatureDTO): UsesSource {
  return f?.usesSource ?? "FLAT";
}

function initialUsesFlat(f?: FeatureDTO): number {
  if (f?.usesSource === "FLAT" && f.usesFlat != null) return f.usesFlat;
  if (f?.usesSource == null && f?.maxUses != null) return f.maxUses;
  return 1;
}

function initialAbilityBonus(f?: FeatureDTO): string {
  if (f?.usesSource === "ABILITY_MODIFIER" && f.usesFlat != null) return String(f.usesFlat);
  return "";
}

export interface FeatureFormModalProps {
  initial?: FeatureDTO;
  // "option" edits a CHOICE's OPTION child: no kind and no level (F4).
  variant?: "feature" | "option";
  // Create only; the kind is fixed once a feature exists.
  allowedKinds?: FeatureKind[];
  minLevel?: number;
  levelLabel?: string;
  // Feats: a feat's parts have no level (D5), so the field is hidden and 1 is
  // sent. A CHOICE is labelled "Selection", and its pick count is one number
  // stored as a single row at level 1 (D8).
  featMode?: FeatTreeContext;
  // Backgrounds: a part has no level either, so the field is hidden and 1 is
  // sent. Unlike featMode a CHOICE stays a flat Choice of Options or
  // Proficiency, with one Picks number (stored as a single row at level 1).
  levelless?: boolean;
  // For a PROFICIENCY Selection's allowed list; the class scope shows only on
  // a class feature.
  skills?: SkillDefinitionDTO[];
  proficiencyLabels?: ProficiencyLabelsDTO | null;
  classFeature?: boolean;
  // B3a: the classes a SPELLS Selection can name on a class, subclass or
  // species feature (a feat gets them through featMode).
  spellClasses?: SelectionClassOption[];
  onClose: () => void;
  onSubmit: (dto: FeatureRequestDTO) => Promise<void>;
}

export default function FeatureFormModal({
  initial,
  variant = "feature",
  allowedKinds,
  minLevel,
  levelLabel = "Level",
  featMode,
  levelless: levellessProp = false,
  skills = [],
  proficiencyLabels = null,
  classFeature = false,
  spellClasses = [],
  onClose,
  onSubmit,
}: FeatureFormModalProps) {
  // featSelections: a feat's Selections; levelless: no level at all (feats and backgrounds).
  const featSelections = featMode !== undefined;
  const levelless = featSelections || levellessProp;
  const startLevel = levelless ? 1 : initial?.level ?? Math.max(1, minLevel ?? 1);
  const [name, setName] = useState(initial?.name ?? "");
  const [level, setLevel] = useState(startLevel);
  const [description, setDescription] = useState(initial?.description ?? "");
  const [limitedUse, setLimitedUse] = useState(
    initial?.usesSource != null || initial?.maxUses != null,
  );
  const [usesSource, setUsesSource] = useState<UsesSource>(initialUsesSource(initial));
  const [usesFlat, setUsesFlat] = useState<number>(initialUsesFlat(initial));
  const [usesAbility, setUsesAbility] = useState<Ability | "">(initial?.usesAbility ?? "");
  const [abilityBonus, setAbilityBonus] = useState<string>(initialAbilityBonus(initial));
  const [usesPerLevelMultiplier, setUsesPerLevelMultiplier] = useState<number>(
    initial?.usesPerLevelMultiplier ?? 1,
  );
  const [useRows, setUseRows] = useState<UseRowDTO[]>(initial?.useRows ?? []);
  const [regainAt, setRegainAt] = useState<RegainAt>(
    initial?.regainAt ?? "LONG_REST",
  );
  const [kind, setKind] = useState<FeatureKind>(
    initial?.kind ?? allowedKinds?.[0] ?? "GRANTED",
  );
  const [pickCounts, setPickCounts] = useState<PickCountRow[]>(
    initial?.pickCounts?.length
      ? initial.pickCounts
      : [{ level: startLevel, picks: 1 }],
  );
  const [selection, setSelection] = useState<SelectionFieldsValue>(
    initial ? selectionFieldsOf(initial) : defaultSelectionFields(),
  );
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const isOption = variant === "option";
  const showKindPicker = !initial && !isOption && (allowedKinds?.length ?? 1) > 1;
  const effectiveKind: FeatureKind = isOption ? "OPTION" : kind;
  const usesAllowed = effectiveKind !== "CHOICE" && effectiveKind !== "SUBCLASS_SELECTION";
  const kindLabel = (k: FeatureKind) => (featSelections && k === "CHOICE" ? "Selection" : FEATURE_KIND_LABELS[k]);

  // F3: the first pick-count row always sits at the feature's own level.
  function changeLevel(next: number) {
    setLevel(next);
    setPickCounts((rows) =>
      rows.length > 0 ? [{ ...rows[0], level: next }, ...rows.slice(1)] : rows,
    );
  }

  async function handleSubmit() {
    if (!name.trim()) {
      setError("Name is required.");
      return;
    }
    if (name.trim().length > 120) {
      setError("Name must be at most 120 characters.");
      return;
    }
    if (!description.trim()) {
      setError("Description is required.");
      return;
    }
    const lowest = minLevel ?? 1;
    if (!isOption && !levelless && level < lowest) {
      setError(`Level must be at least ${lowest}.`);
      return;
    }
    const submitLevel = isOption ? initial?.level ?? 1 : levelless ? 1 : level;
    if (effectiveKind === "CHOICE") {
      const pickError = validatePickCounts(pickCounts, submitLevel);
      if (pickError) {
        setError(pickError);
        return;
      }
      // A non-feat CHOICE can have several pick-count rows (one per level);
      // check the type's own rules against the largest of them.
      const maxPicks = pickCounts.reduce((max, row) => Math.max(max, row.picks), 1);
      const selectionError = validateSelection(selection, maxPicks);
      if (selectionError) {
        setError(selectionError);
        return;
      }
    }
    const withUses = limitedUse && usesAllowed;
    const abilityBonusValue = abilityBonus.trim() === "" ? null : Number(abilityBonus);
    if (withUses) {
      const usesError = validateUsesFormula({
        usesSource,
        usesFlat: usesSource === "ABILITY_MODIFIER" ? abilityBonusValue : usesFlat,
        usesAbility: usesSource === "ABILITY_MODIFIER" ? usesAbility || null : null,
        usesPerLevelMultiplier: usesSource === "PER_LEVEL" ? usesPerLevelMultiplier : null,
        useRows,
      });
      if (usesError) {
        setError(usesError);
        return;
      }
    }
    setSubmitting(true);
    setError(null);
    try {
      const base = {
        kind: effectiveKind,
        level: submitLevel,
        name: name.trim(),
        description: description.trim(),
      };
      const usesFields: Partial<FeatureRequestDTO> = {};
      const hadUses = initial?.usesSource != null || initial?.maxUses != null;
      if (initial && hadUses && !withUses) {
        // Unticking Limited use on an edit: sending no uses fields alone
        // is rejected for a formula-based feature, so say it explicitly.
        usesFields.clearUses = true;
      } else if (withUses) {
        usesFields.usesSource = usesSource;
        usesFields.regainAt = regainAt;
        usesFields.useRows = useRows;
        if (usesSource === "FLAT") {
          usesFields.usesFlat = usesFlat;
        } else if (usesSource === "ABILITY_MODIFIER") {
          usesFields.usesAbility = usesAbility as Ability;
          if (abilityBonusValue !== null) usesFields.usesFlat = abilityBonusValue;
        } else if (usesSource === "PER_LEVEL") {
          usesFields.usesPerLevelMultiplier = usesPerLevelMultiplier;
        }
      }
      const dto: FeatureRequestDTO = {
        ...base,
        ...usesFields,
        ...(effectiveKind === "CHOICE" ? { pickCounts } : {}),
        // Feats D7/D22. Every CHOICE now sends its own Selection type,
        // including OPTIONS explicitly -- the backend treats an explicit
        // OPTIONS the same as an absent selectionType. On an edit the
        // unchanged type is sent again (contract item 13).
        ...(effectiveKind === "CHOICE" ? selectionRequestFields(selection, featSelections, classFeature) : {}),
      };
      await onSubmit(dto);
      onClose();
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSubmitting(false);
    }
  }

  const noun = isOption ? "Option" : featSelections && effectiveKind === "CHOICE" ? "Selection" : "Feature";

  return (
    <ModalShell>
      <div className="flex items-center justify-between">
        <h2 className="text-lg tracking-wide text-[#EDEDED]">
          {initial ? `Edit ${noun}` : `New ${noun}`}
        </h2>
        <button
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          ✕
        </button>
      </div>

      <div className="mt-4 flex flex-col gap-3">
        {showKindPicker && (
          <label className="text-xs tracking-wide text-gray-500">
            Kind
            <select
              aria-label="Kind"
              value={kind}
              onChange={(e) => setKind(e.target.value as FeatureKind)}
              className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
            >
              {allowedKinds!.map((option) => (
                <option key={option} value={option}>
                  {kindLabel(option)}
                </option>
              ))}
            </select>
          </label>
        )}
        {initial && !isOption && (
          <div className="text-xs tracking-wide text-gray-500">
            Kind
            <p className="mt-1 text-sm text-[#EDEDED]">{kindLabel(kind)}</p>
          </div>
        )}

        <label className="text-xs tracking-wide text-gray-500">
          Name
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
        </label>

        {!isOption && !levelless && (
          <label className="text-xs tracking-wide text-gray-500">
            {levelLabel}
            <input
              type="number"
              min={minLevel ?? 1}
              value={level}
              onChange={(e) => changeLevel(Number(e.target.value))}
              className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
            />
          </label>
        )}

        <label className="text-xs tracking-wide text-gray-500">
          Description
          <input
            type="text"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
        </label>

        {effectiveKind === "CHOICE" &&
          (featSelections ? (
            <>
              <SelectionFieldsEditor
                value={selection}
                onChange={setSelection}
                typeLocked={initial !== undefined}
                classes={featMode?.classes ?? []}
                featMode={featSelections}
                skills={skills}
                proficiencyLabels={proficiencyLabels}
                classFeature={classFeature}
              />
              <label className="text-xs tracking-wide text-gray-500">
                Picks
                <input
                  type="number"
                  min={1}
                  aria-label="Picks"
                  value={pickCounts[0]?.picks ?? 1}
                  onChange={(e) => setPickCounts([{ level: 1, picks: Number(e.target.value) }])}
                  className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
                />
              </label>
            </>
          ) : levelless ? (
            // A background's Choice: Options or Proficiency only (the backend
            // 400s the other types; no spell class is needed), featMode off
            // hides the feat-only second category and saving-throw grant,
            // classFeature off hides the class scope, one Picks number stored
            // as a single row at level 1, and no nested Selections.
            <>
              <SelectionFieldsEditor
                value={selection}
                onChange={setSelection}
                typeLocked={initial !== undefined}
                allowedTypes={["OPTIONS", "PROFICIENCY"]}
                classes={[]}
                featMode={false}
                skills={skills}
                proficiencyLabels={proficiencyLabels}
                classFeature={false}
              />
              <label className="text-xs tracking-wide text-gray-500">
                Picks
                <input
                  type="number"
                  min={1}
                  aria-label="Picks"
                  value={pickCounts[0]?.picks ?? 1}
                  onChange={(e) => setPickCounts([{ level: 1, picks: Number(e.target.value) }])}
                  className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
                />
              </label>
            </>
          ) : (
            <>
              <SelectionFieldsEditor
                value={selection}
                onChange={setSelection}
                typeLocked={initial !== undefined}
                classes={spellClasses}
                featMode={featSelections}
                skills={skills}
                proficiencyLabels={proficiencyLabels}
                classFeature={classFeature}
              />
              <div className="text-xs tracking-wide text-gray-500">
                Picks
                <div className="mt-1">
                  <PickCountsEditor rows={pickCounts} featureLevel={level} onChange={setPickCounts} />
                </div>
              </div>
            </>
          ))}

        {usesAllowed && (
          <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
            <input
              type="checkbox"
              checked={limitedUse}
              onChange={(e) => setLimitedUse(e.target.checked)}
            />
            Limited use?
          </label>
        )}

        {usesAllowed && limitedUse && (
          <div className="flex flex-col gap-3">
            <div className="flex gap-3">
              <label className="flex-1 text-xs tracking-wide text-gray-500">
                Uses source
                <select
                  aria-label="Uses source"
                  value={usesSource}
                  onChange={(e) => setUsesSource(e.target.value as UsesSource)}
                  className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
                >
                  {USES_SOURCES.map((source) => (
                    <option key={source} value={source}>
                      {USES_SOURCE_LABELS[source]}
                    </option>
                  ))}
                </select>
              </label>
              <label className="flex-1 text-xs tracking-wide text-gray-500">
                Regains at
                <select
                  value={regainAt}
                  onChange={(e) => setRegainAt(e.target.value as RegainAt)}
                  className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
                >
                  {REGAIN_AT_OPTIONS.map((option) => (
                    <option key={option} value={option}>
                      {option}
                    </option>
                  ))}
                </select>
              </label>
            </div>

            {usesSource === "FLAT" && (
              <label className="text-xs tracking-wide text-gray-500">
                Max uses
                <input
                  type="number"
                  min={1}
                  value={usesFlat}
                  onChange={(e) => setUsesFlat(Number(e.target.value))}
                  className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
                />
              </label>
            )}

            {usesSource === "ABILITY_MODIFIER" && (
              <div className="flex gap-3">
                <label className="flex-1 text-xs tracking-wide text-gray-500">
                  Ability
                  <select
                    aria-label="Ability"
                    value={usesAbility}
                    onChange={(e) => setUsesAbility(e.target.value as Ability | "")}
                    className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
                  >
                    <option value="">Select…</option>
                    {MAIN_ABILITIES.map((ability) => (
                      <option key={ability} value={ability}>
                        {ability}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="flex-1 text-xs tracking-wide text-gray-500">
                  Bonus
                  <input
                    type="number"
                    aria-label="Bonus"
                    value={abilityBonus}
                    onChange={(e) => setAbilityBonus(e.target.value)}
                    placeholder="none"
                    className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
                  />
                </label>
              </div>
            )}

            {usesSource === "PER_LEVEL" && (
              <label className="text-xs tracking-wide text-gray-500">
                Multiplier
                <input
                  type="number"
                  min={1}
                  value={usesPerLevelMultiplier}
                  onChange={(e) => setUsesPerLevelMultiplier(Number(e.target.value))}
                  className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
                />
              </label>
            )}

            <div className="text-xs tracking-wide text-gray-500">
              Level overrides
              <div className="mt-1">
                <UseRowsEditor value={useRows} onChange={setUseRows} />
              </div>
            </div>
          </div>
        )}
      </div>

      {error && <p className="mt-2 text-xs text-red-500">{error}</p>}

      <div className="mt-4 flex justify-end gap-3">
        <button
          onClick={onClose}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Cancel
        </button>
        <button
          onClick={handleSubmit}
          disabled={submitting}
          className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
        >
          {submitting ? "Saving..." : "Save"}
        </button>
      </div>
    </ModalShell>
  );
}
