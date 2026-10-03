import { useState } from "react";
import type { CatalogFeat, DraftFieldError, FeatDraft } from "@/types/CharacterEditorTypes";
import { errorFor } from "./validateDraft";
import { FieldError, type PickContext } from "./editorFields";
import ChoicePicker, { LATER_UPDATE_NOTE } from "./ChoicePicker";
import {
  emptyFeatChoices, featSelections, isFeatPickable, isNewFeat, originOf, unmetPrerequisites,
} from "./feats";
import type { ChoiceSource, OpenChoice } from "./picks";

const BUTTON_CLASS =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]";

const EMPTY_STATE = "No feats yet. Take one at an Ability Score Improvement or a species feat choice.";

// Character creation B2b: one card per feat of the draft, in list order --
// where it comes from, its prerequisites, its own choices (the pick blocks
// of the Class and Species tabs), attaching and removing it.
export default function FeatsTab({ pickContext }: { pickContext: PickContext }) {
  const feats = pickContext.feats.draft.feats ?? [];
  if (feats.length === 0) return <p className="text-sm text-gray-500">{EMPTY_STATE}</p>;
  return (
    <div className="max-w-3xl space-y-4">
      {feats.map((entry, index) => (
        <FeatCard key={`${entry.id ?? "new"}-${index}`} entry={entry} index={index} pickContext={pickContext} />
      ))}
    </div>
  );
}

function FeatCard({ entry, index, pickContext }: { entry: FeatDraft; index: number; pickContext: PickContext }) {
  const { draft, catalog, context, onChange } = pickContext.feats;
  const [expanded, setExpanded] = useState(false);
  const feat = entry.featId == null ? undefined : (catalog.feats ?? []).find((f) => f.id === entry.featId);
  const storedRow = entry.id == null ? undefined : (context.storedFeats ?? []).find((row) => row.id === entry.id);
  const name = feat?.name ?? storedRow?.featName ?? "A feat";
  const feats = draft.feats ?? [];
  const field = `feats[${index}]`;
  const errorId = `feat-${index}`;

  const replace = (next: FeatDraft) => onChange(feats.map((other) => (other === entry ? next : other)));

  function remove() {
    if (entry.id != null && !window.confirm(`Remove ${name}?`)) return;
    onChange(feats.filter((other) => other !== entry));
  }

  // A kept feat whose prerequisites are no longer met only warns; a new
  // one is an error instead.
  const warnings = feat && !isNewFeat(entry, context)
    ? unmetPrerequisites(feat, entry, draft, catalog, context, pickContext.labels)
    : [];
  const attachTo = feat && entry.choiceFeatureId == null ? emptyFeatChoices(draft, catalog) : [];

  return (
    <section aria-label={name} className="border border-[#2A2A2A] p-3">
      <div className="flex flex-wrap items-center gap-3">
        <span className="font-medium text-[#EDEDED]">{name}</span>
        <span className="text-xs text-gray-500">{originOf(entry, draft, catalog)}</span>
        {feat?.description && (
          <button
            type="button"
            aria-expanded={expanded}
            onClick={() => setExpanded((prev) => !prev)}
            className="text-xs text-gray-500 hover:text-white"
          >
            Description
          </button>
        )}
        <div className="ml-auto flex items-center gap-2">
          {attachTo.length > 0 && (
            <select
              aria-label="Attach to…"
              value=""
              onChange={(e) => {
                if (e.target.value !== "") replace({ ...entry, choiceFeatureId: Number(e.target.value) });
              }}
              className="border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-xs text-gray-400"
            >
              <option value="">Attach to…</option>
              {attachTo.map((choice) => (
                <option key={choice.feature.id} value={choice.feature.id}>
                  {originOf({ ...entry, choiceFeatureId: choice.feature.id }, draft, catalog)}
                </option>
              ))}
            </select>
          )}
          <button type="button" onClick={remove} className={BUTTON_CLASS}>Remove</button>
        </div>
      </div>
      {!feat && <p className="mt-1 text-xs text-gray-500">Not in the feat list — it can only be removed.</p>}
      {expanded && feat && <p className="mt-1 whitespace-pre-wrap text-xs text-gray-400">{feat.description}</p>}
      {warnings.map((text) => (
        <p key={text} className="mt-1 text-xs text-amber-400">Prerequisite not met: {text}</p>
      ))}
      <FieldError id={errorId} error={errorFor(pickContext.errors, field)} />
      {feat && (
        <FeatChoices feat={feat} entry={entry} index={index} pickContext={pickContext} onChange={replace} />
      )}
    </section>
  );
}

// The feat's top-level choices: a pick block for each one the draft picks
// (P7), the later-update note for the rest. The pick blocks show the nested
// choices of a picked option themselves.
function FeatChoices({ feat, entry, index, pickContext, onChange }: {
  feat: CatalogFeat;
  entry: FeatDraft;
  index: number;
  pickContext: PickContext;
  onChange: (entry: FeatDraft) => void;
}) {
  const source: ChoiceSource = {
    tab: "FEATS", label: feat.name, features: feat.features ?? [], levelBasis: 1, firstClass: false,
  };
  const open: OpenChoice[] = featSelections(feat, entry)
    .filter(isFeatPickable)
    .map((feature) => ({ feature, source, allowed: feature.pickCounts?.[0]?.picks ?? 0 }));
  const context: PickContext = {
    ...pickContext,
    open,
    picks: entry.picks ?? [],
    errors: featPickErrors(pickContext.errors, index),
    onChange: (picks) => onChange({ ...entry, picks }),
  };
  const topLevel = (feat.features ?? []).filter((part) => part.kind === "CHOICE");
  if (topLevel.length === 0) return null;
  return (
    <div className="mt-3 space-y-2">
      {topLevel.map((part) => {
        const choice = open.find((c) => c.feature.id === part.id);
        return choice ? (
          <ChoicePicker key={part.id} choice={choice} context={context} idPrefix={`feat-${index}-pick`} />
        ) : (
          <p key={part.id} className="text-sm text-[#EDEDED]">
            {part.name} <span className="text-xs text-gray-500">{LATER_UPDATE_NOTE}</span>
          </p>
        );
      })}
    </div>
  );
}

// The errors of the entry's picks, re-keyed from "feats[i].picks[x]" to the
// "picks[x]" a pick block looks for.
function featPickErrors(errors: DraftFieldError[], index: number): DraftFieldError[] {
  const prefix = `feats[${index}].`;
  return errors
    .filter((e) => e.field.startsWith(`${prefix}picks[`))
    .map((e) => ({ ...e, field: e.field.slice(prefix.length) }));
}
