import { useEffect, useState } from "react";
import { Navigate, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { cn } from "@/lib/utils";
import { DISCARD_CHANGES_MESSAGE } from "@/hooks/useSpellListDraft";
import SpellsTab from "./Spells/SpellsTab";
import SpellListsTab from "./Spells/SpellListsTab";

type SpellsViewTab = "spells" | "lists";

const TABS: { id: SpellsViewTab; label: string }[] = [
  { id: "spells", label: "Spells" },
  { id: "lists", label: "Spell Lists" },
];

export default function DmSpaceSpellsView() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const activeTab: SpellsViewTab = searchParams.get("tab") === "lists" ? "lists" : "spells";
  const [listsDirty, setListsDirty] = useState(false);

  // Covers reload/close. In-app navigation is guarded by confirmLeave;
  // the browser back button isn't -- HashRouter has no useBlocker.
  useEffect(() => {
    if (!listsDirty) return;
    function handleBeforeUnload(event: BeforeUnloadEvent) {
      event.preventDefault();
      event.returnValue = "";
    }
    window.addEventListener("beforeunload", handleBeforeUnload);
    return () => window.removeEventListener("beforeunload", handleBeforeUnload);
  }, [listsDirty]);

  if (isOwner !== "1") {
    return <Navigate to={`/homepage/${campaignId}/${isOwner}`} replace />;
  }

  function confirmLeave(): boolean {
    return !listsDirty || window.confirm(DISCARD_CHANGES_MESSAGE);
  }

  function switchTab(next: SpellsViewTab) {
    if (next === activeTab || !confirmLeave()) return;
    setListsDirty(false);
    setSearchParams({ tab: next });
  }

  function goBack() {
    if (!confirmLeave()) return;
    navigate(`/dm-space/${campaignId}/${isOwner}`);
  }

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Spells</h1>
          <p className="mt-0.5 text-sm text-gray-500">
            Campaign #{campaignId} &middot; DM-Space
          </p>
        </div>
        <button
          onClick={goBack}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Back
        </button>
      </div>

      <div role="tablist" className="flex gap-6 border-b border-[#1E1E1E] px-8">
        {TABS.map((tab) => (
          <button
            key={tab.id}
            role="tab"
            aria-selected={tab.id === activeTab}
            onClick={() => switchTab(tab.id)}
            className={cn(
              "-mb-px border-b-2 py-3 text-sm tracking-wide transition",
              tab.id === activeTab
                ? "border-[#EDEDED] text-[#EDEDED]"
                : "border-transparent text-gray-500 hover:text-gray-300",
            )}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {activeTab === "spells" ? (
        <SpellsTab campaignId={Number(campaignId)} />
      ) : (
        <SpellListsTab campaignId={Number(campaignId)} onDirtyChange={setListsDirty} />
      )}
    </div>
  );
}
