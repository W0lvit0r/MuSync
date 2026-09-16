import { useId, useState } from "react";
import { CharacterDTO, CharacterSkillDTO, ProficencyLevel, SkillPanel } from "@/types/CharacterSheetTypes";
import { formatOptionalModifier } from "./modifiedValueUtils";
import { filterSkillsByPanel, proficiencyFillColor, proficiencyFillFraction } from "./skillPanelsUtils";

const PANELS: { panel: SkillPanel; label: string }[] = [
  { panel: "COMBAT", label: "Combat" },
  { panel: "EXPLORATION", label: "Exploration" },
  { panel: "SOCIAL", label: "Social" },
];

const HEX_POINTS = "10,1 18,5.5 18,14.5 10,19 2,14.5 2,5.5";

function ProficiencyHexagon({ proficiency }: { proficiency: ProficencyLevel }) {
  const clipId = useId();
  const fraction = proficiencyFillFraction(proficiency);

  return (
    <svg
      width="18"
      height="18"
      viewBox="0 0 20 20"
      className="shrink-0"
      data-testid="proficiency-hexagon"
      data-proficiency={proficiency}
    >
      <polygon points={HEX_POINTS} fill="none" stroke="#6B7280" strokeWidth="1.5" />
      {fraction > 0 && (
        <>
          <clipPath id={clipId}>
            <rect x="0" y="0" width={20 * fraction} height="20" />
          </clipPath>
          <polygon
            points={HEX_POINTS}
            fill={proficiencyFillColor(proficiency)}
            clipPath={`url(#${clipId})`}
          />
        </>
      )}
    </svg>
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
}

export default function SkillPanels({ character }: SkillPanelsProps) {
  const [selectedPanel, setSelectedPanel] = useState<SkillPanel>("COMBAT");
  const skills = filterSkillsByPanel(character.skills, selectedPanel);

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
    </div>
  );
}
