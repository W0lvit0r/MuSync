import { useState } from "react";
import { useCharacterActions } from "@/hooks/useCharacterActions";
import { useSpellbook } from "@/hooks/useSpellbook";
import { useUseState } from "@/hooks/useUseState";
import SpellsModal from "@/pages/CharacterSheet/Spells/SpellsModal";
import { showSpellsButton } from "@/pages/CharacterSheet/Spells/spellsUtils";
import { CharacterDTO } from "@/types/CharacterSheetTypes";
import { CastingTime } from "@/types/SpellsTypes";
import { RestType } from "@/types/ClassesTypes";
import ActionSegment from "./ActionSegment";
import {
  abilityModifierFromCharacter,
  buildBattleViewSegments,
  hasClassesWithoutClassLink,
  resolveFeatureMaxUsesByKey,
  totalCharacterLevel,
} from "./battleViewUtils";

interface BattleViewProps {
  campaignId: number;
  characterId: number;
  // The spellbook read and writes are scoped to the requesting user
  // (spells-e4 Task 6 R2). Sourced by CharacterSheetView from
  // useCharacterSheetData, same as SkillPanels' userId.
  userId: number;
  // E2 sheet-parity Task 8: widened from just `classes` to the whole
  // character -- resolving a Feature's actual max uses (resolveMaxUses)
  // needs the character's ability scores too, not only class levels.
  character: CharacterDTO;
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
export default function BattleView({ campaignId, characterId, userId, character }: BattleViewProps) {
  const { actions, entriesById, loading, error, reload } = useCharacterActions(campaignId, characterId);
  const segments = buildBattleViewSegments(actions, entriesById);
  const classes = character.classes;
  const showAbilitiesHint = hasClassesWithoutClassLink(classes);

  // R1: the ONE useSpellbook instance for the whole sheet. The modal is
  // handed this result rather than calling the hook itself, so opening it
  // never fetches again and there's only one copy of prepared state.
  const book = useSpellbook(campaignId, characterId, userId);
  // R3: the server's caster flag decides; loading hides, error shows.
  const showSpells = showSpellsButton(book.loading, book.error, book.spellbook);
  // R11: one modal for all four segments, mounted only while open -- so its
  // filters are seeded from the clicked segment on every open.
  const [openSpells, setOpenSpells] = useState<OpenSpells | null>(null);

  // Task 8: resolves every Feature's actual max uses off its formula fields
  // (Task 2's resolveMaxUses/levelBasisFor) -- computed here because it
  // needs the character's classes/level/ability scores, none of which
  // ActionSegment or AbilityRow own.
  const totalLevel = totalCharacterLevel(classes);
  const abilityModifierFn = abilityModifierFromCharacter(character);
  const maxUsesByKey = resolveFeatureMaxUsesByKey(actions, classes, totalLevel, abilityModifierFn);

  // The rest -> spellbook handoff (design point for Task 9): a rest clears
  // spell-effect counters too, but those live in the spellbook payload, not
  // in useUseState's own state -- so a completed rest also reloads the ONE
  // useSpellbook instance already in scope for the Spells modal above. Task
  // 9 feeds spellbook-granted counters through useUseState itself; this
  // callback is the seam it hooks into, already wired end-to-end today for
  // the spellbook's own re-read.
  const counters = useUseState(campaignId, characterId, userId, actions, () => {
    book.reload();
  });

  async function handleRest(restType: RestType) {
    await counters.rest(restType);
    // Server-cleared rows (and any other row data) become authoritative
    // again once this reload lands -- see useUseState's own reseed-on-
    // reference-change effect for why re-fetching is enough to reconcile.
    await reload();
  }

  return (
    <section aria-label="Battle View" className="flex w-full max-w-2xl flex-col gap-2">
      <div className="flex justify-end gap-2">
        <button
          type="button"
          onClick={() => handleRest("SHORT_REST")}
          className="border border-[#2A2A2A] bg-[#151515] px-3 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1E1E1E]"
        >
          Short rest
        </button>
        <button
          type="button"
          onClick={() => handleRest("LONG_REST")}
          className="border border-[#2A2A2A] bg-[#151515] px-3 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1E1E1E]"
        >
          Long rest
        </button>
        {/* Deliberate choice (task brief): DAWN counters exist on the wire
            (a Feature can be regainAt DAWN), but the UI only offers the two
            common tabletop rests -- there is no "Dawn" button. */}
      </div>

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
            maxUsesByKey={maxUsesByKey}
            counters={counters}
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
