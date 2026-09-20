import { useEffect, useState } from "react";
import { CharacterDTO, CharacterSkillDTO, ProficencyLevel, SkillPanel } from "@/types/CharacterSheetTypes";
import { Hexagon } from "./Hexagon";
import { formatOptionalModifier } from "./modifiedValueUtils";
import { filterSkillsByPanel, proficiencyFillColor, proficiencyFillFraction } from "./skillPanelsUtils";
import SpecialProficienciesModal from "./SpecialProficienciesModal";
import ConditionsModal from "./ConditionsModal";

const PANELS: { panel: SkillPanel; label: string }[] = [
  { panel: "COMBAT", label: "Combat" },
  { panel: "EXPLORATION", label: "Exploration" },
  { panel: "SOCIAL", label: "Social" },
];

function ProficiencyHexagon({ proficiency }: { proficiency: ProficencyLevel }) {
  return (
    <Hexagon
      fraction={proficiencyFillFraction(proficiency)}
      fillColor={proficiencyFillColor(proficiency)}
      data-testid="proficiency-hexagon"
      data-proficiency={proficiency}
    />
  );
}

function SkillRow({ skill }: { skill: CharacterSkillDTO }) {
  return (
    <div
      data-testid={`skill-row-${skill.id}`}
      className={`flex items-center justify-between rounded px-3 py-2 ${
        skill.disadvantage ? "bg-red-900/40 text-red-300" : "bg-[#151515] text-[#EDEDED]"
      }`}
    >
      <span>{skill.skillName}</span>
      <div className="flex items-center gap-2">
        <span>{formatOptionalModifier(skill.modifier)}</span>
        <ProficiencyHexagon proficiency={skill.proficiency} />
      </div>
    </div>
  );
}

interface SkillPanelsProps {
  character: CharacterDTO;
  campaignId: number;
  userId: number;
  // Reports the selected panel upward. Additive: SkillPanels still owns
  // selectedPanel itself, so existing callers (and their tests) that don't
  // pass this see no change in behaviour. CharacterSheetView uses it to
  // show the Battle-View only under Combat, rather than this state being
  // hoisted out of SkillPanels.
  onPanelChange?: (panel: SkillPanel) => void;
}

export default function SkillPanels({ character, campaignId, userId, onPanelChange }: SkillPanelsProps) {
  const [selectedPanel, setSelectedPanel] = useState<SkillPanel>("COMBAT");
  // Mounted only while open, so the label request (MUSYNC-250) is never
  // made for a player who doesn't open the window.
  const [showProficiencies, setShowProficiencies] = useState(false);
  // Same mounted-only-while-open treatment as the proficiencies window, so
  // neither the projection nor the descriptions are fetched for a player who
  // never opens it.
  const [showConditions, setShowConditions] = useState(false);
  const skills = filterSkillsByPanel(character.skills, selectedPanel);

  useEffect(() => {
    onPanelChange?.(selectedPanel);
  }, [selectedPanel, onPanelChange]);

  return (
    <div className="flex w-full max-w-2xl flex-col gap-3">
      <div className="flex">
        {PANELS.map(({ panel, label }) => (
          <button
            key={panel}
            onClick={() => setSelectedPanel(panel)}
            aria-pressed={selectedPanel === panel}
            className={`flex-1 py-2 text-sm tracking-wide transition ${
              selectedPanel === panel
                ? "bg-[#2A2A2A] font-semibold text-[#EDEDED]"
                : "bg-[#151515] text-gray-500 hover:bg-[#1A1A1A]"
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      <div className="flex flex-col gap-1">
        {skills.map((skill) => (
          <SkillRow key={skill.id} skill={skill} />
        ))}
      </div>

      <button
        onClick={() => setShowProficiencies(true)}
        className="border border-[#2A2A2A] bg-[#151515] py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
      >
        Special Proficiencies
      </button>

      {showProficiencies && (
        <SpecialProficienciesModal
          character={character}
          onClose={() => setShowProficiencies(false)}
        />
      )}

      <button
        onClick={() => setShowConditions(true)}
        className="border border-[#2A2A2A] bg-[#151515] py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
      >
        Conditions
      </button>

      {showConditions && (
        <ConditionsModal
          campaignId={campaignId}
          userId={userId}
          character={character}
          onClose={() => setShowConditions(false)}
        />
      )}
    </div>
  );
}
