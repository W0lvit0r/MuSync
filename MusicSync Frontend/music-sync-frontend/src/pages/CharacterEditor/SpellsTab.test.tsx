import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import SpellsTab from "./SpellsTab";
import type { SpellDetails } from "@/hooks/useSpellDetail";
import {
  buildSpellBlock, buildSpells, buildValidDraft, SPELL_CLASSES, SPELLS,
} from "@/test/characterEditorFixtures";
import type { CatalogSpell, CharacterDraft, DraftFieldError } from "@/types/CharacterEditorTypes";
import type { SpellBlock } from "./classSpells";

const NO_DETAILS: SpellDetails = { detail: () => undefined, load: () => {} };

const DRAFT = buildValidDraft({
  classes: [
    { classId: SPELL_CLASSES.wizard, level: 3, subclassId: null, spellIds: [SPELLS.magicMissile] },
    { classId: SPELL_CLASSES.cleric, level: 5, subclassId: null },
  ],
});

const CLERIC_BLOCK = buildSpellBlock({
  index: 1, classId: SPELL_CLASSES.cleric, className: "Cleric", listClassId: SPELL_CLASSES.cleric,
  listClassName: "Cleric", maxCantrips: 4, maxSpells: 4, maxSpellLevel: 3, chosen: [],
});

function setup(options: {
  draft?: CharacterDraft;
  blocks?: SpellBlock[];
  spells?: CatalogSpell[] | null;
  errors?: DraftFieldError[];
} = {}) {
  const onChange = vi.fn();
  render(
    <SpellsTab
      draft={options.draft ?? DRAFT}
      blocks={options.blocks ?? [buildSpellBlock({ chosen: [SPELLS.magicMissile] }), CLERIC_BLOCK]}
      spells={options.spells === undefined ? buildSpells() : options.spells}
      chosenElsewhere={{}}
      errors={options.errors ?? []}
      details={NO_DETAILS}
      onChange={onChange}
    />,
  );
  return { onChange };
}

describe("SpellsTab", () => {
  it("oneBlockPerCastingEntry", () => {
    setup();

    expect(screen.getByRole("region", { name: "Wizard spells" })).toBeInTheDocument();
    expect(screen.getByRole("region", { name: "Cleric spells" })).toBeInTheDocument();
    expect(screen.getAllByTestId("spell-block-header")).toHaveLength(2);
  });

  it("twoEntriesOfOneClassEachGetTheirBlock", () => {
    // An imported character can carry a class twice until the player removes one.
    const error = vi.spyOn(console, "error").mockImplementation(() => {});
    const twice = buildValidDraft({
      classes: [
        { classId: SPELL_CLASSES.wizard, level: 3, subclassId: null, spellIds: [SPELLS.magicMissile] },
        { classId: SPELL_CLASSES.wizard, level: 2, subclassId: null, spellIds: [] },
      ],
    });
    const { onChange } = setup({
      draft: twice,
      blocks: [buildSpellBlock({ chosen: [SPELLS.magicMissile] }), buildSpellBlock({ index: 1 })],
    });

    const blocks = screen.getAllByRole("region", { name: "Wizard spells" });
    expect(blocks).toHaveLength(2);
    // React reports two children with one key here.
    expect(error).not.toHaveBeenCalled();
    fireEvent.click(within(blocks[1]).getByRole("button", { name: "Add Fire Bolt" }));
    expect(onChange).toHaveBeenCalledWith([
      twice.classes[0],
      { classId: SPELL_CLASSES.wizard, level: 2, subclassId: null, spellIds: [SPELLS.fireBolt] },
    ]);
    error.mockRestore();
  });

  it("reports the class entries with the block's list changed, the others untouched", () => {
    const { onChange } = setup();

    const cleric = screen.getByRole("region", { name: "Cleric spells" });
    fireEvent.click(within(cleric).getByRole("button", { name: "Add Guidance" }));

    expect(onChange).toHaveBeenCalledWith([
      DRAFT.classes[0],
      { classId: SPELL_CLASSES.cleric, level: 5, subclassId: null, spellIds: [SPELLS.guidance] },
    ]);
  });

  it("reports a removal at the block's own index", () => {
    const { onChange } = setup();

    fireEvent.click(screen.getByRole("button", { name: "Remove Magic Missile" }));

    expect(onChange).toHaveBeenCalledWith([
      { classId: SPELL_CLASSES.wizard, level: 3, subclassId: null, spellIds: [] },
      DRAFT.classes[1],
    ]);
  });

  it("couldNotLoadTheSpellList", () => {
    const { onChange } = setup({
      spells: null,
      blocks: [buildSpellBlock({ stored: [SPELLS.fireBolt], chosen: [SPELLS.fireBolt, SPELLS.magicMissile] })],
    });

    expect(screen.getByText("Could not load the spell list. Reload the page to choose spells.")).toBeInTheDocument();
    expect(screen.getByText("Spell #501")).toBeInTheDocument();
    expect(screen.getByText("Spell #506")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /^Add / })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Remove Spell #501" }));
    expect(onChange).toHaveBeenCalledWith([
      { classId: SPELL_CLASSES.wizard, level: 3, subclassId: null, spellIds: [SPELLS.magicMissile] },
      DRAFT.classes[1],
    ]);
  });

  it("does not show the load failure when the list is loaded", () => {
    setup();

    expect(screen.queryByText(/Could not load the spell list/)).not.toBeInTheDocument();
  });
});
