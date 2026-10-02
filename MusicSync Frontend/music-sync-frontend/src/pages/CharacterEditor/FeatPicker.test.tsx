import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import FeatPicker from "./FeatPicker";
import {
  buildFeatCatalog, buildFeatContext, buildFeatDraft, buildImportedEditorData, buildPickContext, buildValidDraft,
  FEAT_PARTS, FEATS, PDF_FEATS, VARIANT_HUMAN,
} from "@/test/characterEditorFixtures";
import type { CharacterDraft, FeatDraft } from "@/types/CharacterEditorTypes";
import type { FeatContext } from "./feats";

const CHOICE = FEAT_PARTS.variantFeat;

function setup(feats: FeatDraft[] = [], context: FeatContext = buildFeatContext(), draft: Partial<CharacterDraft> = {}) {
  const catalog = buildFeatCatalog();
  const full = buildValidDraft({ speciesId: VARIANT_HUMAN, size: "MEDIUM", feats, ...draft });
  const onChange = vi.fn();
  const onOpenFeatsTab = vi.fn();
  const pickContext = buildPickContext(full, catalog, {
    feats: { draft: full, catalog, context, onChange, onOpenFeatsTab },
  });
  const choice = pickContext.open.find((c) => c.feature.id === CHOICE)!;
  render(<FeatPicker choice={choice} pickContext={pickContext} />);
  return { onChange, onOpenFeatsTab };
}

const namesShown = () => screen.getAllByRole("listitem").map((li) => li.querySelector("span")!.textContent ?? "");
const rowOf = (name: string) => screen.getByText(name, { selector: "span" }).closest("li") as HTMLElement;

describe("FeatPicker", () => {
  it("listsFeatsSortedByName", () => {
    setup();
    const names = namesShown();
    expect(names).toEqual([...names].sort((a, b) => a.localeCompare(b)));
    expect(names).toContain("Alert");
    expect(names).toHaveLength(10);
  });

  it("searchFilters", () => {
    setup();
    fireEvent.change(screen.getByLabelText("Search feats"), { target: { value: "ARMOR" } });
    const names = namesShown();
    expect(names).toEqual(["Medium Armor Master", "Moderately Armored"]);
  });

  it("takingAFeatAddsAnEntryOnTheChoice", () => {
    const { onChange } = setup();
    fireEvent.click(within(rowOf("Alert")).getByRole("button", { name: "Take" }));
    expect(onChange).toHaveBeenCalledWith([{ id: null, featId: FEATS.alert, choiceFeatureId: CHOICE, picks: [] }]);
  });

  it("unmetPrerequisiteIsGreyedWithTheReason", () => {
    setup();
    const row = rowOf("Grappler");
    expect(within(row).getByText("Requires STR 13+")).toBeInTheDocument();
    expect(row).toHaveClass("opacity-60");
    expect(within(row).getByRole("button", { name: "Take" })).toBeDisabled();
    expect(within(rowOf("Alert")).getByRole("button", { name: "Take" })).toBeEnabled();
  });

  it("nonRepeatableTakenElsewhereIsGreyed", () => {
    setup([buildFeatDraft(FEATS.alert, 999)]);
    const row = rowOf("Alert");
    expect(within(row).getByText("Already taken")).toBeInTheDocument();
    expect(row).toHaveClass("opacity-60");
    expect(within(row).getByRole("button", { name: "Take" })).toBeDisabled();
  });

  it("repeatableCanBeTakenAgain", () => {
    const { onChange } = setup([buildFeatDraft(FEATS.elementalAdept, 999)]);
    const row = rowOf("Elemental Adept");
    expect(within(row).queryByText("Already taken")).not.toBeInTheDocument();
    fireEvent.click(within(row).getByRole("button", { name: "Take" }));
    expect(onChange).toHaveBeenCalledWith([
      buildFeatDraft(FEATS.elementalAdept, 999),
      buildFeatDraft(FEATS.elementalAdept, CHOICE),
    ]);
  });

  it("descriptionToggleShowsTheDescription", () => {
    setup();
    const row = rowOf("Alert");
    const toggle = within(row).getByRole("button", { name: "Description" });
    expect(toggle).toHaveAttribute("aria-expanded", "false");
    fireEvent.click(toggle);
    expect(toggle).toHaveAttribute("aria-expanded", "true");
  });

  describe("imported character", () => {
    const imported = () => {
      const data = buildImportedEditorData();
      return {
        feats: data.feats.map((f) => ({ id: f.id, featId: f.featId, choiceFeatureId: f.choiceFeatureId, picks: f.picks })),
        context: buildFeatContext({ imported: true, storedFeats: data.feats }),
      };
    };

    it("importedCharacterCanAttachAPdfFeat", () => {
      const { feats, context } = imported();
      const { onChange } = setup(feats, context);
      expect(screen.getByText("Feats from the PDF")).toBeInTheDocument();
      // Only the linked entry is offered; "Lucky (PDF)" has no catalogue feat.
      expect(screen.getAllByRole("button", { name: "Attach" })).toHaveLength(1);
      fireEvent.click(screen.getByRole("button", { name: "Attach" }));
      expect(onChange).toHaveBeenCalledWith([
        { id: PDF_FEATS.alert, featId: FEATS.alert, choiceFeatureId: CHOICE, picks: [] },
        feats[1],
      ]);
    });

    it("changeDetachesAStoredEntryOfAnImportedCharacter", () => {
      const { feats, context } = imported();
      const attached = [{ ...feats[0], choiceFeatureId: CHOICE }, feats[1]];
      const { onChange } = setup(attached, context);
      fireEvent.click(screen.getByRole("button", { name: "Change" }));
      expect(onChange).toHaveBeenCalledWith([{ ...feats[0], choiceFeatureId: null }, feats[1]]);
    });
  });

  it("nativeCharacterHasNoPdfGroup", () => {
    setup();
    expect(screen.queryByText("Feats from the PDF")).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Attach" })).not.toBeInTheDocument();
  });

  it("chosenFeatShowsNameChangeAndLink", () => {
    const { onOpenFeatsTab } = setup([buildFeatDraft(FEATS.alert, CHOICE)]);
    expect(screen.getByText("Alert")).toBeInTheDocument();
    expect(screen.getByText("Its choices are in the Feats tab.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Change" })).toBeInTheDocument();
    expect(screen.queryByLabelText("Search feats")).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Open Feats tab" }));
    expect(onOpenFeatsTab).toHaveBeenCalledTimes(1);
  });

  it("changeRemovesANewEntry", () => {
    const other = buildFeatDraft(FEATS.skilled, 999);
    const { onChange } = setup([other, buildFeatDraft(FEATS.alert, CHOICE)]);
    fireEvent.click(screen.getByRole("button", { name: "Change" }));
    expect(onChange).toHaveBeenCalledWith([other]);
  });
});
