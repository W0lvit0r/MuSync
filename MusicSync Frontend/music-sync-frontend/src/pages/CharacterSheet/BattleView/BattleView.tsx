import { useCharacterActions } from "@/hooks/useCharacterActions";
import { ClassDTO } from "@/types/CharacterSheetTypes";
import ActionSegment from "./ActionSegment";
import { buildBattleViewSegments, hasClassesWithoutCampaignLink } from "./battleViewUtils";

interface BattleViewProps {
  campaignId: number;
  characterId: number;
  // useCharacterActions doesn't carry the character's class entries -- this
  // is sourced by the caller (CharacterSheetView) from useCharacterSheetData
  // instead, and used only to decide whether the "no class abilities yet"
  // hint applies.
  classes: ClassDTO[];
}

// The four collapsible segments -- Action, Bonus Action, Reaction, Free
// Action -- plus the loading and error states around them. Always renders
// all four segments once loaded, even when every one of them is empty: an
// empty segment still shows its header and Spells button (see
// buildBattleViewSegments / ActionSegment).
export default function BattleView({ campaignId, characterId, classes }: BattleViewProps) {
  const { actions, entriesById, loading, error } = useCharacterActions(campaignId, characterId);
  const segments = buildBattleViewSegments(actions, entriesById);
  const showAbilitiesHint = hasClassesWithoutCampaignLink(classes);

  return (
    <section aria-label="Battle View" className="flex w-full max-w-2xl flex-col gap-2">
      {error ? (
        <p className="text-sm text-red-500">{error}</p>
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
          />
        ))
      )}
    </section>
  );
}
