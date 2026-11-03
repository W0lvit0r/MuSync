import { useEffect, useMemo, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { DraftUpdate, useCharacterDraft } from "@/hooks/useCharacterDraft";
import { DISCARD_CHANGES_MESSAGE } from "@/hooks/useSpellListDraft";
import type { DraftFieldError, DraftTab } from "@/types/CharacterEditorTypes";
import { firstErrorTab, validateDraft } from "./validateDraft";
import EditorTabBar from "./EditorTabBar";
import GeneralTab from "./GeneralTab";
import ClassTab from "./ClassTab";
import SpeciesTab from "./SpeciesTab";
import AbilitiesTab from "./AbilitiesTab";
import BackgroundTab from "./BackgroundTab";
import AdjustmentList from "./AdjustmentList";
import type { PickContext } from "./editorFields";
import { scorePreviews } from "./scorePreview";
import { openChoices, proficientSkillIds, unfinishedChoices } from "./picks";
import { trimDraft, unfinishedFeatItems } from "./feats";
import FeatsTab from "./FeatsTab";
import SpellsTab from "./SpellsTab";
import { unfinishedBackgroundItems } from "./backgrounds";
import { draftSpellBlocks, unfinishedSpellItems } from "./classSpells";
import { spellsById } from "./spells";
import { useSpellDetail } from "@/hooks/useSpellDetail";

export default function CharacterEditorView() {
  const { campaignId, isOwner, characterId } = useParams<{
    campaignId: string;
    isOwner: string;
    characterId?: string;
  }>();
  const editId = characterId === undefined ? null : Number(characterId);
  const navigate = useNavigate();
  const {
    catalog, draft, setDraft, dirty, loading, loadError,
    adjustments, imported, unlinkedClassNames, originalAbilities, removeAdjustment, saving, save,
    proficientSkillIds: baselineSkillIds, proficiencyLabels, loadNotices, featContext, spells, spellContext,
    userId, originalBackgroundId, backgroundText, backgroundsWithGold,
  } = useCharacterDraft(Number(campaignId), editId);

  const [activeTab, setActiveTab] = useState<DraftTab>("GENERAL");
  // B3b: the class entries that choose spells; the Spells tab exists while
  // there is one. The spell texts are kept for the whole editor session.
  const spellBlocks = useMemo(
    () => (catalog ? draftSpellBlocks(draft, catalog, spellContext, featContext) : []),
    [draft, catalog, spellContext, featContext],
  );
  const spellDetails = useSpellDetail(Number(campaignId), userId);
  const spellsTabShown = spellBlocks.length > 0;
  // The last entry that chooses spells can go while the tab is open.
  useEffect(() => {
    if (activeTab === "SPELLS" && !spellsTabShown) setActiveTab("CLASS");
  }, [activeTab, spellsTabShown]);
  // After the first Finish, client errors follow the draft live; server
  // errors are shown until the next change.
  const [attempted, setAttempted] = useState(false);
  const [serverErrors, setServerErrors] = useState<DraftFieldError[] | null>(null);
  const [saveMessage, setSaveMessage] = useState<string | null>(null);
  // B6: what the last change trimmed; null until a change replaces the
  // notices of the load.
  const [changeNotices, setChangeNotices] = useState<string[] | null>(null);
  const notices = changeNotices ?? loadNotices;

  const errors: DraftFieldError[] =
    serverErrors ?? (attempted && catalog
      ? validateDraft(draft, catalog, originalAbilities, baselineSkillIds, proficiencyLabels, featContext, spells,
        spellContext, originalBackgroundId)
      : []);

  // Covers reload/close. In-app navigation is guarded by confirmLeave;
  // the browser back button isn't -- HashRouter has no useBlocker.
  useEffect(() => {
    if (!dirty) return;
    function handleBeforeUnload(event: BeforeUnloadEvent) {
      event.preventDefault();
      event.returnValue = "";
    }
    window.addEventListener("beforeunload", handleBeforeUnload);
    return () => window.removeEventListener("beforeunload", handleBeforeUnload);
  }, [dirty]);

  const confirmLeave = () => !dirty || window.confirm(DISCARD_CHANGES_MESSAGE);

  // CampaignShellLayout's Ctrl+N jumps to Notes from a bubbling window
  // listener; this capture-phase one runs first and stops it on cancel.
  useEffect(() => {
    if (!dirty) return;
    function handleKeyDown(event: KeyboardEvent) {
      if (!event.ctrlKey || event.key.toLowerCase() !== "n") return;
      if (window.confirm(DISCARD_CHANGES_MESSAGE)) return;
      event.preventDefault();
      event.stopImmediatePropagation();
    }
    window.addEventListener("keydown", handleKeyDown, true);
    return () => window.removeEventListener("keydown", handleKeyDown, true);
  }, [dirty]);

  function goBack() {
    if (!confirmLeave()) return;
    const base = `/charactersheet/${campaignId}/${isOwner}`;
    navigate(editId === null ? base : `${base}/${editId}`);
  }

  function update(change: DraftUpdate) {
    const next = typeof change === "function" ? change(draft) : { ...draft, ...change };
    if (catalog) {
      // Picks and feats: a changed choice takes its feat entry along (F12).
      // B3b: a class's newly chosen spells that stopped fitting go too.
      const trimmed = trimDraft(next, catalog, featContext, spells, spellContext, proficiencyLabels);
      setDraft(trimmed.draft);
      setChangeNotices(trimmed.notices);
    } else {
      setDraft(next);
    }
    setServerErrors(null);
    setSaveMessage(null);
  }

  function showErrors(found: DraftFieldError[]) {
    setServerErrors(found);
    const tab = firstErrorTab(found);
    if (tab) setActiveTab(tab);
  }

  async function finish() {
    if (saving || !catalog) return;
    setAttempted(true);
    setSaveMessage(null);
    // Validated here as well as in save() so the jump happens at once.
    const clientErrors = validateDraft(draft, catalog, originalAbilities, baselineSkillIds, proficiencyLabels, featContext,
      spells, spellContext, originalBackgroundId);
    if (clientErrors.length > 0) {
      showErrors(clientErrors);
      return;
    }
    const result = await save();
    if (result.ok) {
      navigate(`/charactersheet/${campaignId}/${isOwner}/${result.characterId}`);
      return;
    }
    showErrors(result.errors);
    setSaveMessage(result.message);
  }

  const totalLevel = draft.classes.reduce(
    (sum, c) => sum + (c && Number.isFinite(c.level) ? c.level : 0),
    0,
  );

  const pickContext: PickContext | null = catalog
    ? {
      open: openChoices(draft, catalog),
      picks: draft.picks ?? [],
      skills: catalog.skills ?? [],
      labels: proficiencyLabels,
      spells,
      proficient: (featureId) => proficientSkillIds(draft, catalog, baselineSkillIds, featureId),
      errors,
      onChange: (picks) => update({ picks }),
      feats: {
        draft,
        catalog,
        context: featContext,
        onChange: (feats) => update({ feats }),
        onOpenFeatsTab: () => setActiveTab("FEATS"),
      },
    }
    : null;

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">{editId === null ? "New Character" : "Edit Character"}</h1>
          <p className="mt-0.5 text-sm text-gray-500">Campaign #{campaignId}</p>
        </div>
        <button
          onClick={goBack}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Back
        </button>
      </div>

      {loading ? (
        <p className="px-8 py-6 text-sm text-gray-500">Loading…</p>
      ) : loadError || !catalog ? (
        <p className="px-8 py-6 text-sm text-red-500">{loadError ?? "Failed to load the character editor."}</p>
      ) : (
        <>
          <EditorTabBar
            activeTab={activeTab}
            errors={errors}
            saving={saving}
            unfinished={[
              ...unfinishedChoices(draft, catalog),
              ...unfinishedFeatItems(draft, catalog, featContext, proficiencyLabels),
              ...unfinishedSpellItems(spellBlocks, spellsById(spells)),
              ...unfinishedBackgroundItems(draft, catalog, originalBackgroundId, imported, proficiencyLabels),
            ]}
            showSpells={spellsTabShown}
            onSelect={setActiveTab}
            onFinish={finish}
          />
          {notices.map((notice, index) => (
            <p key={`${index}-${notice}`} role="status" className="px-8 pt-2 text-xs text-amber-400">{notice}</p>
          ))}
          {saveMessage && <p className="px-8 pt-3 text-xs text-red-500">{saveMessage}</p>}
          {/* Spell errors have no tab to show them in while no entry chooses spells. */}
          {!spellsTabShown && errors.filter((e) => e.tab === "SPELLS").map((e, index) => (
            <p key={`${index}-${e.message}`} className="px-8 pt-1 text-xs text-red-500">{e.message}</p>
          ))}
          <AdjustmentList
            adjustments={adjustments}
            // The open choices include the FEAT choices (B2b).
            pickNotice={imported && openChoices(draft, catalog).length > 0}
            onRemove={removeAdjustment}
          />

          <div className="px-8 py-6">
            {activeTab === "GENERAL" && <GeneralTab draft={draft} errors={errors} onChange={update} />}
            {activeTab === "CLASS" && pickContext && (
              <>
                {unlinkedClassNames.length > 0 && (
                  <p className="mb-3 text-xs text-gray-500">
                    Imported classes not linked to the catalogue (kept unchanged): {unlinkedClassNames.join(", ")}
                  </p>
                )}
                <ClassTab
                  draft={draft}
                  catalog={catalog}
                  errors={errors}
                  pickContext={pickContext}
                  onChange={(classes) => update({ classes })}
                />
              </>
            )}
            {activeTab === "SPECIES" && pickContext && (
              <SpeciesTab
                draft={draft}
                catalog={catalog}
                errors={errors}
                totalLevel={Math.max(1, totalLevel)}
                pickContext={pickContext}
                onChange={(patch) => update(patch)}
              />
            )}
            {activeTab === "ABILITIES" && (
              <AbilitiesTab
                draft={draft}
                previews={scorePreviews(draft, catalog, [], adjustments)}
                errors={errors}
                onChange={update}
              />
            )}
            {activeTab === "FEATS" && pickContext && <FeatsTab pickContext={pickContext} />}
            {activeTab === "SPELLS" && spellsTabShown && (
              <SpellsTab
                draft={draft}
                blocks={spellBlocks}
                spells={spells}
                chosenElsewhere={spellContext.chosenElsewhere}
                errors={errors}
                details={spellDetails}
                onChange={(classes) => update({ classes })}
              />
            )}
            {activeTab === "BACKGROUND" && pickContext && (
              <BackgroundTab
                draft={draft}
                catalog={catalog}
                errors={errors}
                originalBackgroundId={originalBackgroundId}
                imported={imported}
                backgroundText={backgroundText}
                backgroundsWithGold={backgroundsWithGold}
                pickContext={pickContext}
                onChange={update}
              />
            )}
          </div>
        </>
      )}
    </div>
  );
}
