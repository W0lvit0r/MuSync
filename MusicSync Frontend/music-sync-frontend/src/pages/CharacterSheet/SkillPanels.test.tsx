import { describe, it, expect } from "vitest";
import { render, screen, within, fireEvent } from "@testing-library/react";
import SkillPanels from "./SkillPanels";
import { buildCharacterDTO } from "@/test/characterSheetFixtures";
import { CharacterSkillDTO } from "@/types/CharacterSheetTypes";

function skill(overrides: Partial<CharacterSkillDTO> = {}): CharacterSkillDTO {
  return {
    id: 1,
    skillDefinitionId: 1,
    skillName: "Stealth",
    mainAbility: "DEX",
    modifier: -2,
    proficiency: "NONE",
    disadvantage: false,
    views: [],
    ...overrides,
  };
}

describe("SkillPanels", () => {
  it("renders the three panel tabs", () => {
    render(<SkillPanels character={buildCharacterDTO({ skills: [] })} />);
    expect(screen.getByRole("button", { name: "Combat" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Exploration" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Social" })).toBeInTheDocument();
  });

  it("marks exactly the selected tab as aria-pressed", () => {
    render(<SkillPanels character={buildCharacterDTO({ skills: [] })} />);
    expect(screen.getByRole("button", { name: "Combat" })).toHaveAttribute(
      "aria-pressed",
      "true",
    );
    expect(screen.getByRole("button", { name: "Exploration" })).toHaveAttribute(
      "aria-pressed",
      "false",
    );

    fireEvent.click(screen.getByRole("button", { name: "Social" }));
    expect(screen.getByRole("button", { name: "Combat" })).toHaveAttribute(
      "aria-pressed",
      "false",
    );
    expect(screen.getByRole("button", { name: "Social" })).toHaveAttribute(
      "aria-pressed",
      "true",
    );
  });

  it("defaults to the Combat panel, showing only Combat-view skills", () => {
    render(
      <SkillPanels
        character={buildCharacterDTO({
          skills: [
            skill({ id: 1, skillName: "Athletics", views: ["COMBAT"] }),
            skill({ id: 2, skillName: "Deception", views: ["SOCIAL"] }),
          ],
        })}
      />,
    );
    expect(screen.getByText("Athletics")).toBeInTheDocument();
    expect(screen.queryByText("Deception")).not.toBeInTheDocument();
  });

  it("switches panels when a different tab is clicked", () => {
    render(
      <SkillPanels
        character={buildCharacterDTO({
          skills: [
            skill({ id: 1, skillName: "Athletics", views: ["COMBAT"] }),
            skill({ id: 2, skillName: "Deception", views: ["SOCIAL"] }),
          ],
        })}
      />,
    );
    fireEvent.click(screen.getByRole("button", { name: "Social" }));
    expect(screen.getByText("Deception")).toBeInTheDocument();
    expect(screen.queryByText("Athletics")).not.toBeInTheDocument();
  });

  it("shows a multi-panel skill in every panel it belongs to", () => {
    render(
      <SkillPanels
        character={buildCharacterDTO({
          skills: [skill({ id: 1, skillName: "Medicine", views: ["COMBAT", "EXPLORATION"] })],
        })}
      />,
    );
    expect(screen.getByText("Medicine")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Exploration" }));
    expect(screen.getByText("Medicine")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Social" }));
    expect(screen.queryByText("Medicine")).not.toBeInTheDocument();
  });

  it("shows each skill's signed modifier", () => {
    render(
      <SkillPanels
        character={buildCharacterDTO({
          skills: [skill({ id: 1, skillName: "Perception", modifier: 8, views: ["COMBAT"] })],
        })}
      />,
    );
    expect(within(screen.getByTestId("skill-row-1")).getByText("+8")).toBeInTheDocument();
  });

  it("renders the proficiency hexagon with the skill's proficiency level", () => {
    render(
      <SkillPanels
        character={buildCharacterDTO({
          skills: [skill({ id: 1, skillName: "Perception", proficiency: "EXPERTISE", views: ["COMBAT"] })],
        })}
      />,
    );
    const row = within(screen.getByTestId("skill-row-1"));
    expect(row.getByTestId("proficiency-hexagon")).toHaveAttribute(
      "data-proficiency",
      "EXPERTISE",
    );
  });

  it("colors a Disadvantage skill's whole row red", () => {
    render(
      <SkillPanels
        character={buildCharacterDTO({
          skills: [skill({ id: 1, skillName: "Stealth", disadvantage: true, views: ["COMBAT"] })],
        })}
      />,
    );
    expect(screen.getByTestId("skill-row-1")).toHaveClass("bg-red-900/40");
  });

  it("does not color a non-Disadvantage skill's row red", () => {
    render(
      <SkillPanels
        character={buildCharacterDTO({
          skills: [skill({ id: 1, skillName: "Stealth", disadvantage: false, views: ["COMBAT"] })],
        })}
      />,
    );
    expect(screen.getByTestId("skill-row-1")).not.toHaveClass("bg-red-900/40");
  });
});
