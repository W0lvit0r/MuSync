import type { DraftUpdate } from "@/hooks/useCharacterDraft";
import { proficiencyLabelsFor } from "@/pages/DmSpace/effectUtils";
import type {
  BackgroundReplacement, CatalogBackground, CatalogBackgroundEquipment, CharacterCatalog, CharacterDraft,
  DraftFieldError,
} from "@/types/CharacterEditorTypes";
import { backgroundDuplicates, backgroundErrors, backgroundOf, setBackground } from "./backgrounds";
import { errorFor } from "./validateDraft";
import { FieldError, LABEL_CLASS, inputClass, invalidProps, type PickContext } from "./editorFields";
import FeatureList from "./FeatureList";

export interface BackgroundTabProps {
  draft: CharacterDraft;
  catalog: CharacterCatalog;
  errors: DraftFieldError[];
  // The stored character's linked background (null when creating or without a link).
  originalBackgroundId: number | null;
  imported: boolean;
  // The stored background text (a PDF's); shown while nothing is linked.
  backgroundText: string | null;
  // The backgrounds the stored character has received gold from; their gold
  // is not added again.
  backgroundsWithGold: number[];
  pickContext: PickContext;
  onChange: (change: DraftUpdate) => void;
}

const BUTTON_CLASS = "border border-[#2A2A2A] bg-[#111111] px-3 py-1 text-sm text-[#EDEDED] hover:bg-[#1A1A1A]";

const CHOOSE_NOW = "Choose now: this can't be changed after Finish. Left open, nothing is added.";
const IMPORTED_NOTE = "Imported character: the items and gold of a background are not added.";

const equal = (a: BackgroundReplacement, b: BackgroundReplacement) =>
  a.replacedSkillId === b.replacedSkillId && a.replacedTool === b.replacedTool;

