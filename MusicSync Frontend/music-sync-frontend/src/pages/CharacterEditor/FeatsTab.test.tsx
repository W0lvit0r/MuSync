import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import FeatsTab from "./FeatsTab";
import {
  buildFeatCatalog, buildFeatContext, buildFeatDraft, buildImportedEditorData, buildPick, buildPickContext,
  buildValidDraft, FEAT_PARTS, FEATS, FEATURES, SKILLS, VARIANT_HUMAN,
} from "@/test/characterEditorFixtures";
import type {
  CharacterCatalog, CharacterDraft, DraftFieldError, EditorFeat, FeatDraft,
} from "@/types/CharacterEditorTypes";
import type { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import type { FeatContext } from "./feats";
import { LATER_UPDATE_NOTE } from "./ChoicePicker";

const LABELS: ProficiencyLabelsDTO = {
  armorProficiencies: {}, weaponProficiencies: {}, languages: {},
  toolProficiencies: { SMITHS_TOOLS: "Smith's Tools", MASONS_TOOLS: "Mason's Tools" },
};

// A Variant Human Fighter 3 (Champion) unless `draft` says otherwise.
function setup(
  feats: FeatDraft[],
  options: {
    context?: FeatContext;
    draft?: Partial<CharacterDraft>;
    catalog?: CharacterCatalog;
    errors?: DraftFieldError[];
  } = {},
) {
  const catalog = options.catalog ?? buildFeatCatalog();
  const draft = buildValidDraft({ speciesId: VARIANT_HUMAN, size: "MEDIUM", feats, ...options.draft });
  const onChange = vi.fn();
  const pickContext = buildPickContext(draft, catalog, {
    labels: LABELS,
    errors: options.errors ?? [],
    feats: {
      draft, catalog, context: options.context ?? buildFeatContext(), onChange, onOpenFeatsTab: () => {},
    },
  });
  render(<FeatsTab pickContext={pickContext} />);
  return { onChange };
}

const card = (name: string) => screen.getByRole("region", { name });

// The imported Fighter 4 of the fixtures: Alert (linked) and "Lucky (PDF)", both unattached.
function imported() {
  const data = buildImportedEditorData();
  return {
    feats: data.feats.map((f) => ({ id: f.id, featId: f.featId, choiceFeatureId: f.choiceFeatureId, picks: f.picks })),
    context: buildFeatContext({ imported: true, storedFeats: data.feats }),
    draft: { classes: data.classes },
  };
}

// The Fighter 4's ASI with its Feat option picked: the nested FEAT choice is open.
const ASI_FEAT_PICKED = [buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiFeat] })];

