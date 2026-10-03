import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import SpeciesTab from "./SpeciesTab";
import { emptyDraft } from "./validateDraft";
import {
  buildCatalog, buildCatalogSpecies, buildFeatCatalog, buildFeatContext, buildFeatDraft, buildPick, buildPickCatalog,
  buildPickContext, buildValidDraft, FEAT_PARTS, FEATS, FEATURES, VARIANT_HUMAN,
} from "@/test/characterEditorFixtures";
import type { CharacterCatalog, CharacterDraft, DraftFieldError } from "@/types/CharacterEditorTypes";
import type { FeatureDTO } from "@/types/ClassesTypes";

function setup(draft: CharacterDraft, errors: DraftFieldError[] = [], catalog: CharacterCatalog = buildCatalog(), totalLevel = 3) {
  const onChange = vi.fn();
  const onPicks = vi.fn();
  const onFeats = vi.fn();
  const pickContext = buildPickContext(draft, catalog, {
    onChange: onPicks,
    errors,
    feats: { draft, catalog, context: buildFeatContext(), onChange: onFeats, onOpenFeatsTab: vi.fn() },
  });
  const view = render(
    <SpeciesTab
      draft={draft} catalog={catalog} errors={errors} totalLevel={totalLevel} pickContext={pickContext}
      onChange={onChange}
    />,
  );
  return { onChange, onPicks, onFeats, ...view };
}

function feat(id: number, name: string, level: number): FeatureDTO {
  return {
    id, kind: "GRANTED", name, level, description: "d", maxUses: null, regainAt: null,
    actions: [], passives: [], options: [], pickCounts: [],
  };
}

describe("SpeciesTab", () => {
  it("lists parents as non-clickable headings with leaves under them, plus top-level species", () => {
    const catalog = buildCatalog();
    catalog.species[1] = buildCatalogSpecies({ homebrew: true });
    setup(emptyDraft(), [], catalog);
    expect(screen.getByText("Dwarf")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /^Dwarf$/ })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Hill Dwarf/ })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Changeling/ })).toBeInTheDocument();
    expect(screen.getByText("Homebrew")).toBeInTheDocument();
  });

  it("selecting a single-size leaf sets the species and its size", () => {
    const { onChange } = setup(emptyDraft());
    fireEvent.click(screen.getByRole("button", { name: /Hill Dwarf/ }));
    expect(onChange).toHaveBeenCalledWith({ speciesId: 21, size: "MEDIUM" });
  });

  it("selecting a multi-size species sets the species and clears the size", () => {
    const { onChange } = setup(emptyDraft());
    fireEvent.click(screen.getByRole("button", { name: /Changeling/ }));
    expect(onChange).toHaveBeenCalledWith({ speciesId: 22, size: null });
  });

  it("shows only the chosen species with its features up to the total level", () => {
    const catalog = buildCatalog();
    catalog.species[1] = buildCatalogSpecies({ features: [feat(1, "Darkvision", 1), feat(2, "Late Gift", 5)] });
    setup(buildValidDraft({ speciesId: 21, size: "MEDIUM" }), [], catalog, 3);
    expect(screen.getByText("Hill Dwarf")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Change" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Changeling/ })).not.toBeInTheDocument();
    expect(screen.getByText(/Darkvision/)).toBeInTheDocument();
    expect(screen.queryByText(/Late Gift/)).not.toBeInTheDocument();
    expect(screen.queryByLabelText("Size")).not.toBeInTheDocument();
  });

  it("shows a size select for a multi-size species and reports the choice", () => {
    const { onChange } = setup(buildValidDraft({ speciesId: 22, size: null }));
    const select = screen.getByLabelText("Size");
    expect(screen.getByRole("option", { name: "Small" })).toBeInTheDocument();
    expect(screen.getByRole("option", { name: "Medium" })).toBeInTheDocument();
    fireEvent.change(select, { target: { value: "SMALL" } });
    expect(onChange).toHaveBeenCalledWith({ size: "SMALL" });
  });

  it("Change clears the species and size", () => {
    const { onChange } = setup(buildValidDraft({ speciesId: 21, size: "MEDIUM" }));
    fireEvent.click(screen.getByRole("button", { name: "Change" }));
    expect(onChange).toHaveBeenCalledWith({ speciesId: null, size: null });
  });

  it("shows the species and size errors", () => {
    setup(buildValidDraft({ speciesId: 22, size: null }), [
      { tab: "SPECIES", field: "size", message: "Choose a size." },
    ]);
    expect(screen.getByText("Choose a size.")).toBeInTheDocument();
    expect(screen.getByLabelText("Size")).toHaveAttribute("aria-invalid", "true");
  });

  it("shows the species error on the list", () => {
    setup(emptyDraft(), [{ tab: "SPECIES", field: "speciesId", message: "Choose a species." }]);
    expect(screen.getByText("Choose a species.")).toBeInTheDocument();
  });

  it("renders the tool choice picker and passes a click to the pick context", () => {
    const { onPicks } = setup(buildValidDraft());
    expect(screen.getByRole("group", { name: "Tool Proficiency" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("radio", { name: /Smith/i }));
    expect(onPicks).toHaveBeenCalledWith([buildPick(FEATURES.toolChoice, { values: ["SMITHS_TOOLS"] })]);
  });

  it("renders the Variant Human score choice as checkboxes", () => {
    const { onPicks } = setup(
      buildValidDraft({ speciesId: VARIANT_HUMAN, size: "MEDIUM" }), [], buildPickCatalog(),
    );
    const group = screen.getByRole("group", { name: "Ability Score Increase" });
    expect(within(group).getAllByRole("checkbox")).toHaveLength(6);
    fireEvent.click(screen.getByRole("checkbox", { name: "Strength" }));
    expect(onPicks).toHaveBeenCalledWith([buildPick(FEATURES.variantScores, { abilities: ["STR"] })]);
  });

  it("renders the Variant Human feat choice as the feat picker and passes a Take to the feat context", () => {
    const { onFeats, onPicks } = setup(
      buildValidDraft({ speciesId: VARIANT_HUMAN, size: "MEDIUM" }), [], buildFeatCatalog(),
    );
    expect(screen.getByRole("group", { name: "Feat" })).toBeInTheDocument();
    fireEvent.click(within(screen.getByText("Alert", { selector: "span" }).closest("li")!).getByRole("button", { name: "Take" }));
    expect(onFeats).toHaveBeenCalledWith([buildFeatDraft(FEATS.alert, FEAT_PARTS.variantFeat)]);
    expect(onPicks).not.toHaveBeenCalled();
  });
});
