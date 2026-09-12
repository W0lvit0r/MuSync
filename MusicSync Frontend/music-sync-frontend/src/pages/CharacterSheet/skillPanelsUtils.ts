import { CharacterSkillDTO, ProficencyLevel, SkillPanel } from "@/types/CharacterSheetTypes";

// Per MUSYNC-106's AC: a panel shows the skills whose Views includes the
// selected panel. A custom skill's Views is always empty (MUSYNC-100 never
// populates it), so it correctly appears in no panel yet.
export function filterSkillsByPanel(
  skills: CharacterSkillDTO[],
  panel: SkillPanel,
): CharacterSkillDTO[] {
  return skills.filter((skill) => skill.views.includes(panel));
}

// Proficiency hexagon: empty (0) for NONE, half (0.5) for HALF, full (1) for
// FULL and EXPERTISE -- EXPERTISE differs from FULL by color, not fill.
export function proficiencyFillFraction(proficiency: ProficencyLevel): number {
  if (proficiency === "NONE") return 0;
  if (proficiency === "HALF") return 0.5;
  return 1;
}

export function proficiencyFillColor(proficiency: ProficencyLevel): string {
  return proficiency === "EXPERTISE" ? "#EAB308" : "#3B82F6";
}
