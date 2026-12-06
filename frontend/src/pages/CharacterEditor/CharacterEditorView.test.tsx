import { describe, it, expect, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { MemoryRouter, Route, Routes, useLocation } from "react-router-dom";
import CharacterEditorView from "./CharacterEditorView";
import * as service from "@/services/characterSheetService";
import { loadAuthData } from "@/utils/storage";
import {
  BACKGROUNDS, buildBackgroundCatalog, buildCastingCatalog, buildCatalog, buildCatalogSpell, buildEditorData, buildFeatCatalog, buildImportedEditorData, buildPick, buildPickCatalog,
  buildSpellCatalog, buildSpellPick, buildSpells, FEAT_PARTS, FEATS, FEATURES, HIGH_ELF, PDF_FEATS, SKILLS,
  SPELL_CHOICES, SPELLS, VARIANT_HUMAN,
} from "@/test/characterEditorFixtures";
import type { CharacterEditorData, EditorFeat, PickDraft } from "@/types/CharacterEditorTypes";
import { buildCharacterDTO } from "@/test/characterSheetFixtures";
import { makeSpell } from "@/test/spellFixtures";

vi.mock("@/services/characterSheetService", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/services/characterSheetService")>();
  return {
    ...actual,
    getCharacterCatalog: vi.fn(),
    createCharacter: vi.fn(),
    getCharacterForEdit: vi.fn(),
    updateCharacter: vi.fn(),
    deleteImportAdjustment: vi.fn(),
    getProficiencyLabels: vi.fn(),
    getCatalogSpells: vi.fn(),
    getCatalogSpell: vi.fn(),
  };
});
vi.mock("@/utils/storage");

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location">{location.pathname}</div>;
}

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/charactersheet/:campaignId/:isOwner" element={<div>Selector</div>} />
        <Route path="/charactersheet/:campaignId/:isOwner/new" element={<><CharacterEditorView /><LocationProbe /></>} />
        <Route path="/charactersheet/:campaignId/:isOwner/:characterId" element={<><div>Sheet</div><LocationProbe /></>} />
        <Route path="/charactersheet/:campaignId/:isOwner/:characterId/edit" element={<><CharacterEditorView /><LocationProbe /></>} />
      </Routes>
    </MemoryRouter>,
  );
}

async function renderCreate() {
  renderAt("/charactersheet/7/1/new");
  await screen.findByRole("tablist");
}

async function renderEdit() {
  renderAt("/charactersheet/7/1/9/edit");
  await screen.findByRole("tablist");
}

const tab = (name: string) => screen.getByRole("tab", { name: new RegExp(`^${name}`) });
const finish = () => fireEvent.click(screen.getByRole("button", { name: "Finish" }));

beforeEach(() => {
  vi.restoreAllMocks();
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "player", jwt: "token" });
  vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCatalog());
  vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData());
});