// Character creation C2: pick a background, see its parts and equipment, and
// replace the skills and tools it gives that the character already has. The
// rules live in backgrounds.ts.
export default function BackgroundTab({
  draft, catalog, errors, originalBackgroundId, imported, backgroundText, backgroundsWithGold, pickContext, onChange,
}: BackgroundTabProps) {
  const backgroundError = errorFor(errors, "background.backgroundId");
  const chosen = backgroundOf(draft, catalog);
  const linkedId = draft.background?.backgroundId ?? null;
  const pick = (id: number | null) => onChange((current) => setBackground(current, catalog, id));

  const original = originalBackgroundId === null
    ? undefined
    : (catalog.backgrounds ?? []).find((background) => background.id === originalBackgroundId);
  // Owner ruling: a switch (or clearing) removes what is left of the old
  // background's items; imported characters never had any.
  // The catalogue's list may have changed since the items were granted, so
  // any switch or clear of a linked background warns.
  const switchWarning = !imported && original !== undefined && original.id !== linkedId
    ?`What is left of ${original.name}'s items will be removed. Coins stay.`
    : null;

  if (linkedId !== null) {
    return (
      <div className="max-w-3xl">
        <div className="flex flex-wrap items-center gap-3">
          <span className="font-medium text-[#EDEDED]">{chosen?.name ?? "Unknown background"}</span>
          {chosen?.homebrew && <span className="text-xs text-gray-500">Homebrew</span>}
          <button type="button" onClick={() => pick(null)} className={`ml-auto ${BUTTON_CLASS}`}>Change</button>
        </div>
        <FieldError id="background-backgroundId" error={backgroundError} />
        {switchWarning && <p className="mt-2 text-xs text-amber-400">{switchWarning}</p>}
        {imported && <p className="mt-2 text-xs text-gray-500">{IMPORTED_NOTE}</p>}
        {chosen && (
          <ChosenBackground
            background={chosen}
            draft={draft}
            catalog={catalog}
            errors={errors}
            originalBackgroundId={originalBackgroundId}
            imported={imported}
            goldReceived={backgroundsWithGold.includes(chosen.id)}
            pickContext={pickContext}
            onChange={onChange}
          />
        )}
      </div>
    );
  }

  return (
    <div>
      {backgroundText && originalBackgroundId === null && (
        <p className="mb-3 text-sm text-gray-400">
          On the character sheet: <span className="text-[#EDEDED]">{backgroundText}</span>
        </p>
      )}
      {switchWarning && <p className="mb-3 text-xs text-amber-400">{switchWarning}</p>}
      {imported && <p className="mb-3 text-xs text-gray-500">{IMPORTED_NOTE}</p>}
      <p className={LABEL_CLASS}>Choose a background</p>
      <ul className="mt-2 flex flex-wrap gap-2">
        {(catalog.backgrounds ?? []).map((background) => (
          <li key={background.id}>
            <button type="button" onClick={() => pick(background.id)} className={BUTTON_CLASS}>
              {background.name}
              {background.homebrew && <span className="ml-2 text-xs text-gray-500">Homebrew</span>}
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}

function ChosenBackground({
  background, draft, catalog, errors, originalBackgroundId, imported, goldReceived, pickContext, onChange,
}: {
  background: CatalogBackground;
  draft: CharacterDraft;
  catalog: CharacterCatalog;
  errors: DraftFieldError[];
  originalBackgroundId: number | null;
  imported: boolean;
  goldReceived: boolean;
  pickContext: PickContext;
  onChange: (change: DraftUpdate) => void;
}) {
  const grantsItems = !imported && background.id !== originalBackgroundId;
  return (
    <>
      {background.description && (
        <p className="mt-2 whitespace-pre-wrap text-sm text-gray-400">{background.description}</p>
      )}
      <FeatureList features={background.features} upToLevel={1} pickContext={pickContext} />
      <Replacements
        draft={draft} catalog={catalog} errors={errors} originalBackgroundId={originalBackgroundId} imported={imported}
        pickContext={pickContext} onChange={onChange}
      />
      <Equipment
        background={background} draft={draft} errors={errors} grantsItems={grantsItems} onChange={onChange}
      />
      {/* Owner ruling: a background's gold comes only the first time the character takes it. */}
      {background.gold > 0 && (
        <p className="mt-3 text-sm text-[#EDEDED]">
          {`Gold: ${background.gold} gp${goldReceived ? " (already received once; not added again)" : ""}`}
        </p>
      )}
    </>
  );
}

// ---- replacements ----------------------------------------------------------

function Replacements({ draft, catalog, errors, originalBackgroundId, imported, pickContext, onChange }: {
  draft: CharacterDraft;
  catalog: CharacterCatalog;
  errors: DraftFieldError[];
  originalBackgroundId: number | null;
  imported: boolean;
  pickContext: PickContext;
  onChange: (change: DraftUpdate) => void;
}) {
  const duplicates = backgroundDuplicates(draft, catalog, pickContext.labels);
  if (duplicates.skillIds.length === 0 && duplicates.tools.length === 0) return null;
  const rows = draft.background?.replacements ?? [];
  const toolLabels = proficiencyLabelsFor(pickContext.labels, "TOOL") ?? {};
  const skillName = (id: number) => (catalog.skills ?? []).find((skill) => skill.id === id)?.name ?? "This skill";
  const toolName = (tool: string) => toolLabels[tool] ?? tool;

  // The editor's own rules decide what a replacement may be: a candidate is
  // offered when the draft with it has no error at its row.
  function offered(candidate: BackgroundReplacement): boolean {
    const index = rows.findIndex((row) => equal(row, candidate));
    // What another row already chose is not offered again (the rules only
    // look at earlier rows).
    const chosenElsewhere = rows.some((row, i) => i !== index
      && ((candidate.replacementSkillId != null && row.replacementSkillId === candidate.replacementSkillId)
        || (candidate.replacementTool != null && row.replacementTool === candidate.replacementTool)));
    if (chosenElsewhere) return false;
    const at = index === -1 ? rows.length : index;
    const trial: CharacterDraft = {
      ...draft,
      background: draft.background && {
        ...draft.background,
        replacements: index === -1 ? [...rows, candidate] : rows.map((row, i) => (i === index ? candidate : row)),
      },
    };
    const field = `background.replacements[${at}]`;
    return !backgroundErrors(trial, catalog, originalBackgroundId, imported, true, pickContext.labels)
      .some((e) => e.field === field);
  }

  // Sets, changes or (with null) takes back the replacement of one duplicate.
  function replace(duplicate: BackgroundReplacement, replacement: BackgroundReplacement | null) {
    onChange((current) => {
      const background = current.background;
      if (!background) return current;
      const others = (background.replacements ?? []).filter((row) => !equal(row, duplicate));
      return { ...current, background: { ...background, replacements: replacement ? [...others, replacement] : others } };
    });
  }

  return (
    <div className="mt-4 space-y-3">
      {duplicates.skillIds.map((id) => {
        const duplicate: BackgroundReplacement = { replacedSkillId: id, replacedTool: null, replacementSkillId: null, replacementTool: null };
        const index = rows.findIndex((row) => equal(row, duplicate));
        const current = index === -1 ? null : rows[index].replacementSkillId;
        const name = skillName(id);
        const label = `Replace ${name} with`;
        const fieldId = `background-replacement-skill-${id}`;
        const error = index === -1 ? undefined : errorFor(errors, `background.replacements[${index}]`);
        return (
          <div key={`skill-${id}`}>
            <p className="text-sm text-amber-400">{`${name} is already yours. Choose another skill.`}</p>
            <select
              id={fieldId}
              aria-label={label}
              value={current ?? ""}
              onChange={(e) => replace(duplicate, e.target.value === ""
                ? null : { ...duplicate, replacementSkillId: Number(e.target.value) })}
              className={inputClass(error)}
              {...invalidProps(fieldId, error)}
            >
              <option value="">Choose a skill</option>
              {(catalog.skills ?? [])
                .filter((skill) => skill.id === current || offered({ ...duplicate, replacementSkillId: skill.id }))
                .map((skill) => <option key={skill.id} value={skill.id}>{skill.name}</option>)}
            </select>
            <FieldError id={fieldId} error={error} />
          </div>
        );
      })}
      {duplicates.tools.map((tool) => {
        const duplicate: BackgroundReplacement = { replacedSkillId: null, replacedTool: tool, replacementSkillId: null, replacementTool: null };
        const index = rows.findIndex((row) => equal(row, duplicate));
        const current = index === -1 ? null : rows[index].replacementTool;
        const name = toolName(tool);
        const label = `Replace ${name} with`;
        const fieldId = `background-replacement-tool-${tool}`;
        const error = index === -1 ? undefined : errorFor(errors, `background.replacements[${index}]`);
        return (
          <div key={`tool-${tool}`}>
            <p className="text-sm text-amber-400">{`${name} is already yours. Choose another tool.`}</p>
            <select
              id={fieldId}
              aria-label={label}
              value={current ?? ""}
              onChange={(e) => replace(duplicate, e.target.value === ""
                ? null : { ...duplicate, replacementTool: e.target.value })}
              className={inputClass(error)}
              {...invalidProps(fieldId, error)}
            >
              <option value="">Choose a tool</option>
              {Object.keys(toolLabels)
                .filter((value) => value === current || offered({ ...duplicate, replacementTool: value }))
                .sort((a, b) => toolName(a).localeCompare(toolName(b)))
                .map((value) => <option key={value} value={value}>{toolName(value)}</option>)}
            </select>
            <FieldError id={fieldId} error={error} />
          </div>
        );
      })}
    </div>
  );
}

// ---- equipment -------------------------------------------------------------

function rowText(row: CatalogBackgroundEquipment): string {
  const items = row.items.map((item) => item.name).join(" or ");
  return row.quantity > 1 ? `${row.quantity} × ${items}` : items;
}

function Equipment({ background, draft, errors, grantsItems, onChange }: {
  background: CatalogBackground;
  draft: CharacterDraft;
  errors: DraftFieldError[];
  grantsItems: boolean;
  onChange: (change: DraftUpdate) => void;
}) {
  const rows = background.equipment ?? [];
  if (rows.length === 0) return null;
  const itemIds = draft.background?.equipmentItemIds ?? [];
  const listError = errorFor(errors, "background.equipment");
  const choose = (index: number, itemId: number) =>
    onChange((current) => {
      const chosen = current.background;
      if (!chosen) return current;
      const next = rows.map((_, i) => (i === index ? itemId : chosen.equipmentItemIds?.[i] ?? null));
      return { ...current, background: { ...chosen, equipmentItemIds: next } };
    });

  return (
    <div className="mt-4">
      <p className={LABEL_CLASS}>Equipment</p>
      {grantsItems && rows.some((row) => row.items.length > 1) && (
        <p className="mt-1 text-xs text-gray-500">{CHOOSE_NOW}</p>
      )}
      <FieldError id="background-equipment" error={listError} />
      <ul className="mt-1 space-y-2">
        {rows.map((row, index) => {
          const error = errorFor(errors, `background.equipment[${index}]`);
          const id = `background-equipment-${index}`;
          return (
            <li key={index} className="text-sm text-[#EDEDED]">
              {grantsItems && row.items.length > 1 ? (
                <fieldset aria-describedby={error ? `${id}-error` : undefined}>
                  {row.label && <legend className="text-xs text-gray-500">{row.label}</legend>}
                  {row.items.map((item) => (
                    <label key={item.id} className="mr-4 inline-flex items-center gap-1">
                      <input
                        type="radio"
                        name={id}
                        checked={itemIds[index] === item.id}
                        onChange={() => choose(index, item.id)}
                      />
                      {item.name}
                    </label>
                  ))}
                </fieldset>
              ) : (
                <span>{rowText(row)}</span>
              )}
              <FieldError id={id} error={error} />
            </li>
          );
        })}
      </ul>
    </div>
  );
}
