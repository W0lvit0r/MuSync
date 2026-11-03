import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import BackgroundTab from "./BackgroundTab";
import {
  BACKGROUNDS, buildBackgroundCatalog, buildChoice, buildFeature, buildGrant, buildPick, buildPickContext, buildValidDraft,
  FEATURES, ITEMS, SKILLS,
} from "@/test/characterEditorFixtures";
import type { CharacterCatalog, CharacterDraft, DraftFieldError } from "@/types/CharacterEditorTypes";
import type { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import type { DraftUpdate } from "@/hooks/useCharacterDraft";

const LABELS = {
  armorProficiencies: {},
  weaponProficiencies: {},
  toolProficiencies: { SMITHS_TOOLS: "Smith's Tools", MASONS_TOOLS: "Mason's Tools" },
  languages: { ELVISH: "Elvish", COMMON: "Common" },
} as unknown as ProficiencyLabelsDTO;

interface Options {
  errors?: DraftFieldError[];
  catalog?: CharacterCatalog;
  originalBackgroundId?: number | null;
  imported?: boolean;
  backgroundText?: string | null;
  backgroundsWithGold?: number[];
}

function chosen(id: number | null, extra: Partial<CharacterDraft> = {}, equipment: (number | null)[] = []): CharacterDraft {
  return buildValidDraft({
    background: id === null ? null : { backgroundId: id, replacements: [], equipmentItemIds: equipment },
    ...extra,
  });
}

function setup(draft: CharacterDraft, options: Options = {}) {
  const catalog = options.catalog ?? buildBackgroundCatalog();
  const errors = options.errors ?? [];
  const onChange = vi.fn();
  const onPicks = vi.fn();
  const pickContext = buildPickContext(draft, catalog, { errors, labels: LABELS, onChange: onPicks });
  render(
    <BackgroundTab
      draft={draft}
      catalog={catalog}
      errors={errors}
      originalBackgroundId={options.originalBackgroundId ?? null}
      imported={options.imported ?? false}
      backgroundText={options.backgroundText ?? null}
      backgroundsWithGold={options.backgroundsWithGold ?? []}
      pickContext={pickContext}
      onChange={onChange}
    />,
  );
  // The draft a function update makes from the one shown.
  const applied = (call = 0): CharacterDraft => {
    const change = onChange.mock.calls[call][0] as DraftUpdate;
    return typeof change === "function" ? change(draft) : { ...draft, ...change };
  };
  return { onChange, onPicks, applied };
}

describe("BackgroundTab", () => {
  it("listsBackgroundsWithAHomebrewBadge", () => {
    const catalog = buildBackgroundCatalog();
    catalog.backgrounds[1].homebrew = true;
    setup(chosen(null), { catalog });

    expect(screen.getByRole("button", { name: /^Guide/ })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /^Wanderer/ })).toBeInTheDocument();
    expect(screen.getAllByText("Homebrew")).toHaveLength(1);
  });

  it("pickingStartsWithItsFixedEquipmentAndNoReplacements", () => {
    const { applied } = setup(chosen(null));
    fireEvent.click(screen.getByRole("button", { name: /^Guide/ }));

    expect(applied().background).toEqual({
      backgroundId: BACKGROUNDS.guide, replacements: [], equipmentItemIds: [ITEMS.pouch, null],
    });
  });

  it("pickingShowsItsDetails", () => {
    const catalog = buildBackgroundCatalog();
    catalog.backgrounds[0].description = "A trail leader.";
    setup(chosen(BACKGROUNDS.guide, {}, [ITEMS.pouch, null]), { catalog, originalBackgroundId: BACKGROUNDS.guide });

    expect(screen.getByText("Guide")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Change" })).toBeInTheDocument();
    expect(screen.getByText("A trail leader.")).toBeInTheDocument();
    // The parts, through FeatureList.
    expect(screen.getByRole("button", { name: /Keen Eye/ })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Smithing/ })).toBeInTheDocument();
    expect(screen.getByText(/Pouch/)).toBeInTheDocument();
    expect(screen.getByText(/10 gp/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /^Wanderer/ })).not.toBeInTheDocument();
  });

  it("noneCanBeChosenAgain", () => {
    const { applied } = setup(chosen(BACKGROUNDS.guide, {}, [ITEMS.pouch, null]));
    fireEvent.click(screen.getByRole("button", { name: "Change" }));

    expect(applied().background).toBeNull();
  });

  it("languageChoiceIsPickedInTheTab", () => {
    const catalog = buildBackgroundCatalog();
    catalog.backgrounds[0].features.push(
      buildChoice(630, "Tongue", 1, "PROFICIENCY", { 1: 1 }, { proficiencyCategory: "LANGUAGE" }),
    );
    const { onPicks } = setup(chosen(BACKGROUNDS.guide, {}, [ITEMS.pouch, null]), { catalog });
    fireEvent.click(screen.getByRole("radio", { name: "Elvish" }));

    expect(onPicks).toHaveBeenCalledWith([buildPick(630, { values: ["ELVISH"] })]);
  });

  it("duplicateOffersAReplacement", () => {
    // The Hill Dwarf and the Guide both grant Perception.
    const { applied } = setup(chosen(BACKGROUNDS.guide, { speciesId: 21 }, [ITEMS.pouch, null]));

    expect(screen.getByText("Perception is already yours. Choose another skill.")).toBeInTheDocument();
    const select = screen.getByRole("combobox", { name: "Replace Perception with" });
    const options = within(select).getAllByRole("option").map((option) => option.textContent);
    expect(options).toContain("Athletics");
    // Held already: the duplicate itself and the Guide's own Stealth.
    expect(options).not.toContain("Perception");
    expect(options).not.toContain("Stealth");

    fireEvent.change(select, { target: { value: String(SKILLS.athletics) } });
    expect(applied().background?.replacements).toEqual([
      { replacedSkillId: SKILLS.perception, replacedTool: null, replacementSkillId: SKILLS.athletics, replacementTool: null },
    ]);
  });

  it("duplicateToolOffersAReplacement", () => {
    const draft = chosen(BACKGROUNDS.guide, {
      picks: [buildPick(FEATURES.toolChoice, { values: ["SMITHS_TOOLS"] })],
    }, [ITEMS.pouch, null]);
    const { applied } = setup(draft);

    expect(screen.getByText("Smith's Tools is already yours. Choose another tool.")).toBeInTheDocument();
    const select = screen.getByRole("combobox", { name: "Replace Smith's Tools with" });
    const options = within(select).getAllByRole("option").map((option) => option.textContent);
    expect(options).toContain("Mason's Tools");
    expect(options).not.toContain("Smith's Tools");

    fireEvent.change(select, { target: { value: "MASONS_TOOLS" } });
    expect(applied().background?.replacements).toEqual([
      { replacedSkillId: null, replacedTool: "SMITHS_TOOLS", replacementSkillId: null, replacementTool: "MASONS_TOOLS" },
    ]);
  });

  it("aReplacementIsShownAndCanBeTakenBack", () => {
    const draft = chosen(BACKGROUNDS.guide, { speciesId: 21 }, [ITEMS.pouch, null]);
    draft.background!.replacements = [
      { replacedSkillId: SKILLS.perception, replacedTool: null, replacementSkillId: SKILLS.athletics, replacementTool: null },
    ];
    const { applied } = setup(draft);

    const select = screen.getByRole("combobox", { name: "Replace Perception with" });
    expect(select).toHaveValue(String(SKILLS.athletics));
    fireEvent.change(select, { target: { value: "" } });
    expect(applied().background?.replacements).toEqual([]);
  });

  it("equipmentChoiceIsChosenOnce", () => {
    const { applied } = setup(chosen(BACKGROUNDS.guide, {}, [ITEMS.pouch, null]));

    expect(screen.getByText(
      "Choose now: this can't be changed after Finish. Left open, nothing is added.",
    )).toBeInTheDocument();
    // A fixed row is information, a choice row is a radio per item.
    expect(screen.queryByRole("radio", { name: /Pouch/ })).not.toBeInTheDocument();
    expect(screen.getByText(/Pouch/)).toBeInTheDocument();
    expect(screen.getByRole("radio", { name: "Hammer" })).not.toBeChecked();

    fireEvent.click(screen.getByRole("radio", { name: "Saw" }));
    expect(applied().background?.equipmentItemIds).toEqual([ITEMS.pouch, ITEMS.saw]);
  });

  it("anUnchangedBackgroundShowsItsEquipmentAsInformationOnly", () => {
    setup(chosen(BACKGROUNDS.guide, {}, [ITEMS.pouch, null]), { originalBackgroundId: BACKGROUNDS.guide });

    // (The Guide's own skill choice has radios of its own.)
    expect(screen.queryByRole("radio", { name: /Hammer|Saw/ })).not.toBeInTheDocument();
    expect(screen.queryByText(/Choose now/)).not.toBeInTheDocument();
    expect(screen.getByText(/Hammer or Saw/)).toBeInTheDocument();
  });

  it("switchWarns", () => {
    setup(chosen(BACKGROUNDS.wanderer), { originalBackgroundId: BACKGROUNDS.guide });

    expect(screen.getByText("What is left of Guide's items will be removed. Coins stay.")).toBeInTheDocument();
  });

  it("switchingBackSaysNoGoldIsAdded", () => {
    setup(chosen(BACKGROUNDS.guide, {}, [ITEMS.pouch, null]), {
      originalBackgroundId: BACKGROUNDS.wanderer, backgroundsWithGold: [BACKGROUNDS.guide, BACKGROUNDS.wanderer],
    });

    expect(screen.getByText("Gold: 10 gp (already received once; not added again)")).toBeInTheDocument();
  });

  it("aFirstPickShowsTheGoldPlainly", () => {
    setup(chosen(BACKGROUNDS.guide, {}, [ITEMS.pouch, null]), {
      originalBackgroundId: BACKGROUNDS.wanderer, backgroundsWithGold: [BACKGROUNDS.wanderer],
    });

    expect(screen.getByText("Gold: 10 gp")).toBeInTheDocument();
  });

  it("switchWarnsAlsoWhenTheBackgroundIsCleared", () => {
    setup(chosen(null), { originalBackgroundId: BACKGROUNDS.guide });

    expect(screen.getByText("What is left of Guide's items will be removed. Coins stay.")).toBeInTheDocument();
  });

  it("noSwitchWarningWithoutAChangeOrItems", () => {
    setup(chosen(BACKGROUNDS.guide, {}, [ITEMS.pouch, null]), { originalBackgroundId: BACKGROUNDS.guide });
    expect(screen.queryByText(/will be removed/)).not.toBeInTheDocument();
  });

  // The catalogue's equipment list may have changed since the items were granted.
  it("switchWarnsEvenWhenTheOldBackgroundsListIsNowEmpty", () => {
    setup(chosen(BACKGROUNDS.guide, {}, [ITEMS.pouch, null]), { originalBackgroundId: BACKGROUNDS.wanderer });

    expect(screen.getByText("What is left of Wanderer's items will be removed. Coins stay.")).toBeInTheDocument();
  });

  it("twoReplacementsNeverOfferEachOthersChoice", () => {
    // Perception from the Hill Dwarf and Stealth from a class grant are both duplicates.
    const catalog = buildBackgroundCatalog();
    catalog.classes[0].features.push(buildFeature({
      id: 700, name: "Class grant", passives: [buildGrant(7, "SKILL", SKILLS.stealth)],
    }));
    const draft = chosen(BACKGROUNDS.guide, { speciesId: 21 }, [ITEMS.pouch, null]);
    draft.background!.replacements = [
      { replacedSkillId: SKILLS.perception, replacedTool: null, replacementSkillId: SKILLS.athletics, replacementTool: null },
      { replacedSkillId: SKILLS.stealth, replacedTool: null, replacementSkillId: SKILLS.history, replacementTool: null },
    ];
    setup(draft, { catalog });

    const first = within(screen.getByRole("combobox", { name: "Replace Perception with" }))
      .getAllByRole("option").map((option) => option.textContent);
    const second = within(screen.getByRole("combobox", { name: "Replace Stealth with" }))
      .getAllByRole("option").map((option) => option.textContent);
    expect(first).toContain("Athletics");
    expect(first).not.toContain("History");
    expect(second).toContain("History");
    expect(second).not.toContain("Athletics");
  });

  it("importedSaysNoItems", () => {
    setup(chosen(BACKGROUNDS.guide, {}, [ITEMS.pouch, null]), { imported: true, originalBackgroundId: BACKGROUNDS.wanderer });

    expect(screen.getByText("Imported character: the items and gold of a background are not added.")).toBeInTheDocument();
    expect(screen.queryByRole("radio", { name: /Hammer|Saw/ })).not.toBeInTheDocument();
    expect(screen.queryByText(/will be removed/)).not.toBeInTheDocument();
  });

  it("pdfTextIsShownWhileNothingIsLinked", () => {
    setup(chosen(null), { backgroundText: "Sailor" });

    expect(screen.getByText(/Sailor/)).toBeInTheDocument();
    // Still pickable.
    expect(screen.getByRole("button", { name: /^Guide/ })).toBeInTheDocument();
  });

  it("noPdfTextOnceABackgroundIsPicked", () => {
    setup(chosen(BACKGROUNDS.guide, {}, [ITEMS.pouch, null]), { backgroundText: "Sailor" });

    expect(screen.queryByText(/Sailor/)).not.toBeInTheDocument();
  });

  it("errorsAppearAtTheirFields", () => {
    const draft = chosen(BACKGROUNDS.guide, { speciesId: 21 }, [ITEMS.pouch, null]);
    draft.background!.replacements = [
      { replacedSkillId: SKILLS.perception, replacedTool: null, replacementSkillId: SKILLS.athletics, replacementTool: null },
    ];
    setup(draft, {
      errors: [
        { tab: "BACKGROUND", field: "background.backgroundId", message: "Unknown background." },
        { tab: "BACKGROUND", field: "background.replacements[0]", message: "You already have this proficiency." },
        { tab: "BACKGROUND", field: "background.equipment[1]", message: "Not an allowed item." },
      ],
    });

    expect(screen.getByText("Unknown background.")).toBeInTheDocument();
    expect(screen.getByText("You already have this proficiency.")).toBeInTheDocument();
    expect(screen.getByText("Not an allowed item.")).toBeInTheDocument();
  });

  it("aBackgroundTheCatalogueDoesNotKnowCanBeChanged", () => {
    const { applied } = setup(chosen(999), {
      errors: [{ tab: "BACKGROUND", field: "background.backgroundId", message: "Unknown background." }],
    });

    expect(screen.getByText("Unknown background.")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Change" }));
    expect(applied().background).toBeNull();
  });
});