describe("CharacterEditorView", () => {
  it("shows the six tabs in order with General active", async () => {
    await renderCreate();

    expect(screen.getAllByRole("tab").map((t) => t.textContent)).toEqual([
      "General", "Class", "Species", "Abilities", "Feats", "Background",
    ]);
    expect(tab("General")).toHaveAttribute("aria-selected", "true");
    expect(screen.getByLabelText("Name")).toBeInTheDocument();
  });

  it("switches tabs and shows the Background tab with the stored text", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildBackgroundCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({ backgroundText: "Sailor" }));
    await renderEdit();

    fireEvent.click(tab("Background"));
    expect(tab("Background")).toHaveAttribute("aria-selected", "true");
    expect(screen.getByRole("button", { name: /^Guide/ })).toBeInTheDocument();
    expect(screen.getByText(/Sailor/)).toBeInTheDocument();
  });

  it("picking a background lists its open equipment choice as unfinished", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildBackgroundCatalog());
    await renderCreate();

    fireEvent.click(tab("Background"));
    fireEvent.click(screen.getByRole("button", { name: /^Guide/ }));

    expect(screen.getByText("Unfinished choices")).toBeInTheDocument();
    expect(screen.getByText(/Guide: Tool \(0\/1\)/)).toBeInTheDocument();
    expect(screen.getByText(/Guide: Trade Skill/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole("radio", { name: "Saw" }));
    expect(screen.queryByText(/Guide: Tool \(0\/1\)/)).not.toBeInTheDocument();
  });

  it("Finish jumps to the Background tab when its background is unknown", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildBackgroundCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
      background: { backgroundId: 999, replacements: [], equipmentItemIds: [] },
    }));
    await renderEdit();

    finish();

    expect(tab("Background")).toHaveAttribute("aria-selected", "true");
    expect(screen.getByTestId("tab-error-BACKGROUND")).toBeInTheDocument();
    expect(screen.getByText("Unknown background.")).toBeInTheDocument();
    expect(service.updateCharacter).not.toHaveBeenCalled();
  });

  // The stored background is no change: its equipment list is not read (P3).
  it("Finish saves a character whose stored background stays, with the editor's empty equipment list", async () => {
    vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildBackgroundCatalog());
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
      background: { backgroundId: BACKGROUNDS.guide, replacements: [], equipmentItemIds: [] },
    }));
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    await renderEdit();

    finish();

    await waitFor(() => expect(service.updateCharacter).toHaveBeenCalled());
    expect(screen.queryByTestId("tab-error-BACKGROUND")).not.toBeInTheDocument();
  });

  it("Finish jumps to the first tab with an error and marks every failing tab", async () => {
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({ classes: [] }));
    await renderEdit();
    fireEvent.click(tab("Abilities"));

    finish();

    expect(tab("Class")).toHaveAttribute("aria-selected", "true");
    expect(screen.getByTestId("tab-error-CLASS")).toBeInTheDocument();
    expect(screen.queryByTestId("tab-error-GENERAL")).not.toBeInTheDocument();
    expect(screen.getByText("Add at least one class.")).toBeInTheDocument();
    expect(service.updateCharacter).not.toHaveBeenCalled();
  });

  it("marks failing fields with their message on every tab", async () => {
    await renderCreate();

    finish();

    expect(tab("General")).toHaveAttribute("aria-selected", "true");
    for (const t of ["GENERAL", "CLASS", "SPECIES", "ABILITIES"]) {
      expect(screen.getByTestId(`tab-error-${t}`)).toBeInTheDocument();
    }
    expect(screen.getByLabelText("Name")).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByText("Name is required.")).toBeInTheDocument();

    fireEvent.click(tab("Abilities"));
    expect(screen.getByLabelText("Strength")).toHaveAttribute("aria-invalid", "true");
    expect(screen.getAllByText("Enter a score from 1 to 20.")).toHaveLength(6);
  });

  it("clears a fixed field's error after Finish", async () => {
    await renderCreate();
    finish();

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Ivy" } });

    expect(screen.getByLabelText("Name")).not.toHaveAttribute("aria-invalid");
    expect(screen.queryByTestId("tab-error-GENERAL")).not.toBeInTheDocument();
  });

  it("saves and opens the character's sheet", async () => {
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    await renderEdit();

    finish();

    await waitFor(() => expect(screen.getByTestId("location")).toHaveTextContent(/^\/charactersheet\/7\/1\/9$/));
    expect(screen.getByText("Sheet")).toBeInTheDocument();
    expect(service.updateCharacter).toHaveBeenCalledWith(7, 9, 5, expect.objectContaining({ name: "Ivy" }));
  });

  it("saves an imported character whose unchanged score is above 20", async () => {
    const data = buildEditorData();
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(
      buildEditorData({ abilities: { ...data.abilities, STR: 24 } }),
    );
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    await renderEdit();

    finish();

    await waitFor(() => expect(screen.getByTestId("location")).toHaveTextContent(/^\/charactersheet\/7\/1\/9$/));
    expect(service.updateCharacter).toHaveBeenCalledWith(7, 9, 5,
      expect.objectContaining({ abilities: expect.objectContaining({ STR: 24 }) }));
  });

  it("shows Saving… while the save runs", async () => {
    vi.mocked(service.updateCharacter).mockReturnValue(new Promise(() => {}));
    await renderEdit();

    finish();

    expect(await screen.findByRole("button", { name: "Saving…" })).toBeDisabled();
  });

  it("shows the server's field errors the same way", async () => {
    vi.mocked(service.updateCharacter).mockRejectedValue({
      isAxiosError: true,
      response: {
        status: 400,
        data: {
          message: "The character has 1 problem(s).",
          fieldErrors: [{ tab: "GENERAL", field: "age", message: "Max 255 characters." }],
        },
      },
    });
    await renderEdit();
    fireEvent.click(tab("Abilities"));

    finish();

    expect(await screen.findByText("Max 255 characters.")).toBeInTheDocument();
    expect(tab("General")).toHaveAttribute("aria-selected", "true");
    expect(screen.getByLabelText("Age")).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByTestId("tab-error-GENERAL")).toBeInTheDocument();
  });

  it("shows the message of a failed save without field errors", async () => {
    vi.mocked(service.updateCharacter).mockRejectedValue({
      isAxiosError: true,
      response: { status: 403, data: { message: "Not allowed." } },
    });
    await renderEdit();

    finish();

    expect(await screen.findByText("Not allowed.")).toBeInTheDocument();
  });

  it("Back without changes goes to the selector in create mode", async () => {
    const confirm = vi.spyOn(window, "confirm");
    await renderCreate();

    fireEvent.click(screen.getByRole("button", { name: "Back" }));

    expect(screen.getByText("Selector")).toBeInTheDocument();
    expect(confirm).not.toHaveBeenCalled();
  });

  it("Back with unsaved changes asks first and stays when cancelled", async () => {
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    await renderEdit();
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Ivy the Bold" } });

    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(confirm).toHaveBeenCalledWith("Discard unsaved changes?");
    expect(screen.getByTestId("location")).toHaveTextContent("/charactersheet/7/1/9/edit");

    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(screen.getByTestId("location")).toHaveTextContent(/^\/charactersheet\/7\/1\/9$/);
  });

  it("guards reload and close while dirty", async () => {
    await renderCreate();
    const clean = new Event("beforeunload", { cancelable: true });
    window.dispatchEvent(clean);
    expect(clean.defaultPrevented).toBe(false);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Ivy" } });

    const dirty = new Event("beforeunload", { cancelable: true });
    window.dispatchEvent(dirty);
    expect(dirty.defaultPrevented).toBe(true);
  });

  it("asks before the layout's Ctrl+N leaves a dirty draft", async () => {
    const layoutShortcut = vi.fn();
    window.addEventListener("keydown", layoutShortcut);
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    try {
      await renderCreate();

      fireEvent.keyDown(document.body, { key: "n", ctrlKey: true });
      expect(confirm).not.toHaveBeenCalled();
      expect(layoutShortcut).toHaveBeenCalledTimes(1);

      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Ivy" } });

      const cancelled = fireEvent.keyDown(document.body, { key: "n", ctrlKey: true });
      expect(confirm).toHaveBeenCalledWith("Discard unsaved changes?");
      expect(cancelled).toBe(false);
      expect(layoutShortcut).toHaveBeenCalledTimes(1);

      fireEvent.keyDown(document.body, { key: "N", ctrlKey: true });
      expect(confirm).toHaveBeenCalledTimes(2);
      expect(layoutShortcut).toHaveBeenCalledTimes(2);

      fireEvent.keyDown(document.body, { key: "m", ctrlKey: true });
      expect(confirm).toHaveBeenCalledTimes(2);
    } finally {
      window.removeEventListener("keydown", layoutShortcut);
    }
  });

  it("lists imported adjustments and deletes one after confirmation", async () => {
    const armor = { kind: "VALUE" as const, id: 3, target: "ARMOR_CLASS", value: 11 };
    const stealth = { kind: "SKILL" as const, id: 4, target: "Stealth", value: -2 };
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({ adjustments: [armor, stealth] }));
    vi.mocked(service.deleteImportAdjustment).mockResolvedValue(buildEditorData({ adjustments: [stealth] }));
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    await renderEdit();

    expect(screen.getByText("ARMOR_CLASS +11 (imported)")).toBeInTheDocument();
    expect(screen.getByText("Stealth -2 (imported)")).toBeInTheDocument();

    const remove = screen.getByRole("button", { name: "Remove ARMOR_CLASS +11 (imported)" });
    fireEvent.click(remove);
    expect(confirm).toHaveBeenCalledTimes(1);
    expect(service.deleteImportAdjustment).not.toHaveBeenCalled();

    fireEvent.click(remove);
    await waitFor(() => expect(screen.queryByText("ARMOR_CLASS +11 (imported)")).not.toBeInTheDocument());
    expect(service.deleteImportAdjustment).toHaveBeenCalledWith(7, 9, 5, "VALUE", 3);
  });

  it("shows no adjustment list in create mode", async () => {
    await renderCreate();

    expect(screen.queryByText(/\(imported\)/)).not.toBeInTheDocument();
  });

  describe("picks", () => {
    const savedDraft = () => vi.mocked(service.updateCharacter).mock.calls[0][3];
    const rogueSkills = [SKILLS.stealth, SKILLS.perception, SKILLS.athletics, SKILLS.insight];

    function loadRogueSix() {
      vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildPickCatalog());
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 5, level: 6, subclassId: null }],
        proficientSkillIds: rogueSkills,
        picks: [buildPick(FEATURES.expertise, { skillIds: rogueSkills })],
      }));
    }

    it("loweringTheLevelTrimsPicksWithANotice", async () => {
      loadRogueSix();
      vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
      await renderEdit();
      fireEvent.click(tab("Class"));

      fireEvent.change(screen.getByLabelText("Rogue level"), { target: { value: "5" } });

      expect(screen.getByRole("status")).toHaveTextContent("Removed 2 picks from Expertise: the level allows 2.");
      finish();
      await waitFor(() => expect(service.updateCharacter).toHaveBeenCalled());
      expect(savedDraft().picks).toEqual([buildPick(FEATURES.expertise, { skillIds: rogueSkills.slice(0, 2) })]);
    });

    it("replaces the notices with the next change's", async () => {
      loadRogueSix();
      await renderEdit();
      fireEvent.click(tab("Class"));
      fireEvent.change(screen.getByLabelText("Rogue level"), { target: { value: "5" } });
      expect(screen.getByRole("status")).toBeInTheDocument();

      fireEvent.change(screen.getByLabelText("Rogue level"), { target: { value: "4" } });

      expect(screen.queryByRole("status")).not.toBeInTheDocument();
    });

    it("removingAClassDropsItsPicks", async () => {
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 1, level: 1, subclassId: null }, { classId: 3, level: 1, subclassId: null }],
        picks: [buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] })],
      }));
      vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
      await renderEdit();
      fireEvent.click(tab("Class"));

      fireEvent.click(screen.getByRole("button", { name: "Remove Fighter" }));
      finish();

      await waitFor(() => expect(service.updateCharacter).toHaveBeenCalled());
      expect(savedDraft().picks).toEqual([]);
      expect(savedDraft().classes).toEqual([{ classId: 3, level: 1, subclassId: null }]);
    });

    it("unfinishedChoicesAreListedAndJump", async () => {
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 1, level: 1, subclassId: null }],
      }));
      await renderEdit();
      expect(tab("General")).toHaveAttribute("aria-selected", "true");
      expect(screen.getByText("Unfinished choices")).toBeInTheDocument();

      fireEvent.click(screen.getByRole("button", { name: "Fighter: Fighting Style (0/1)" }));

      expect(tab("Class")).toHaveAttribute("aria-selected", "true");
    });

    it("speciesChoicesShowTheirPickerBeforeAnyClassIsChosen", async () => {
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({ classes: [], speciesId: 21 }));
      await renderEdit();
      expect(screen.getByText("Unfinished choices")).toBeInTheDocument();

      fireEvent.click(tab("Species"));

      expect(screen.getByRole("group", { name: "Tool Proficiency" })).toBeInTheDocument();
    });

    it("shows no unfinished choices when none are open", async () => {
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 3, level: 1, subclassId: null }],
        speciesId: 22,
      }));
      await renderEdit();

      expect(screen.queryByText("Unfinished choices")).not.toBeInTheDocument();
    });

    it("unfinishedChoicesDoNotBlockFinish", async () => {
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 1, level: 1, subclassId: null }],
      }));
      vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
      await renderEdit();
      expect(screen.getByText("Unfinished choices")).toBeInTheDocument();

      finish();

      await waitFor(() => expect(service.updateCharacter).toHaveBeenCalled());
      expect(await screen.findByText("Sheet")).toBeInTheDocument();
    });

    it("picksAreSentOnFinish", async () => {
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 1, level: 1, subclassId: null }],
      }));
      vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
      await renderEdit();
      fireEvent.click(tab("Class"));

      fireEvent.click(screen.getByRole("radio", { name: "Defense" }));
      finish();

      await waitFor(() => expect(service.updateCharacter).toHaveBeenCalled());
      expect(savedDraft().picks).toContainEqual(buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] }));
    });

    describe("spell picks", () => {
      function loadHighElf() {
        vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildSpellCatalog());
        vi.mocked(service.getCatalogSpells).mockResolvedValue(buildSpells());
        vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
          classes: [{ classId: 1, level: 1, subclassId: null }],
          speciesId: HIGH_ELF,
          size: "MEDIUM",
          picks: [buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] })],
        }));
        vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
      }

      it("spellPicksAreSentOnFinish", async () => {
        loadHighElf();
        await renderEdit();
        fireEvent.click(tab("Species"));

        fireEvent.click(screen.getByRole("radio", { name: "Fire Bolt" }));
        finish();

        await waitFor(() => expect(service.updateCharacter).toHaveBeenCalled());
        const picks = savedDraft().picks;
        expect(picks).toContainEqual(buildSpellPick(SPELL_CHOICES.highElfCantrip, SPELLS.fireBolt));
        // The other choice's pick is carried through.
        expect(picks).toContainEqual(buildPick(FEATURES.fightingStyle, { optionIds: [FEATURES.defense] }));
      });

      it("couldNotLoadTheListIsSaidInThePicker", async () => {
        loadHighElf();
        vi.mocked(service.getCatalogSpells).mockRejectedValue(new Error("down"));
        vi.spyOn(console, "error").mockImplementation(() => {});
        await renderEdit();
        fireEvent.click(tab("Species"));

        expect(screen.getByText("Could not load the spell list. Reload the page to pick or check spells."))
          .toBeInTheDocument();
      });
    });

    it("noLaterUpdateNoteAnywhere", async () => {
      vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildSpellCatalog());
      vi.mocked(service.getCatalogSpells).mockResolvedValue(buildSpells());
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 1, level: 4, subclassId: 11 }],
        speciesId: HIGH_ELF,
        size: "MEDIUM",
        feats: [{
          id: 81, featId: FEATS.magicInitiate, featName: "Magic Initiate", choiceFeatureId: FEAT_PARTS.variantFeat,
          picks: [], unmetPrerequisites: [],
        }],
      }));
      await renderEdit();
      for (const name of ["Class", "Species", "Abilities", "Feats", "Background"]) {
        fireEvent.click(tab(name));
        expect(screen.queryByText(/available in a later update/)).not.toBeInTheDocument();
      }
    });

    it("serverPickErrorIsShownOnThePicker", async () => {
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 1, level: 1, subclassId: null }],
      }));
      vi.mocked(service.updateCharacter).mockRejectedValue({
        isAxiosError: true,
        response: {
          status: 400,
          data: {
            message: "The character has 1 problem(s).",
            fieldErrors: [{ tab: "CLASS", field: `picks[${FEATURES.fightingStyle}]`, message: "Pick at most 1." }],
          },
        },
      });
      await renderEdit();

      finish();

      expect(await screen.findByText("Pick at most 1.")).toBeInTheDocument();
      expect(tab("Class")).toHaveAttribute("aria-selected", "true");
      expect(screen.getByTestId("tab-error-CLASS")).toBeInTheDocument();
    });

    it("importedCharacterShowsTheNotice", async () => {
      const stealth = { kind: "SKILL" as const, id: 4, target: "Stealth", value: -2 };
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(
        buildEditorData({ imported: true, adjustments: [stealth] }),
      );
      await renderEdit();

      expect(screen.getByText("Numbers from the PDF may already include this choice.")).toBeInTheDocument();
    });

    it("importedNoticeFollowsTheFlag", async () => {
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({ imported: true }));
      await renderEdit();
      expect(screen.getByText("Numbers from the PDF may already include this choice.")).toBeInTheDocument();
    });

    it("abilitiesTabShowsTheSpeciesIncrease", async () => {
      vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildPickCatalog());
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData());
      await renderEdit();
      fireEvent.click(tab("Abilities"));

      fireEvent.change(screen.getByLabelText("Constitution"), { target: { value: "14" } });

      expect(screen.getByText("Hill Dwarf +2")).toBeInTheDocument();
      expect(screen.getByTestId("modifier-CON")).toHaveTextContent("16 (+3)");
    });

    it("asiPickShowsUpInTheAbilitiesTab", async () => {
      vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildPickCatalog());
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 1, level: 4, subclassId: null }],
        speciesId: null,
        picks: [
          buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiScores] }),
          buildPick(FEATURES.asiScoresChoice, { abilities: ["STR", "DEX"] }),
        ],
      }));
      await renderEdit();
      fireEvent.click(tab("Abilities"));

      expect(screen.getByText("Fighter level 4 +1", { selector: "[data-testid=parts-STR] li" })).toBeInTheDocument();
      expect(screen.getByTestId("modifier-STR")).toHaveTextContent("11 (+0)");
      expect(screen.getByTestId("modifier-DEX")).toHaveTextContent("13 (+1)");
    });

    it("nativeCharacterDoesNot", async () => {
      await renderEdit();

      expect(screen.queryByText("Numbers from the PDF may already include this choice.")).not.toBeInTheDocument();
    });

    it("loadNoticesAreShown", async () => {
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 1, level: 2, subclassId: null }],
        picks: [buildPick(FEATURES.maneuvers, { optionIds: [FEATURES.parry] })],
      }));
      await renderEdit();

      expect(screen.getByRole("status")).toHaveTextContent(
        "Removed the picks of Maneuvers: the choice is no longer available.",
      );
    });
  });

  describe("feats", () => {
    const savedDraft = () => vi.mocked(service.updateCharacter).mock.calls[0][3];
    const ASI_FEAT_PICKED = [buildPick(FEATURES.abilityScoreImprovement, { optionIds: [FEATURES.asiFeat] })];
    const status = () => screen.getAllByRole("status").map((s) => s.textContent);

    // A stored row of a native character.
    function storedRow(featId: number, featName: string, choiceFeatureId: number | null, picks: PickDraft[] = []): EditorFeat {
      return { id: 81, featId, featName, choiceFeatureId, picks, unmetPrerequisites: [] };
    }

    // A Variant Human Fighter 4 (Champion).
    function loadVariantHuman(overrides: Partial<CharacterEditorData> = {}) {
      vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildFeatCatalog());
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 1, level: 4, subclassId: 11 }],
        speciesId: VARIANT_HUMAN,
        size: "MEDIUM",
        ...overrides,
      }));
    }

    it("showsTheEmptyFeatsTab", async () => {
      await renderCreate();

      fireEvent.click(tab("Feats"));
      expect(
        screen.getByText("No feats yet. Take one at an Ability Score Improvement or a species feat choice."),
      ).toBeInTheDocument();
    });

    it("takingAFeatShowsItInTheFeatsTab", async () => {
      loadVariantHuman();
      await renderEdit();
      fireEvent.click(tab("Species"));
      const choice = screen.getByRole("group", { name: "Feat" });

      const alert = within(choice).getByText("Alert", { selector: "span" }).closest("li") as HTMLElement;
      fireEvent.click(within(alert).getByRole("button", { name: "Take" }));
      fireEvent.click(screen.getByRole("button", { name: "Open Feats tab" }));

      expect(tab("Feats")).toHaveAttribute("aria-selected", "true");
      expect(within(screen.getByRole("region", { name: "Alert" })).getByText("Variant Human")).toBeInTheDocument();
    });

    it("loweringTheLevelRemovesTheFeatWithANotice", async () => {
      vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildFeatCatalog());
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 1, level: 4, subclassId: 11 }],
        picks: ASI_FEAT_PICKED,
        feats: [storedRow(FEATS.alert, "Alert", FEATURES.asiFeatChoice)],
      }));
      vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
      await renderEdit();
      fireEvent.click(tab("Class"));

      fireEvent.change(screen.getByLabelText("Fighter level"), { target: { value: "3" } });

      expect(status()).toContain("Removed Alert: its choice is no longer available.");
      fireEvent.click(tab("Feats"));
      expect(screen.queryByRole("region", { name: "Alert" })).not.toBeInTheDocument();
      finish();
      await waitFor(() => expect(service.updateCharacter).toHaveBeenCalled());
      expect(savedDraft().feats).toEqual([]);
    });

    it("loweringTheLevelDetachesAPdfFeat", async () => {
      const data = buildImportedEditorData();
      vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildFeatCatalog());
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildImportedEditorData({
        picks: ASI_FEAT_PICKED,
        feats: [{ ...data.feats[0], choiceFeatureId: FEATURES.asiFeatChoice }, data.feats[1]],
      }));
      vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
      await renderEdit();
      fireEvent.click(tab("Class"));

      fireEvent.change(screen.getByLabelText("Fighter level"), { target: { value: "3" } });

      expect(status()).toContain("Alert is no longer attached to a choice.");
      fireEvent.click(tab("Feats"));
      expect(within(screen.getByRole("region", { name: "Alert" })).getByText("from the PDF, not attached"))
        .toBeInTheDocument();
      finish();
      await waitFor(() => expect(service.updateCharacter).toHaveBeenCalled());
      expect(savedDraft().feats).toEqual([
        { id: PDF_FEATS.alert, featId: FEATS.alert, choiceFeatureId: null, picks: [] },
        { id: PDF_FEATS.unlinked, featId: null, choiceFeatureId: null, picks: [] },
      ]);
    });

    it("unfinishedListsTheEmptyFeatChoiceAndTheFeatsPick", async () => {
      loadVariantHuman({
        picks: ASI_FEAT_PICKED,
        feats: [storedRow(FEATS.resilient, "Resilient", FEAT_PARTS.variantFeat)],
      });
      await renderEdit();

      fireEvent.click(screen.getByRole("button", { name: "Resilient: Ability Score Increase (0/1)" }));
      expect(tab("Feats")).toHaveAttribute("aria-selected", "true");

      fireEvent.click(screen.getByRole("button", { name: "Fighter: Ability Score Improvement — Feat (0/1)" }));
      expect(tab("Class")).toHaveAttribute("aria-selected", "true");
    });

    it("featsAreSentOnFinish", async () => {
      loadVariantHuman({ feats: [storedRow(FEATS.resilient, "Resilient", FEAT_PARTS.variantFeat)] });
      vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
      await renderEdit();
      fireEvent.click(tab("Feats"));

      fireEvent.click(within(screen.getByRole("region", { name: "Resilient" })).getByRole("radio", { name: "Constitution" }));
      finish();

      await waitFor(() => expect(service.updateCharacter).toHaveBeenCalled());
      expect(savedDraft().feats).toEqual([{
        id: 81, featId: FEATS.resilient, choiceFeatureId: FEAT_PARTS.variantFeat,
        picks: [buildPick(FEAT_PARTS.resilientScore, { abilities: ["CON"] })],
      }]);
    });

    it("serverFeatErrorMarksTheFeatsTab", async () => {
      loadVariantHuman({ feats: [storedRow(FEATS.resilient, "Resilient", FEAT_PARTS.variantFeat)] });
      vi.mocked(service.updateCharacter).mockRejectedValue({
        isAxiosError: true,
        response: {
          status: 400,
          data: {
            message: "The character has 1 problem(s).",
            fieldErrors: [{ tab: "FEATS", field: "feats[0]", message: "You don't meet this feat's prerequisites." }],
          },
        },
      });
      await renderEdit();

      finish();

      expect(await screen.findByText("You don't meet this feat's prerequisites.")).toBeInTheDocument();
      expect(tab("Feats")).toHaveAttribute("aria-selected", "true");
      expect(screen.getByTestId("tab-error-FEATS")).toBeInTheDocument();
    });

    it("clientFeatErrorJumpsToTheFeatsTab", async () => {
      // A native character's feat outside any choice.
      loadVariantHuman({ feats: [storedRow(FEATS.alert, "Alert", null)] });
      await renderEdit();
      fireEvent.click(tab("Abilities"));

      finish();

      expect(tab("Feats")).toHaveAttribute("aria-selected", "true");
      expect(screen.getByTestId("tab-error-FEATS")).toBeInTheDocument();
      expect(within(screen.getByRole("region", { name: "Alert" })).getByText("Attach this feat to a choice."))
        .toBeInTheDocument();
      expect(service.updateCharacter).not.toHaveBeenCalled();
    });

    it("resilientRaisesTheScoreInTheAbilitiesTab", async () => {
      loadVariantHuman({
        feats: [storedRow(FEATS.resilient, "Resilient", FEAT_PARTS.variantFeat,
          [buildPick(FEAT_PARTS.resilientScore, { abilities: ["CON"] })])],
      });
      await renderEdit();
      fireEvent.click(tab("Abilities"));

      expect(screen.getByText("Resilient +1", { selector: "[data-testid=parts-CON] li" })).toBeInTheDocument();
      expect(screen.getByTestId("modifier-CON")).toHaveTextContent("15 (+2)");
    });
  });

  describe("spells", () => {
    const savedDraft = () => vi.mocked(service.updateCharacter).mock.calls[0][3];

    // A Wizard 3 (Evoker); the Wizard of buildCastingCatalog() chooses 3
    // cantrips and, with Int 8, 2 spells.
    function loadWizard(overrides: Partial<CharacterEditorData> = {}) {
      vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCastingCatalog());
      vi.mocked(service.getCatalogSpells).mockResolvedValue(buildSpells());
      vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({
        classes: [{ classId: 2, level: 3, subclassId: 12, spellIds: [] }],
        ...overrides,
      }));
    }

    it("spellsTabAppearsWhenACasterIsAdded", async () => {
      vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCastingCatalog());
      await renderEdit();
      expect(screen.queryByRole("tab", { name: /^Spells/ })).not.toBeInTheDocument();
      fireEvent.click(tab("Class"));

      fireEvent.click(screen.getByRole("button", { name: "Add new Class" }));
      fireEvent.click(screen.getByRole("button", { name: "Wizard" }));
      fireEvent.click(screen.getByRole("button", { name: "Add class" }));

      expect(tab("Spells")).toBeInTheDocument();
      expect(tab("Feats").nextElementSibling).toBe(tab("Spells"));
    });

    it("leavingTheLastCasterReturnsToAnotherTab", async () => {
      // Pins the fallback when the Spells tab disappears while it is active:
      // the server names a Spells error although the editor sees no entry that
      // chooses spells, so the tab jump lands on a tab that is not there and
      // the Class tab opens. The error text is listed under the save message.
      vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCastingCatalog());
      vi.mocked(service.updateCharacter).mockRejectedValue({
        isAxiosError: true,
        response: {
          status: 400,
          data: {
            message: "The character has 1 problem(s).",
            fieldErrors: [{ tab: "SPELLS", field: "classes[0].spells", message: "Too many cantrips: 1 of 0." }],
          },
        },
      });
      await renderEdit();

      finish();

      await waitFor(() => expect(service.updateCharacter).toHaveBeenCalled());
      await waitFor(() => expect(tab("Class")).toHaveAttribute("aria-selected", "true"));
      expect(screen.queryByRole("tab", { name: /^Spells/ })).not.toBeInTheDocument();
      expect(screen.getByText("Too many cantrips: 1 of 0.")).toBeInTheDocument();
    });

    it("unfinishedSpellChipsAreListed", async () => {
      loadWizard();
      await renderEdit();

      expect(screen.getByRole("button", { name: "Wizard: 0 of 3 cantrips" })).toBeInTheDocument();
      fireEvent.click(screen.getByRole("button", { name: "Wizard: 0 of 2 spells" }));
      expect(tab("Spells")).toHaveAttribute("aria-selected", "true");
    });

    it("addingASpellUpdatesTheChipsAndIsSentOnFinish", async () => {
      loadWizard();
      vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
      await renderEdit();
      fireEvent.click(tab("Spells"));

      fireEvent.click(screen.getByRole("button", { name: "Add Fire Bolt" }));

      expect(screen.getByText("Cantrips 1 / 3")).toBeInTheDocument();
      expect(screen.getByRole("button", { name: "Wizard: 1 of 3 cantrips" })).toBeInTheDocument();
      finish();
      await waitFor(() => expect(service.updateCharacter).toHaveBeenCalled());
      expect(savedDraft().classes[0].spellIds).toEqual([SPELLS.fireBolt]);
    });

    it("typingAScoreNeverRemovesChosenSpells", async () => {
      // A Wizard 1 with Int 16 prepares 4 spells. Typing 17 over the 16 passes
      // through "1" (1 prepared spell): nothing may be removed on the way.
      const names = ["Detect Magic", "Magic Missile", "Shield", "Sleep"];
      const data = buildEditorData();
      loadWizard({
        classes: [{ classId: 2, level: 1, subclassId: null, spellIds: [] }],
        abilities: { ...data.abilities, INT: 16 },
      });
      vi.mocked(service.getCatalogSpells).mockResolvedValue([
        ...buildSpells(),
        buildCatalogSpell({ id: 601, name: "Shield", level: 1, classIds: [2] }),
        buildCatalogSpell({ id: 602, name: "Sleep", level: 1, classIds: [2] }),
      ]);
      vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
      await renderEdit();
      fireEvent.click(tab("Spells"));
      for (const name of names) fireEvent.click(screen.getByRole("button", { name: `Add ${name}` }));
      expect(screen.getByText("Prepared 4 / 4")).toBeInTheDocument();

      fireEvent.click(tab("Abilities"));
      fireEvent.change(screen.getByLabelText("Intelligence"), { target: { value: "1" } });

      expect(screen.queryByText(/^Removed /)).not.toBeInTheDocument();
      fireEvent.click(tab("Spells"));
      // Over the number: said, and Finish is what stops it.
      expect(screen.getByText("Prepared 4 / 1")).toBeInTheDocument();
      expect(screen.getByText("Over the limit")).toBeInTheDocument();
      expect(screen.getByRole("button", { name: "Add Fire Bolt" })).not.toHaveAttribute("aria-disabled");
      finish();
      expect(screen.getByText("Too many spells: 4 of 1.")).toBeInTheDocument();
      expect(service.updateCharacter).not.toHaveBeenCalled();

      fireEvent.click(tab("Abilities"));
      fireEvent.change(screen.getByLabelText("Intelligence"), { target: { value: "17" } });

      expect(screen.queryByText(/^Removed /)).not.toBeInTheDocument();
      fireEvent.click(tab("Spells"));
      expect(screen.getByText("Prepared 4 / 4")).toBeInTheDocument();
      for (const name of names) expect(screen.getByRole("button", { name: `Remove ${name}` })).toBeInTheDocument();
      finish();
      await waitFor(() => expect(service.updateCharacter).toHaveBeenCalled());
      expect(savedDraft().classes[0].spellIds).toEqual([SPELLS.detectMagic, SPELLS.magicMissile, 601, 602]);
    });

    it("expandingASpellAsksForItWithTheUser", async () => {
      loadWizard();
      vi.mocked(service.getCatalogSpell).mockResolvedValue(makeSpell({ id: SPELLS.fireBolt, name: "Fire Bolt" }));
      await renderEdit();
      fireEvent.click(tab("Spells"));

      fireEvent.click(screen.getByRole("button", { name: "Fire Bolt" }));

      expect(await screen.findByText("1 Action")).toBeInTheDocument();
      expect(service.getCatalogSpell).toHaveBeenCalledWith(7, 5, SPELLS.fireBolt);
    });

    it("serverSpellErrorIsShownAtTheRow", async () => {
      loadWizard({ classes: [{ classId: 2, level: 3, subclassId: 12, spellIds: [SPELLS.fireBolt] }] });
      vi.mocked(service.updateCharacter).mockRejectedValue({
        isAxiosError: true,
        response: {
          status: 400,
          data: {
            message: "The character has 1 problem(s).",
            fieldErrors: [{ tab: "SPELLS", field: `classes[0].spells[${SPELLS.fireBolt}]`, message: "Unknown spell." }],
          },
        },
      });
      await renderEdit();

      finish();

      expect(await screen.findByText("Unknown spell.")).toBeInTheDocument();
      expect(tab("Spells")).toHaveAttribute("aria-selected", "true");
      expect(screen.getByTestId("tab-error-SPELLS")).toBeInTheDocument();
    });
  });

  it("shows the load error", async () => {
    vi.mocked(service.getCharacterForEdit).mockRejectedValue(new Error("down"));
    renderAt("/charactersheet/7/1/9/edit");

    expect(await screen.findByText("Failed to load the character editor.")).toBeInTheDocument();
  });
});
