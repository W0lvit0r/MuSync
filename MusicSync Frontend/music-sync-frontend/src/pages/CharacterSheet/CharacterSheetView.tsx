import { useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { useCharacterSheetData } from "@/hooks/useCharacterSheetData";
import { SkillPanel } from "@/types/CharacterSheetTypes";
import AbilitiesSavingThrows from "./AbilitiesSavingThrows";
import DefensesMovement from "./DefensesMovement";
import FeatsSection from "./FeatsSection";
import BackgroundFeaturesSection from "./BackgroundFeaturesSection";
import SkillPanels from "./SkillPanels";
import BattleView from "./BattleView/BattleView";

export default function CharacterSheetView() {
  const { campaignId, isOwner, characterId } = useParams<{
    campaignId: string;
    isOwner: string;
    characterId: string;
  }>();
  const navigate = useNavigate();
  const { character, loading, error, userId } = useCharacterSheetData(
    Number(campaignId),
    Number(characterId),
  );
  const canEdit =
    character !== null && (isOwner === "1" || userId === character.ownerId);
  // SkillPanels owns which of Combat/Exploration/Social is selected and
  // reports it here, rather than that state being hoisted out of it -- the
  // Battle-View only appears under Combat (the default panel).
  const [selectedSkillPanel, setSelectedSkillPanel] = useState<SkillPanel>("COMBAT");

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Character Sheet</h1>
          <p className="mt-0.5 text-sm text-gray-500">
            Campaign #{campaignId}
          </p>
        </div>
        <div className="flex gap-3">
          {canEdit && (
            <button
              onClick={() =>
                navigate(
                  `/charactersheet/${campaignId}/${isOwner}/${characterId}/edit`,
                )
              }
              className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
            >
              Edit
            </button>
          )}
          <button
            onClick={() => navigate(`/charactersheet/${campaignId}/${isOwner}`)}
            className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
          >
            Back
          </button>
        </div>
      </div>

      {loading ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-gray-600">Loading...</p>
        </div>
      ) : error ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-red-500">{error}</p>
        </div>
      ) : character === null ? null : (
        <div className="flex flex-1 flex-col items-center gap-6 overflow-y-auto px-8 py-8">
          <AbilitiesSavingThrows character={character} />
          <DefensesMovement character={character} />
          <FeatsSection feats={character.feats ?? []} />
          <BackgroundFeaturesSection features={character.backgroundFeatures ?? []} />
          <SkillPanels
            character={character}
            campaignId={Number(campaignId)}
            userId={userId ?? 0}
            onPanelChange={setSelectedSkillPanel}
          />
          {selectedSkillPanel === "COMBAT" && (
            <BattleView
              campaignId={Number(campaignId)}
              characterId={character.id}
              userId={userId ?? 0}
              character={character}
            />
          )}
        </div>
      )}
    </div>
  );
}