describe("FeatsTab", () => {
  it("emptyState", () => {
    setup([]);
    expect(
      screen.getByText("No feats yet. Take one at an Ability Score Improvement or a species feat choice."),
    ).toBeInTheDocument();
  });

  it("cardShowsNameOriginAndDescription", () => {
    const catalog = buildFeatCatalog();
    catalog.feats.find((f) => f.id === FEATS.resilient)!.description = "Choose one ability score.";
    setup([
      buildFeatDraft(FEATS.resilient, FEAT_PARTS.variantFeat),
      buildFeatDraft(FEATS.alert, FEATURES.asiFeatChoice),
    ], {
      catalog,
      draft: { classes: [{ classId: 1, level: 4, subclassId: 11 }], picks: ASI_FEAT_PICKED },
    });

    const resilient = card("Resilient");
    expect(within(resilient).getByText("Variant Human")).toBeInTheDocument();
    const toggle = within(resilient).getByRole("button", { name: "Description" });
    expect(within(resilient).queryByText("Choose one ability score.")).not.toBeInTheDocument();
    fireEvent.click(toggle);
    expect(toggle).toHaveAttribute("aria-expanded", "true");
    expect(within(resilient).getByText("Choose one ability score.")).toBeInTheDocument();

    expect(within(card("Alert")).getByText("Fighter level 4")).toBeInTheDocument();
    // In list order.
    expect(screen.getAllByRole("region").map((r) => r.getAttribute("aria-label"))).toEqual(["Resilient", "Alert"]);
  });

  it("featChoicesUseThePickBlock", () => {
    const other = buildFeatDraft(FEATS.alert, null);
    const { onChange } = setup([other, buildFeatDraft(FEATS.resilient, FEAT_PARTS.variantFeat)]);
    const group = within(card("Resilient")).getByRole("group", { name: "Ability Score Increase" });
    expect(within(group).getAllByRole("radio")).toHaveLength(6);

    fireEvent.click(within(group).getByRole("radio", { name: "Constitution" }));

    expect(onChange).toHaveBeenCalledWith([
      other,
      buildFeatDraft(FEATS.resilient, FEAT_PARTS.variantFeat, [
        buildPick(FEAT_PARTS.resilientScore, { abilities: ["CON"] }),
      ]),
    ]);
  });

  it("skilledListsSkillsAndTools", () => {
    const { onChange } = setup([buildFeatDraft(FEATS.skilled, FEAT_PARTS.variantFeat)]);
    const group = within(card("Skilled")).getByRole("group", { name: "Proficiencies" });
    const names = within(group).getAllByRole("checkbox").map((box) => box.closest("div")!.textContent);
    expect(names).toEqual([
      "Athletics", "Arcana", "History", "Insight", "Perception", "Stealth", "Mason's Tools", "Smith's Tools",
    ]);

    fireEvent.click(within(group).getByRole("checkbox", { name: "Smith's Tools" }));

    expect(onChange).toHaveBeenCalledWith([
      buildFeatDraft(FEATS.skilled, FEAT_PARTS.variantFeat, [
        buildPick(FEAT_PARTS.skilledPicks, { values: ["SMITHS_TOOLS"] }),
      ]),
    ]);
  });

  it("skilledMixesSkillAndToolPicksUpToItsCount", () => {
    setup([buildFeatDraft(FEATS.skilled, FEAT_PARTS.variantFeat, [
      buildPick(FEAT_PARTS.skilledPicks, { skillIds: [SKILLS.arcana, SKILLS.history], values: ["SMITHS_TOOLS"] }),
    ])]);
    const group = within(card("Skilled")).getByRole("group", { name: "Proficiencies" });
    expect(within(group).getByText("pick 3 (3/3)")).toBeInTheDocument();
    expect(within(group).getByRole("checkbox", { name: "Mason's Tools" })).toBeDisabled();
    expect(within(group).getByRole("checkbox", { name: "Arcana" })).toBeChecked();
  });

  // B3a: a feat's spell choices are pick blocks (their spell picker follows
  // with the picker itself); the one-ability spellcasting choice is still
  // the server's.
  it("spellChoicesArePickBlocksAndTheOneAbilityChoiceKeepsTheNote", () => {
    setup([buildFeatDraft(FEATS.magicInitiate, FEAT_PARTS.variantFeat, [
      buildPick(FEAT_PARTS.spellList, { optionIds: [FEAT_PARTS.wizardList] }),
    ])]);
    const magic = card("Magic Initiate");
    expect(within(magic).getByRole("radio", { name: "Wizard" })).toBeChecked();
    expect(within(magic).getByRole("group", { name: "Cantrips" })).toBeInTheDocument();
    expect(within(magic).getByRole("group", { name: "1st-level Spell" })).toBeInTheDocument();
    expect(within(magic).getByText("Spellcasting Ability")).toHaveTextContent(`Spellcasting Ability ${LATER_UPDATE_NOTE}`);
  });

  it("unlinkedPdfFeatCanOnlyBeRemoved", () => {
    const { feats, context, draft } = imported();
    const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
    const { onChange } = setup(feats, { context, draft: { ...draft, picks: ASI_FEAT_PICKED } });
    const lucky = card("Lucky (PDF)");
    expect(within(lucky).getByText("Not in the feat list — it can only be removed.")).toBeInTheDocument();
    expect(within(lucky).getByText("from the PDF, not attached")).toBeInTheDocument();
    expect(within(lucky).queryByRole("combobox")).not.toBeInTheDocument();
    expect(within(lucky).queryByRole("button", { name: "Description" })).not.toBeInTheDocument();
    expect(within(lucky).getAllByRole("button")).toHaveLength(1);

    fireEvent.click(within(lucky).getByRole("button", { name: "Remove" }));

    expect(confirm).toHaveBeenCalledWith("Remove Lucky (PDF)?");
    expect(onChange).toHaveBeenCalledWith([feats[0]]);
    confirm.mockRestore();
  });

  it("attachListsEmptyFeatChoices", () => {
    const { feats, context, draft } = imported();
    setup(feats, { context, draft: { ...draft, picks: ASI_FEAT_PICKED } });
    const select = within(card("Alert")).getByRole("combobox", { name: "Attach to…" });
    expect(within(select).getAllByRole("option").map((o) => o.textContent)).toEqual([
      "Attach to…", "Fighter level 4", "Variant Human",
    ]);
  });

  it("attachHidesFilledChoices", () => {
    const { feats, context, draft } = imported();
    setup([...feats, buildFeatDraft(FEATS.skilled, FEAT_PARTS.variantFeat)],
      { context, draft: { ...draft, picks: ASI_FEAT_PICKED } });
    const select = within(card("Alert")).getByRole("combobox", { name: "Attach to…" });
    expect(within(select).getAllByRole("option").map((o) => o.textContent)).toEqual([
      "Attach to…", "Fighter level 4",
    ]);
  });

  it("attachSetsTheChoice", () => {
    const { feats, context, draft } = imported();
    const { onChange } = setup(feats, { context, draft: { ...draft, picks: ASI_FEAT_PICKED } });

    fireEvent.change(within(card("Alert")).getByRole("combobox", { name: "Attach to…" }), {
      target: { value: String(FEAT_PARTS.variantFeat) },
    });

    expect(onChange).toHaveBeenCalledWith([{ ...feats[0], choiceFeatureId: FEAT_PARTS.variantFeat }, feats[1]]);
  });

  it("removeAsksForStoredFeats", () => {
    const { feats, context, draft } = imported();
    const fresh = buildFeatDraft(FEATS.skilled, FEAT_PARTS.variantFeat);
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    const { onChange } = setup([...feats, fresh], { context, draft });

    fireEvent.click(within(card("Alert")).getByRole("button", { name: "Remove" }));
    expect(confirm).toHaveBeenCalledWith("Remove Alert?");
    expect(onChange).not.toHaveBeenCalled();

    fireEvent.click(within(card("Alert")).getByRole("button", { name: "Remove" }));
    expect(onChange).toHaveBeenCalledWith([feats[1], fresh]);

    // A new feat goes without asking.
    fireEvent.click(within(card("Skilled")).getByRole("button", { name: "Remove" }));
    expect(confirm).toHaveBeenCalledTimes(2);
    expect(onChange).toHaveBeenLastCalledWith(feats);
    confirm.mockRestore();
  });

  it("prerequisiteWarningIsShownForAKeptFeat", () => {
    const row: EditorFeat = {
      id: 81, featId: FEATS.grappler, featName: "Grappler", choiceFeatureId: FEAT_PARTS.variantFeat, picks: [],
      unmetPrerequisites: [],
    };
    // STR 10: Grappler's STR 13+ is not met.
    setup([buildFeatDraft(FEATS.grappler, FEAT_PARTS.variantFeat, [], row.id)], {
      context: buildFeatContext({ storedFeats: [row] }),
    });
    const warning = within(card("Grappler")).getByText("Prerequisite not met: STR 13+");
    expect(warning).toHaveClass("text-amber-400");
  });

  it("noPrerequisiteWarningForANewFeat", () => {
    setup([buildFeatDraft(FEATS.grappler, FEAT_PARTS.variantFeat)]);
    expect(screen.queryByText(/Prerequisite not met/)).not.toBeInTheDocument();
  });

  it("pickErrorIsShownOnTheChoice", () => {
    setup([
      buildFeatDraft(FEATS.alert, null),
      buildFeatDraft(FEATS.resilient, FEAT_PARTS.variantFeat, [buildPick(FEAT_PARTS.resilientScore, { abilities: ["CON"] })]),
    ], {
      errors: [
        { tab: "FEATS", field: "feats[0]", message: "Attach this feat to a choice." },
        { tab: "FEATS", field: `feats[1].picks[${FEAT_PARTS.resilientScore}]`, message: "Not an allowed pick." },
      ],
    });
    const group = within(card("Resilient")).getByRole("group", { name: "Ability Score Increase" });
    expect(within(group).getByText("Not an allowed pick.")).toBeInTheDocument();
    expect(within(card("Alert")).getByText("Attach this feat to a choice.")).toBeInTheDocument();
    expect(within(card("Alert")).queryByText("Not an allowed pick.")).not.toBeInTheDocument();
  });

  it("theSameChoiceOnTwoFeatsKeepsItsRadiosApart", () => {
    setup([
      buildFeatDraft(FEATS.elementalAdept, FEAT_PARTS.variantFeat, [buildPick(FEAT_PARTS.damageType, { optionIds: [FEAT_PARTS.acid] })]),
      buildFeatDraft(FEATS.elementalAdept, null, [buildPick(FEAT_PARTS.damageType, { optionIds: [FEAT_PARTS.fire] })]),
    ]);
    const [first, second] = screen.getAllByRole("region");
    expect(within(first).getByRole("radio", { name: "Acid" })).toBeChecked();
    expect(within(second).getByRole("radio", { name: "Fire" })).toBeChecked();
    expect(within(first).getByRole("radio", { name: "Acid" }).getAttribute("name"))
      .not.toEqual(within(second).getByRole("radio", { name: "Acid" }).getAttribute("name"));
  });
});
