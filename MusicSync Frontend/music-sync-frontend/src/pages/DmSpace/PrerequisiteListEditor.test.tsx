import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import PrerequisiteListEditor from "./PrerequisiteListEditor";
import { emptyPrerequisite } from "./featPrerequisites";
import { FeatPrerequisiteDTO, FeatSummaryDTO } from "@/types/FeatsTypes";

const LABELS = {
  armorProficiencies: { HEAVY_ARMOR: "Heavy Armor" },
  weaponProficiencies: {},
  toolProficiencies: { THIEVES_TOOLS: "Thieves' Tools" },
  languages: {},
};
const FEATS: FeatSummaryDTO[] = [{ id: 2, name: "Grappler (Nox)", global: false, repeatable: false }];

function renderEditor(value: FeatPrerequisiteDTO[]) {
  const onChange = vi.fn();
  const view = render(
    <PrerequisiteListEditor value={value} onChange={onChange} feats={FEATS} proficiencyLabels={LABELS} />,
  );
  return { onChange, ...view };
}

describe("PrerequisiteListEditor", () => {
  it("adds a prerequisite, and switching its type resets its fields", () => {
    const { onChange, rerender } = renderEditor([]);
    fireEvent.click(screen.getByRole("button", { name: "+ Add prerequisite" }));
    expect(onChange).toHaveBeenLastCalledWith([emptyPrerequisite("MIN_LEVEL")]);

    rerender(
      <PrerequisiteListEditor
        value={[{ ...emptyPrerequisite("MIN_LEVEL"), value: 8 }]}
        onChange={onChange}
        feats={FEATS}
        proficiencyLabels={LABELS}
      />,
    );
    fireEvent.change(screen.getByLabelText("Prerequisite 1 type"), { target: { value: "TEXT" } });
    expect(onChange).toHaveBeenLastCalledWith([emptyPrerequisite("TEXT")]);
  });

  it("edits a MIN_ABILITY row's abilities and score", () => {
    const row = emptyPrerequisite("MIN_ABILITY");
    const { onChange } = renderEditor([row]);
    fireEvent.click(screen.getByLabelText("Prerequisite 1 DEX"));
    expect(onChange).toHaveBeenLastCalledWith([{ ...row, abilities: ["DEX"] }]);
    fireEvent.change(screen.getByLabelText("Prerequisite 1 score"), { target: { value: "15" } });
    expect(onChange).toHaveBeenLastCalledWith([{ ...row, value: 15 }]);
  });

  it("offers the chosen category's proficiencies from the labels", () => {
    const row: FeatPrerequisiteDTO = { ...emptyPrerequisite("PROFICIENCY"), proficiencyCategory: "TOOL" };
    const { onChange } = renderEditor([row]);
    expect(screen.getByRole("option", { name: "Thieves' Tools" })).toBeInTheDocument();
    expect(screen.queryByRole("option", { name: "Heavy Armor" })).toBeNull();
    fireEvent.change(screen.getByLabelText("Prerequisite 1 proficiency"), { target: { value: "THIEVES_TOOLS" } });
    expect(onChange).toHaveBeenLastCalledWith([{ ...row, proficiencyValue: "THIEVES_TOOLS" }]);
  });

  it("picks a required feat and removes a row", () => {
    const row = emptyPrerequisite("FEAT");
    const other = emptyPrerequisite("SPELLCASTING");
    const { onChange } = renderEditor([row, other]);
    fireEvent.change(screen.getByLabelText("Prerequisite 1 feat"), { target: { value: "2" } });
    expect(onChange).toHaveBeenLastCalledWith([{ ...row, requiredFeatId: 2 }, other]);
    fireEvent.click(screen.getByRole("button", { name: "Remove prerequisite 1" }));
    expect(onChange).toHaveBeenLastCalledWith([other]);
  });

  it("labels a FEAT prerequisite not in the list with its requiredFeatName, falling back to Feat #id", () => {
    const named: FeatPrerequisiteDTO = {
      ...emptyPrerequisite("FEAT"), requiredFeatId: 99, requiredFeatName: "Deleted Feat (Nox)",
    };
    renderEditor([named]);
    expect(screen.getByRole("option", { name: "Deleted Feat (Nox)" })).toBeInTheDocument();

    const unnamed: FeatPrerequisiteDTO = { ...emptyPrerequisite("FEAT"), requiredFeatId: 98 };
    renderEditor([unnamed]);
    expect(screen.getByRole("option", { name: "Feat #98" })).toBeInTheDocument();
  });
});
