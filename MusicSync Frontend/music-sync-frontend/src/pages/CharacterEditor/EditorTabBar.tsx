import { cn } from "@/lib/utils";
import type { DraftFieldError, DraftTab } from "@/types/CharacterEditorTypes";

export const EDITOR_TABS: { id: DraftTab; label: string }[] = [
  { id: "GENERAL", label: "General" },
  { id: "CLASS", label: "Class" },
  { id: "SPECIES", label: "Species" },
  { id: "ABILITIES", label: "Abilities" },
  { id: "FEATS", label: "Feats" },
  { id: "SPELLS", label: "Spells" },
  { id: "BACKGROUND", label: "Background" },
];

// One entry of the unfinished list: the choices with picks left
// (unfinishedChoices) and the feat items (unfinishedFeatItems).
export interface UnfinishedItem {
  tab: DraftTab;
  text: string;
}

export interface EditorTabBarProps {
  activeTab: DraftTab;
  errors: DraftFieldError[];
  saving: boolean;
  unfinished: UnfinishedItem[];
  // B3b: the Spells tab exists while an entry of the draft chooses spells.
  showSpells: boolean;
  onSelect: (tab: DraftTab) => void;
  onFinish: () => void;
}

// DmSpaceSpellsView's tab markup plus a red dot on every tab with an error,
// and the Finish button to the right of the tabs.
export default function EditorTabBar({
  activeTab, errors, saving, unfinished, showSpells, onSelect, onFinish,
}: EditorTabBarProps) {
  return (
    <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8">
      <div role="tablist" className="flex gap-6">
        {EDITOR_TABS.filter((tab) => tab.id !== "SPELLS" || showSpells).map((tab) => {
          const hasError = errors.some((e) => e.tab === tab.id);
          return (
            <button
              key={tab.id}
              role="tab"
              aria-selected={tab.id === activeTab}
              onClick={() => onSelect(tab.id)}
              className={cn(
                "-mb-px flex items-center gap-1.5 border-b-2 py-3 text-sm tracking-wide transition",
                tab.id === activeTab
                  ? "border-[#EDEDED] text-[#EDEDED]"
                  : "border-transparent text-gray-500 hover:text-gray-300",
              )}
            >
              {tab.label}
              {hasError && (
                <>
                  <span
                    data-testid={`tab-error-${tab.id}`}
                    aria-hidden="true"
                    className="inline-block h-1.5 w-1.5 rounded-full bg-red-500"
                  />
                  <span className="sr-only"> (has errors)</span>
                </>
              )}
            </button>
          );
        })}
      </div>
      <div className="flex items-center gap-4">
        {unfinished.length > 0 && (
          <div className="flex flex-wrap items-center gap-2 text-xs text-gray-500">
            <span>Unfinished choices</span>
            {unfinished.map((entry, index) => (
              <button
                key={`${index}-${entry.text}`}
                onClick={() => onSelect(entry.tab)}
                className="border border-[#2A2A2A] px-2 py-1 text-gray-400 transition hover:text-[#EDEDED]"
              >
                {entry.text}
              </button>
            ))}
          </div>
        )}
        <button
          onClick={onFinish}
          disabled={saving}
          className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
        >
          {saving ? "Saving…" : "Finish"}
        </button>
      </div>
    </div>
  );
}
