import { useState } from "react";
import { useCharacterActions } from "@/hooks/useCharacterActions";
import { useSpellbook } from "@/hooks/useSpellbook";
import SpellsModal from "@/pages/CharacterSheet/Spells/SpellsModal";
import { showSpellsButton } from "@/pages/CharacterSheet/Spells/spellsUtils";
import { ClassDTO } from "@/types/CharacterSheetTypes";
import { CastingTime } from "@/types/SpellsTypes";
import ActionSegment from "./ActionSegment";
import { buildBattleViewSegments, hasClassesWithoutCampaignLink } from "./battleViewUtils";

interface BattleViewProps {
  campaignId: number;
  characterId: number;
  // The spellbook read and writes are scoped to the requesting user
  // (spells-e4 Task 6 R2). Sourced by CharacterSheetView from
  // useCharacterSheetData, same as SkillPanels' userId.
  userId: number;
  // useCharacterActions doesn't carry the character's class entries -- this
  // is sourced by the caller (CharacterSheetView) from useCharacterSheetData
  // instead, and used only to decide whether the "no class abilities yet"
  // hint applies.
  classes: ClassDTO[];
}

// Which segment opened the Spells modal; null while it's closed. A wrapper
// object rather than `CastingTime | null` directly, because null is itself a
// valid casting time here (Free Action opens unfiltered).
interface OpenSpells {
  castingTime: CastingTime | null;
}

// The four collapsible segments -- Action, Bonus Action, Reaction, Free
// Action -- plus the loading and error states around them. Always renders
// all four segments once loaded, even when every one of them is empty: an
// empty segment still shows its header (see buildBattleViewSegments /
// ActionSegment); its Spells button follows showSpellsButton.
export default function BattleView({ campaignId, characterId, userId, classes }: BattleViewProps) {
  const { actions, entriesById, loading, error } = useCharacterActions(campaignId, characterId);
  const segments = buildBattleViewSegments(actions, entriesById);
  const showAbilitiesHint = hasClassesWithoutCampaignLink(classes);

  // R1: the ONE useSpellbook instance for the whole sheet. The modal is
  // handed this result rather than calling the hook itself, so opening it
  // never fetches again and there's only one copy of prepared state.
  const book = useSpellbook(campaignId, characterId, userId);
  // R3: the server's caster flag decides; loading hides, error shows.
  const showSpells = showSpellsButton(book.loading, book.error, book.spellbook);
  // R11: one modal for all four segments, mounted only while open -- so its
  // filters are seeded from the clicked segment on every open.
  const [openSpells, setOpenSpells] = useState<OpenSpells | null>(null);

  return (
    <section aria-label="Battle View" className="flex w-full max-w-2xl flex-col gap-2">
      {error ? (
        // Review fix: the spellbook loads independently of the actions, so a
        // failed actions read keeps spell access. With no segment to take a
        // casting time from, this button opens the same modal unfiltered.
        <div className="flex items-center gap-3">
          <p className="flex-1 text-sm text-red-500">{error}</p>
          {showSpells && (
            <button
              type="button"
              onClick={() => setOpenSpells({ castingTime: null })}
              className="border border-[#2A2A2A] bg-[#151515] px-3 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1E1E1E]"
            >
              Spells
            </button>
          )}
        </div>
      ) : loading && actions.length === 0 ? (
        <p className="text-sm text-gray-500">Loading actions...</p>
      ) : (
        segments.map((segment) => (
          <ActionSegment
            key={segment.actionType}
            segment={segment}
            defaultExpanded={segment.actionType === "ACTION"}
            entriesById={entriesById}
            showAbilitiesHint={showAbilitiesHint}
            showSpells={showSpells}
            onOpenSpells={(castingTime) => setOpenSpells({ castingTime })}
          />
        ))
      )}

      {openSpells && (
        <SpellsModal
          book={book}
          initialCastingTime={openSpells.castingTime}
          onClose={() => setOpenSpells(null)}
        />
      )}
    </section>
  );
}
