import {
  ABILITY_PURPOSES,
  ABILITY_PURPOSE_LABELS,
  AbilityPurpose,
  ClassScope,
  MAIN_ABILITIES,
  PROFICIENCY_GRANT_LEVELS,
  PROFICIENCY_GRANT_LEVEL_LABELS,
  ProficiencyGrantLevel,
  RegainAt,
  SkillDefinitionDTO,
  SELECTION_TYPES,
  SELECTION_TYPE_LABELS,
  SelectionType,
  SpellChoiceAccess,
} from "@/types/ClassesTypes";
import {
  PROFICIENCY_CATEGORIES,
  PROFICIENCY_CATEGORY_LABELS,
  ProficiencyCategory,
  SelectionClassOption,
  toggleInOrder,
} from "@/types/FeatsTypes";
import { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import { proficiencyLabel } from "@/pages/CharacterSheet/specialProficienciesUtils";
import { proficiencyLabelsFor } from "./effectUtils";
import { SelectionFieldsValue } from "./selectionFields";

const SPELL_CHOICE_ACCESSES: SpellChoiceAccess[] = ["ALWAYS", "AT_WILL", "LIMITED"];
const SPELL_CHOICE_ACCESS_LABELS: Record<SpellChoiceAccess, string> = {
  ALWAYS: "Always available",
  AT_WILL: "At will",
  LIMITED: "Limited uses",
};
// A limited spell choice regains on a rest only (the server rejects the rest).
const SPELL_REGAIN_OPTIONS: RegainAt[] = ["SHORT_REST", "LONG_REST"];
const SPELL_REGAIN_LABELS: Partial<Record<RegainAt, string>> = { SHORT_REST: "Short rest", LONG_REST: "Long rest" };

const CLASS_SCOPES: ClassScope[] = ["ANY", "FIRST_CLASS", "MULTICLASS"];
const CLASS_SCOPE_LABELS: Record<ClassScope, string> = {
  ANY: "Any class entry",
  FIRST_CLASS: "First class only",
  MULTICLASS: "Multiclass only",
};

export interface SelectionFieldsEditorProps {
  value: SelectionFieldsValue;
  onChange: (value: SelectionFieldsValue) => void;
  // D7: the type is fixed once the Selection exists.
  typeLocked: boolean;
  classes: SelectionClassOption[];
  // The feat-only fields (second proficiency category, saving-throw grant).
  // The SPELLS class picker shows on every root.
  featMode: boolean;
  // The allowed-list toggles of a PROFICIENCY Selection: skills by name for
  // SKILL, the category's labels otherwise.
  skills: SkillDefinitionDTO[];
  proficiencyLabels: ProficiencyLabelsDTO | null;
  // The class scope is offered on class features only.
  classFeature: boolean;
  // The types offered for a new Selection; all of them when omitted. A
  // background's choice is Options or Proficiency only.
  allowedTypes?: SelectionType[];
}

const FIELD = "mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none";

const toggleClass = (on: boolean) =>
  `border px-2 py-0.5 text-xs tracking-wide transition ${
    on
      ? "border-[#EDEDED] bg-[#1E1E1E] text-[#EDEDED]"
      : "border-[#2A2A2A] bg-[#111111] text-gray-500 hover:text-[#EDEDED]"
  }`;

export default function SelectionFieldsEditor({
  value,
  onChange,
  typeLocked,
  classes,
  featMode,
  skills,
  proficiencyLabels,
  classFeature,
  allowedTypes,
}: SelectionFieldsEditorProps) {
  const isSkill = value.proficiencyCategory === "SKILL";
  // B2b: the second category and the saving-throw grant are feat-only (the
  // backend 400s them elsewhere, like spellClassId).
  const twoCategories = featMode && value.secondProficiencyCategory !== null;
  const skillOptions = [...skills].sort((a, b) => a.name.localeCompare(b.name));
  const labelMap =
    value.proficiencyCategory === null || isSkill
      ? undefined
      : proficiencyLabelsFor(proficiencyLabels, value.proficiencyCategory);
  const valueOptions = Object.keys(labelMap ?? {})
    .map((constant) => ({ constant, label: proficiencyLabel(constant, labelMap) }))
    .sort((a, b) => a.label.localeCompare(b.label));
  const missingClass = value.spellClassId !== null && !classes.some((c) => c.id === value.spellClassId);

  return (
    <div className="flex flex-col gap-3">
      {typeLocked ? (
        <div className="text-xs tracking-wide text-gray-500">
          Selection type
          <p className="mt-1 text-sm text-[#EDEDED]">{SELECTION_TYPE_LABELS[value.selectionType]}</p>
        </div>
      ) : (
        <label className="text-xs tracking-wide text-gray-500">
          Selection type
          <select
            aria-label="Selection type"
            value={value.selectionType}
            onChange={(e) => onChange({ ...value, selectionType: e.target.value as SelectionType })}
            className={FIELD}
          >
            {(allowedTypes ?? SELECTION_TYPES).map((t) => (
              <option key={t} value={t}>
                {SELECTION_TYPE_LABELS[t]}
              </option>
            ))}
          </select>
        </label>
      )}

      {value.selectionType === "ABILITY" && (
        <>
          <div className="text-xs tracking-wide text-gray-500">
            Allowed abilities
            <div className="mt-1 flex flex-wrap gap-2">
              {MAIN_ABILITIES.map((ability) => {
                const on = value.abilities.includes(ability);
                return (
                  <button
                    key={ability}
                    type="button"
                    aria-pressed={on}
                    onClick={() =>
                      onChange({ ...value, abilities: toggleInOrder(MAIN_ABILITIES, value.abilities, ability) })
                    }
                    className={`border px-2 py-0.5 text-xs tracking-wide transition ${
                      on
                        ? "border-[#EDEDED] bg-[#1E1E1E] text-[#EDEDED]"
                        : "border-[#2A2A2A] bg-[#111111] text-gray-500 hover:text-[#EDEDED]"
                    }`}
                  >
                    {ability}
                  </button>
                );
              })}
            </div>
          </div>
          <label className="text-xs tracking-wide text-gray-500">
            Purpose
            <select
              aria-label="Purpose"
              value={value.abilityPurpose}
              onChange={(e) =>
                onChange({ ...value, abilityPurpose: e.target.value as AbilityPurpose, grantsSavingThrow: false })
              }
              className={FIELD}
            >
              {ABILITY_PURPOSES.map((p) => (
                <option key={p} value={p}>
                  {ABILITY_PURPOSE_LABELS[p]}
                </option>
              ))}
            </select>
          </label>
          <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
            <input
              type="checkbox"
              checked={value.allowRepeat}
              onChange={(e) => onChange({ ...value, allowRepeat: e.target.checked })}
            />
            Allow the same ability twice
          </label>
          {featMode && value.abilityPurpose === "SCORE_INCREASE" && (
            <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
              <input
                type="checkbox"
                checked={value.grantsSavingThrow}
                onChange={(e) => onChange({ ...value, grantsSavingThrow: e.target.checked })}
              />
              Also grants the saving throw
            </label>
          )}
        </>
      )}

      {value.selectionType === "SPELLS" && (
        <>
          <label className="text-xs tracking-wide text-gray-500">
            Spell level (0 = cantrip)
            <input
              type="number"
              min={0}
              max={9}
              aria-label="Spell level"
              value={value.spellLevel}
              onChange={(e) => {
                const spellLevel = Number(e.target.value);
                onChange({
                  ...value,
                  spellLevel,
                  ...(spellLevel === 0 ? {} : { attackRollOnly: false }),
                });
              }}
              className={FIELD}
            />
          </label>
          <label className="text-xs tracking-wide text-gray-500">
            Class
            <select
              aria-label="Spell class"
              value={value.spellClassId ?? ""}
              onChange={(e) =>
                onChange({ ...value, spellClassId: e.target.value === "" ? null : Number(e.target.value) })
              }
              className={FIELD}
            >
              <option value="">Any class</option>
              {classes.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
              {missingClass && <option value={value.spellClassId!}>{`Class #${value.spellClassId}`}</option>}
            </select>
          </label>
          <p className="text-xs text-gray-500">
            With a class, a spell qualifies when it is on that class&apos;s spell list: the standard list plus the
            campaign&apos;s spell lists for that class.
          </p>
          <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
            <input
              type="checkbox"
              checked={value.ritualOnly}
              onChange={(e) => onChange({ ...value, ritualOnly: e.target.checked })}
            />
            Ritual spells only
          </label>
          {value.spellLevel === 0 && (
            <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
              <input
                type="checkbox"
                checked={value.attackRollOnly}
                onChange={(e) => onChange({ ...value, attackRollOnly: e.target.checked })}
              />
              Attack-roll cantrips only
            </label>
          )}
          <label className="text-xs tracking-wide text-gray-500">
            Availability
            <select
              aria-label="Availability"
              value={value.spellAccess}
              onChange={(e) => {
                const spellAccess = e.target.value as SpellChoiceAccess;
                // Uses and rest belong to LIMITED; leaving it drops them.
                onChange({
                  ...value,
                  spellAccess,
                  ...(spellAccess === "LIMITED" ? {} : { spellUses: 1, spellRegainAt: "LONG_REST" as RegainAt }),
                });
              }}
              className={FIELD}
            >
              {SPELL_CHOICE_ACCESSES.map((a) => (
                <option key={a} value={a}>
                  {SPELL_CHOICE_ACCESS_LABELS[a]}
                </option>
              ))}
            </select>
          </label>
          {value.spellAccess === "LIMITED" && (
            <>
              <label className="text-xs tracking-wide text-gray-500">
                Uses
                <input
                  type="number"
                  min={1}
                  aria-label="Uses"
                  value={value.spellUses}
                  onChange={(e) => onChange({ ...value, spellUses: Number(e.target.value) })}
                  className={FIELD}
                />
              </label>
              <label className="text-xs tracking-wide text-gray-500">
                Regains on
                <select
                  aria-label="Regains on"
                  value={value.spellRegainAt}
                  onChange={(e) => onChange({ ...value, spellRegainAt: e.target.value as RegainAt })}
                  className={FIELD}
                >
                  {SPELL_REGAIN_OPTIONS.map((r) => (
                    <option key={r} value={r}>
                      {SPELL_REGAIN_LABELS[r]}
                    </option>
                  ))}
                </select>
              </label>
            </>
          )}
        </>
      )}

      {value.selectionType === "PROFICIENCY" && (
        <>
          <label className="text-xs tracking-wide text-gray-500">
            Category
            <select
              aria-label="Category"
              value={value.proficiencyCategory ?? ""}
              onChange={(e) =>
                onChange({
                  ...value,
                  proficiencyCategory: e.target.value as ProficiencyCategory,
                  secondProficiencyCategory:
                    value.secondProficiencyCategory === e.target.value ? null : value.secondProficiencyCategory,
                  allowedValues: [],
                  allowedSkillIds: [],
                })
              }
              className={FIELD}
            >
              <option value="" disabled>
                Select a category
              </option>
              {PROFICIENCY_CATEGORIES.map((c) => (
                <option key={c} value={c}>
                  {PROFICIENCY_CATEGORY_LABELS[c]}
                </option>
              ))}
            </select>
          </label>

          {featMode && (
            <label className="text-xs tracking-wide text-gray-500">
              Second category
              <select
                aria-label="Second category"
                value={value.secondProficiencyCategory ?? ""}
                onChange={(e) =>
                  onChange(
                    e.target.value === ""
                      ? { ...value, secondProficiencyCategory: null }
                      : {
                          ...value,
                          secondProficiencyCategory: e.target.value as ProficiencyCategory,
                          allowedValues: [],
                          allowedSkillIds: [],
                          proficiencyLevel: "FULL",
                          requiresProficiency: false,
                          classScope: "ANY",
                        },
                  )
                }
                className={FIELD}
              >
                <option value="">None</option>
                {PROFICIENCY_CATEGORIES.filter((c) => c !== value.proficiencyCategory).map((c) => (
                  <option key={c} value={c}>
                    {PROFICIENCY_CATEGORY_LABELS[c]}
                  </option>
                ))}
              </select>
            </label>
          )}

          {twoCategories && <p className="text-xs text-gray-500">A two-category choice has no allowed list.</p>}

          {!twoCategories && value.proficiencyCategory !== null && (
            <div className="text-xs tracking-wide text-gray-500">
              Allowed
              <div className="mt-1 flex flex-wrap gap-2">
                {isSkill
                  ? skillOptions.map((skill) => {
                      const on = value.allowedSkillIds.includes(skill.id);
                      return (
                        <button
                          key={skill.id}
                          type="button"
                          aria-pressed={on}
                          onClick={() =>
                            onChange({
                              ...value,
                              allowedSkillIds: toggleInOrder(
                                skillOptions.map((s) => s.id),
                                value.allowedSkillIds,
                                skill.id,
                              ),
                            })
                          }
                          className={toggleClass(on)}
                        >
                          {skill.name}
                        </button>
                      );
                    })
                  : valueOptions.map((option) => {
                      const on = value.allowedValues.includes(option.constant);
                      return (
                        <button
                          key={option.constant}
                          type="button"
                          aria-pressed={on}
                          onClick={() =>
                            onChange({
                              ...value,
                              allowedValues: toggleInOrder(
                                valueOptions.map((o) => o.constant),
                                value.allowedValues,
                                option.constant,
                              ),
                            })
                          }
                          className={toggleClass(on)}
                        >
                          {option.label}
                        </button>
                      );
                    })}
              </div>
              <p className="mt-1 text-gray-500">
                None selected: any {PROFICIENCY_CATEGORY_LABELS[value.proficiencyCategory]} may be picked.
              </p>
            </div>
          )}

          {!twoCategories && isSkill && (
            <label className="text-xs tracking-wide text-gray-500">
              Grants
              <select
                aria-label="Grants"
                value={value.proficiencyLevel}
                onChange={(e) => {
                  const level = e.target.value as ProficiencyGrantLevel;
                  onChange({
                    ...value,
                    proficiencyLevel: level,
                    requiresProficiency: level === "EXPERTISE" ? value.requiresProficiency : false,
                  });
                }}
                className={FIELD}
              >
                {PROFICIENCY_GRANT_LEVELS.map((l) => (
                  <option key={l} value={l}>
                    {PROFICIENCY_GRANT_LEVEL_LABELS[l]}
                  </option>
                ))}
              </select>
            </label>
          )}

          {!twoCategories && isSkill && value.proficiencyLevel === "EXPERTISE" && (
            <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
              <input
                type="checkbox"
                checked={value.requiresProficiency}
                onChange={(e) => onChange({ ...value, requiresProficiency: e.target.checked })}
              />
              Only skills the character is proficient in
            </label>
          )}

          {!twoCategories && classFeature && (
            <label className="text-xs tracking-wide text-gray-500">
              Class scope
              <select
                aria-label="Class scope"
                value={value.classScope}
                onChange={(e) => onChange({ ...value, classScope: e.target.value as ClassScope })}
                className={FIELD}
              >
                {CLASS_SCOPES.map((c) => (
                  <option key={c} value={c}>
                    {CLASS_SCOPE_LABELS[c]}
                  </option>
                ))}
              </select>
            </label>
          )}
        </>
      )}

      {value.selectionType === "FEAT" && <p className="text-xs text-gray-500">The player picks a feat.</p>}
    </div>
  );
}
