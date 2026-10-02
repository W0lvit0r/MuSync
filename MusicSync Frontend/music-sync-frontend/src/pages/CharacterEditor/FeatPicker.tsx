import { useState } from "react";
import { cn } from "@/lib/utils";
import type { CatalogFeat, FeatDraft } from "@/types/CharacterEditorTypes";
import type { PickContext } from "./editorFields";
import { unmetPrerequisites } from "./feats";
import type { OpenChoice } from "./picks";

const BUTTON_CLASS =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1A1A1A] disabled:cursor-not-allowed disabled:hover:bg-[#111111]";

// The picker of a FEAT choice (character creation B2b): the catalogue list
// while the choice is empty, the chosen feat's name and a way back once it is
// filled. The feat's own choices are edited in the Feats tab.
export default function FeatPicker({ choice, pickContext }: { choice: OpenChoice; pickContext: PickContext }) {
  const { draft, catalog, context, onChange, onOpenFeatsTab } = pickContext.feats;
  const [search, setSearch] = useState("");
  const [expanded, setExpanded] = useState<number | null>(null);
  const choiceId = choice.feature.id;
  const entries = (draft.feats ?? []).filter((entry): entry is FeatDraft => entry != null);
  const chosen = entries.find((entry) => entry.choiceFeatureId === choiceId);
  const featOf = (entry: FeatDraft) => (catalog.feats ?? []).find((feat) => feat.id === entry.featId);

  if (chosen) {
    // An imported row that is stored keeps its row: it detaches and stays in
    // the list of the PDF's feats. Anything else is dropped.
    const change = () => {
      const keep = context.imported && chosen.id != null;
      onChange(keep
        ? entries.map((entry) => (entry === chosen ? { ...entry, choiceFeatureId: null } : entry))
        : entries.filter((entry) => entry !== chosen));
    };
    return (
      <div className="space-y-1 text-sm text-[#EDEDED]">
        <div className="flex flex-wrap items-center gap-2">
          <span>{featOf(chosen)?.name ?? "A feat"}</span>
          <button type="button" onClick={change} className={BUTTON_CLASS}>Change</button>
        </div>
        <div className="flex flex-wrap items-center gap-2 text-xs text-gray-500">
          <span>Its choices are in the Feats tab.</span>
          <button type="button" onClick={onOpenFeatsTab} className={BUTTON_CLASS}>Open Feats tab</button>
        </div>
      </div>
    );
  }

  const take = (feat: CatalogFeat) =>
    onChange([...entries, { id: null, featId: feat.id, choiceFeatureId: choiceId, picks: [] }]);
  const attach = (target: FeatDraft) =>
    onChange(entries.map((entry) => (entry === target ? { ...entry, choiceFeatureId: choiceId } : entry)));

  const pdfEntries = context.imported
    ? entries.filter((entry) => entry.id != null && entry.choiceFeatureId == null && featOf(entry) !== undefined)
    : [];
  const needle = search.trim().toLowerCase();
  const feats = [...(catalog.feats ?? [])]
    .sort((a, b) => a.name.localeCompare(b.name))
    .filter((feat) => feat.name.toLowerCase().includes(needle));

  function description(feat: CatalogFeat) {
    return (
      <>
        <button
          type="button"
          aria-expanded={expanded === feat.id}
          onClick={() => setExpanded(expanded === feat.id ? null : feat.id)}
          className="text-xs text-gray-500 hover:text-white"
        >
          Description
        </button>
        {expanded === feat.id && (
          <p className="mt-1 w-full whitespace-pre-wrap text-xs text-gray-400">{feat.description}</p>
        )}
      </>
    );
  }

  function pdfRow(entry: FeatDraft, index: number) {
    const feat = featOf(entry)!;
    return (
      <li key={`${entry.id}-${index}`} className="flex flex-wrap items-center gap-2 text-sm text-[#EDEDED]">
        <span>{feat.name}</span>
        {description(feat)}
        <button type="button" onClick={() => attach(entry)} className={BUTTON_CLASS}>Attach</button>
      </li>
    );
  }

  function row(feat: CatalogFeat) {
    const unmet = unmetPrerequisites(feat, null, draft, catalog, context, pickContext.labels);
    const taken = !feat.repeatable && entries.some((entry) => entry.featId === feat.id);
    const reasons = [...(unmet.length > 0 ? [`Requires ${unmet.join(", ")}`] : []), ...(taken ? ["Already taken"] : [])];
    const blocked = reasons.length > 0;
    return (
      <li key={feat.id} className={cn("flex flex-wrap items-center gap-2 text-sm text-[#EDEDED]", blocked && "opacity-60")}>
        <div className="min-w-0">
          <span>{feat.name}</span>
          {blocked && <p className="text-xs text-gray-500">{reasons.join(", ")}</p>}
        </div>
        {description(feat)}
        <button type="button" disabled={blocked} onClick={() => take(feat)} className={BUTTON_CLASS}>Take</button>
      </li>
    );
  }

  return (
    <div className="space-y-2">
      {pdfEntries.length > 0 && (
        <div>
          <p className="text-xs text-gray-500">Feats from the PDF</p>
          <ul className="mt-1 space-y-1">{pdfEntries.map(pdfRow)}</ul>
        </div>
      )}
      <input
        type="search"
        aria-label="Search feats"
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        placeholder="Search feats"
        className="w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
      />
      <ul className="space-y-1">{feats.map(row)}</ul>
    </div>
  );
}
