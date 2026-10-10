import { beforeEach, describe, it, expect, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import ClassSpellBlock from "./ClassSpellBlock";
import type { SpellBlock } from "./classSpells";
import { useSpellDetail, type SpellDetails } from "@/hooks/useSpellDetail";
import * as service from "@/services/characterSheetService";
import {
  buildCatalogSpell, buildSpellBlock, buildSpells, SPELL_CLASSES, SPELLS,
} from "@/test/characterEditorFixtures";
import { makeSpell } from "@/test/spellFixtures";
import { spellsById } from "./spells";
import type { CatalogSpell, DraftFieldError } from "@/types/CharacterEditorTypes";

vi.mock("@/services/characterSheetService");

const NO_DETAILS: SpellDetails = { detail: () => undefined, load: () => {} };

function Harness(props: Omit<Parameters<typeof ClassSpellBlock>[0], "details">) {
  const details = useSpellDetail(7, 5);
  return <ClassSpellBlock {...props} details={details} />;
}

function setup(options: {
  block?: Partial<SpellBlock>;
  blocks?: SpellBlock[];
  spells?: CatalogSpell[] | null;
  errors?: DraftFieldError[];
  details?: SpellDetails;
  chosenElsewhere?: Record<number, string>;
  real?: boolean;
} = {}) {
  const block = buildSpellBlock(options.block);
  const onChange = vi.fn();
  const spells = options.spells === undefined ? buildSpells() : options.spells;
  const props = {
    block,
    blocks: options.blocks ?? [block],
    spells,
    spellMap: spellsById(spells),
    chosenElsewhere: options.chosenElsewhere ?? {},
    level: 3,
    errors: options.errors ?? [],
    onChange,
  };
  if (options.real) render(<Harness {...props} />);
  else render(<ClassSpellBlock {...props} details={options.details ?? NO_DETAILS} />);
  return { onChange };
}

const chosen = () => screen.getByRole("region", { name: "Chosen spells" });
const available = () => screen.getByRole("region", { name: "Available spells" });
const addNames = () => within(available()).getAllByRole("button", { name: /^Add / }).map((b) => b.getAttribute("aria-label"));

beforeEach(() => {
  vi.resetAllMocks();
});

describe("ClassSpellBlock", () => {
  describe("header", () => {
    it("headerShowsCountersAndFormula", () => {
      setup({ block: { chosen: [SPELLS.fireBolt, SPELLS.guidance, SPELLS.detectMagic, SPELLS.magicMissile] } });

      const header = screen.getByTestId("spell-block-header");
      expect(within(header).getByText("Wizard 3")).toBeInTheDocument();
      expect(within(header).getByText("Cantrips 2 / 3")).toBeInTheDocument();
      expect(within(header).getByText("Prepared 2 / 6")).toBeInTheDocument();
      expect(within(header).getByText("Int +3 + level 3")).toBeInTheDocument();
      expect(within(header).getByText("Spellcasting: Int")).toBeInTheDocument();
    });

    it("says Known for a table class", () => {
      setup({ block: { prepared: false, formulaText: null, chosen: [SPELLS.magicMissile] } });

      expect(screen.getByText("Known 1 / 6")).toBeInTheDocument();
      expect(within(screen.getByTestId("spell-block-header")).getByText("Spellcasting: Int")).toBeInTheDocument();
      expect(screen.queryByText(/level 3/)).not.toBeInTheDocument();
    });

    it("shows the count alone when the number is unknown", () => {
      setup({ block: { maxCantrips: null, maxSpells: null, chosen: [SPELLS.fireBolt, SPELLS.magicMissile] } });

      expect(screen.getByText("Cantrips 1")).toBeInTheDocument();
      expect(screen.getByText("Prepared 1")).toBeInTheDocument();
    });

    it("overTheLimitTag", () => {
      setup({ block: { maxCantrips: 1, chosen: [SPELLS.fireBolt, SPELLS.guidance] } });

      expect(within(screen.getByTestId("spell-block-header")).getByText("Over the limit")).toBeInTheDocument();
    });

    it("has no over-the-limit tag at the limit", () => {
      setup({ block: { maxCantrips: 1, chosen: [SPELLS.fireBolt] } });

      expect(screen.queryByText("Over the limit")).not.toBeInTheDocument();
    });

    it("countErrorIsShownInTheHeader", () => {
      setup({
        errors: [
          { tab: "SPELLS", field: "classes[0].spells", message: "Too many cantrips: 4 of 3." },
          { tab: "SPELLS", field: "classes[0].spells", message: "Too many spells: 7 of 6." },
          { tab: "SPELLS", field: "classes[1].spells", message: "Too many spells: 2 of 1." },
        ],
      });

      const header = screen.getByTestId("spell-block-header");
      expect(within(header).getByText("Too many cantrips: 4 of 3.")).toBeInTheDocument();
      expect(within(header).getByText("Too many spells: 7 of 6.")).toBeInTheDocument();
      expect(screen.queryByText("Too many spells: 2 of 1.")).not.toBeInTheDocument();
    });
  });

  describe("available spells", () => {
    it("availableIsTheClassListUpToTheLevel", () => {
      setup({ block: { maxSpellLevel: 1, chosen: [SPELLS.magicMissile] } });

      // Fire Bolt and Detect Magic are on the Wizard list; Magic Missile is
      // chosen; Guidance and Frost Bolt are Cleric spells, Eyebite is level 6.
      expect(addNames()).toEqual(["Add Fire Bolt", "Add Detect Magic"]);
      expect(within(available()).getByRole("heading", { name: "Cantrips" })).toBeInTheDocument();
      expect(within(available()).getByRole("heading", { name: "Level 1" })).toBeInTheDocument();
    });

    it("sorts a level's spells by name", () => {
      const spells = [
        buildCatalogSpell({ id: 1, name: "Zap", level: 1, classIds: [SPELL_CLASSES.wizard] }),
        buildCatalogSpell({ id: 2, name: "Alarm", level: 1, classIds: [SPELL_CLASSES.wizard] }),
        buildCatalogSpell({ id: 3, name: "Mage Hand", level: 0, classIds: [SPELL_CLASSES.wizard] }),
      ];
      setup({ spells });

      expect(addNames()).toEqual(["Add Mage Hand", "Add Alarm", "Add Zap"]);
    });

    it("offers the list class's spells, and no cantrips for a class without any", () => {
      setup({ block: { listClassId: SPELL_CLASSES.cleric, listClassName: "Cleric", maxCantrips: 0, maxSpellLevel: 1 } });

      expect(addNames()).toEqual(["Add Detect Magic"]);
    });

    it("addCallsOnChangeWithTheSpellAppended", () => {
      const { onChange } = setup({ block: { chosen: [SPELLS.magicMissile] } });

      fireEvent.click(screen.getByRole("button", { name: "Add Fire Bolt" }));

      expect(onChange).toHaveBeenCalledWith([SPELLS.magicMissile, SPELLS.fireBolt]);
    });

    it("disabledAddShowsItsReason", () => {
      const { onChange } = setup({ block: { maxSpells: 1, chosen: [SPELLS.magicMissile] } });

      const add = screen.getByRole("button", { name: "Add Detect Magic" });
      expect(add).toHaveAttribute("aria-disabled", "true");
      expect(within(available()).getAllByText("Class is full").length).toBeGreaterThan(0);
      fireEvent.click(add);
      expect(onChange).not.toHaveBeenCalled();
      // A cantrip still fits.
      expect(screen.getByRole("button", { name: "Add Fire Bolt" })).not.toHaveAttribute("aria-disabled");
    });

    it("removedStoredRuleBreakerCanBePutBack", () => {
      const { onChange } = setup({ block: { stored: [SPELLS.guidance], chosen: [SPELLS.guidance] } });
      // Guidance is a Cleric spell: it is chosen, so it is not offered yet.
      expect(addNames()).not.toContain("Add Guidance");

      // The parent drops it; the block is rendered again with the shorter list.
      cleanup();
      const block = buildSpellBlock({ stored: [SPELLS.guidance], chosen: [] });
      const spells = buildSpells();
      const again = vi.fn();
      render(
        <ClassSpellBlock
          block={block} blocks={[block]} spells={spells} spellMap={spellsById(spells)} chosenElsewhere={{}}
          level={3} errors={[]} details={NO_DETAILS} onChange={again}
        />,
      );

      const add = screen.getByRole("button", { name: "Add Guidance" });
      expect(add).not.toHaveAttribute("aria-disabled");
      fireEvent.click(add);
      expect(again).toHaveBeenCalledWith([SPELLS.guidance]);
      expect(onChange).not.toHaveBeenCalled();
    });

    it("offers a removed stored spell of a level above the castable one, and filters by its level", () => {
      const spells = [
        buildCatalogSpell({ id: 700, name: "Wish", level: 9, classIds: [SPELL_CLASSES.wizard] }),
        ...buildSpells(),
      ];
      setup({ spells, block: { maxCantrips: 0, maxSpellLevel: 1, stored: [700], chosen: [] } });

      expect(addNames()).toContain("Add Wish");
      const level = screen.getByLabelText("Filter by level");
      expect(within(level).queryByRole("option", { name: "Cantrips" })).not.toBeInTheDocument();
      expect(within(level).getByRole("option", { name: "Level 9" })).toBeInTheDocument();
      fireEvent.change(level, { target: { value: "9" } });
      expect(addNames()).toEqual(["Add Wish"]);
    });

    it("aLevelFilterWithNothingLeftToOfferIsNoFilter", () => {
      const spells = buildSpells();
      const props = {
        blocks: [], spells, spellMap: spellsById(spells), chosenElsewhere: {}, level: 3, errors: [],
        details: NO_DETAILS, onChange: vi.fn(),
      };
      const before = buildSpellBlock({ maxSpellLevel: 1, chosen: [SPELLS.magicMissile] });
      const { rerender } = render(<ClassSpellBlock {...props} block={before} />);
      const level = () => screen.getByLabelText("Filter by level") as HTMLSelectElement;
      fireEvent.change(level(), { target: { value: "1" } });
      expect(addNames()).toEqual(["Add Detect Magic"]);

      // The last offered 1st-level spell is added: the level leaves the filter.
      rerender(<ClassSpellBlock
        {...props} block={buildSpellBlock({ maxSpellLevel: 1, chosen: [SPELLS.magicMissile, SPELLS.detectMagic] })}
      />);

      expect(screen.queryByText("No spell matches.")).not.toBeInTheDocument();
      expect(addNames()).toEqual(["Add Fire Bolt"]);
      expect(level().value).toBe("");
      expect(within(level()).queryByRole("option", { name: "Level 1" })).not.toBeInTheDocument();

      // Removed again: the filter the player chose is back.
      rerender(<ClassSpellBlock {...props} block={before} />);
      expect(level().value).toBe("1");
      expect(addNames()).toEqual(["Add Detect Magic"]);
    });

    it("offers cantrips when the cantrip number is unknown", () => {
      setup({ block: { maxCantrips: null } });

      expect(addNames()).toContain("Add Fire Bolt");
    });

    it("offers no levelled spell at spell level 0", () => {
      setup({ block: { maxSpellLevel: 0 } });

      expect(addNames()).toEqual(["Add Fire Bolt"]);
    });

    it("adds to the stored list when the draft entry has no list of its own", () => {
      const { onChange } = setup({ block: { stored: [SPELLS.magicMissile], chosen: [SPELLS.magicMissile] } });

      fireEvent.click(screen.getByRole("button", { name: "Add Fire Bolt" }));

      expect(onChange).toHaveBeenCalledWith([SPELLS.magicMissile, SPELLS.fireBolt]);
    });

    it("links a disabled Add to its reason", () => {
      setup({ block: { maxSpells: 1, chosen: [SPELLS.magicMissile] } });

      const add = screen.getByRole("button", { name: "Add Detect Magic" });
      const reason = document.getElementById(add.getAttribute("aria-describedby") as string);
      expect(reason).toHaveTextContent("Class is full");
    });

    it("says which class a spell is chosen through", () => {
      const wizard = buildSpellBlock();
      const cleric = buildSpellBlock({
        index: 1, classId: SPELL_CLASSES.cleric, className: "Cleric", listClassId: SPELL_CLASSES.cleric,
        listClassName: "Cleric", chosen: [SPELLS.detectMagic],
      });
      setup({ blocks: [wizard, cleric] });

      const row = screen.getByRole("button", { name: "Add Detect Magic" }).closest("li") as HTMLElement;
      expect(within(row).getByText("Chosen through Cleric")).toBeInTheDocument();
      expect(screen.getByRole("button", { name: "Add Detect Magic" })).toHaveAttribute("aria-disabled", "true");
    });

    it("filtersByNameLevelAndSchool", () => {
      setup();
      expect(addNames()).toEqual(["Add Fire Bolt", "Add Detect Magic", "Add Magic Missile"]);

      fireEvent.change(screen.getByLabelText("Filter by name"), { target: { value: "magic" } });
      expect(addNames()).toEqual(["Add Detect Magic", "Add Magic Missile"]);

      fireEvent.change(screen.getByLabelText("Filter by school"), { target: { value: "DIVINATION" } });
      expect(addNames()).toEqual(["Add Detect Magic"]);

      fireEvent.change(screen.getByLabelText("Filter by name"), { target: { value: "" } });
      fireEvent.change(screen.getByLabelText("Filter by school"), { target: { value: "" } });
      fireEvent.change(screen.getByLabelText("Filter by level"), { target: { value: "0" } });
      expect(addNames()).toEqual(["Add Fire Bolt"]);
      fireEvent.change(screen.getByLabelText("Filter by level"), { target: { value: "1" } });
      expect(addNames()).toEqual(["Add Detect Magic", "Add Magic Missile"]);
    });

    it("says when no spell matches", () => {
      setup();

      fireEvent.change(screen.getByLabelText("Filter by name"), { target: { value: "zzz" } });

      expect(within(available()).getByText("No spell matches.")).toBeInTheDocument();
    });
  });

  describe("chosen spells", () => {
    it("removeCallsOnChangeWithoutIt", () => {
      const { onChange } = setup({ block: { chosen: [SPELLS.magicMissile, SPELLS.detectMagic] } });

      fireEvent.click(within(chosen()).getByRole("button", { name: "Remove Magic Missile" }));

      expect(onChange).toHaveBeenCalledWith([SPELLS.detectMagic]);
    });

    it("lists the chosen spells by level and name", () => {
      setup({ block: { chosen: [SPELLS.magicMissile, SPELLS.detectMagic, SPELLS.fireBolt] } });

      expect(within(chosen()).getAllByRole("button", { name: /^Remove / }).map((b) => b.getAttribute("aria-label")))
        .toEqual(["Remove Fire Bolt", "Remove Detect Magic", "Remove Magic Missile"]);
    });

    it("storedRuleBreakerShowsItsTagAndCanBeRemoved", () => {
      const fireball = buildCatalogSpell({ id: 604, name: "Fireball", level: 3, classIds: [SPELL_CLASSES.wizard] });
      const { onChange } = setup({
        spells: [...buildSpells(), fireball],
        block: { stored: [SPELLS.guidance, 604], chosen: [SPELLS.guidance, 604] },
      });

      const guidance = within(chosen()).getByRole("button", { name: "Remove Guidance" }).closest("li") as HTMLElement;
      expect(within(guidance).getByText("Not on the Wizard list")).toBeInTheDocument();
      const high = within(chosen()).getByRole("button", { name: "Remove Fireball" }).closest("li") as HTMLElement;
      expect(within(high).getByText("Level too high")).toBeInTheDocument();

      fireEvent.click(within(chosen()).getByRole("button", { name: "Remove Guidance" }));
      expect(onChange).toHaveBeenCalledWith([604]);
    });

    it("rowShowsSchoolRitualConcentration", () => {
      const spells = [
        buildCatalogSpell({
          id: 601, name: "Hex", level: 1, school: "ENCHANTMENT", concentration: true,
          classIds: [SPELL_CLASSES.wizard],
        }),
        buildCatalogSpell({
          id: 602, name: "Find Familiar", level: 1, school: "CONJURATION", ritual: true,
          classIds: [SPELL_CLASSES.wizard],
        }),
        buildCatalogSpell({ id: 603, name: "Shield", level: 1, school: "ABJURATION", classIds: [SPELL_CLASSES.wizard] }),
      ];
      setup({ spells, block: { chosen: [601, 602, 603] } });

      const hex = within(chosen()).getByRole("button", { name: "Remove Hex" }).closest("li") as HTMLElement;
      expect(within(hex).getByText("Enchantment")).toBeInTheDocument();
      expect(within(hex).getByText("concentration")).toBeInTheDocument();
      expect(within(hex).queryByText("ritual")).not.toBeInTheDocument();
      const familiar = within(chosen()).getByRole("button", { name: "Remove Find Familiar" }).closest("li") as HTMLElement;
      expect(within(familiar).getByText("ritual")).toBeInTheDocument();
      const shield = within(chosen()).getByRole("button", { name: "Remove Shield" }).closest("li") as HTMLElement;
      expect(within(shield).queryByText("ritual")).not.toBeInTheDocument();
      expect(within(shield).queryByText("concentration")).not.toBeInTheDocument();
    });

    it("lists a spell the list does not know as Spell #id, removable, without an expand control", () => {
      const { onChange } = setup({ block: { stored: [999], chosen: [999] } });

      expect(screen.getByText("Spell #999")).toBeInTheDocument();
      expect(screen.queryByRole("button", { name: "Spell #999" })).not.toBeInTheDocument();
      fireEvent.click(screen.getByRole("button", { name: "Remove Spell #999" }));
      expect(onChange).toHaveBeenCalledWith([]);
    });

    it("serverErrorOnASpellIsShownAtItsRow", () => {
      setup({
        block: { chosen: [SPELLS.magicMissile, SPELLS.detectMagic] },
        errors: [{ tab: "SPELLS", field: "classes[0].spells[506]", message: "Already chosen through Cleric." }],
      });

      const row = within(chosen()).getByRole("button", { name: "Remove Magic Missile" }).closest("li") as HTMLElement;
      expect(within(row).getByText("Already chosen through Cleric.")).toBeInTheDocument();
      const other = within(chosen()).getByRole("button", { name: "Remove Detect Magic" }).closest("li") as HTMLElement;
      expect(within(other).queryByText("Already chosen through Cleric.")).not.toBeInTheDocument();
    });
  });

  describe("expanding a spell", () => {
    const fireball = makeSpell({ id: SPELLS.magicMissile, name: "Magic Missile" });

    it("expandLoadsAndShowsTheSpell", async () => {
      let resolve: (value: typeof fireball) => void = () => {};
      vi.mocked(service.getCatalogSpell).mockReturnValue(new Promise((r) => { resolve = r; }));
      setup({ real: true, block: { chosen: [SPELLS.magicMissile] } });
      const expand = within(chosen()).getByRole("button", { name: "Magic Missile" });
      expect(expand).toHaveAttribute("aria-expanded", "false");

      fireEvent.click(expand);
      expect(expand).toHaveAttribute("aria-expanded", "true");
      expect(screen.getByText("Loading…")).toBeInTheDocument();
      resolve(fireball);

      expect(await screen.findByText("1 Action")).toBeInTheDocument();
      expect(screen.getByText("150 ft")).toBeInTheDocument();
      expect(screen.getByText("V, S, M (A tiny ball of bat guano and sulfur.)")).toBeInTheDocument();
      expect(screen.getByText("Instantaneous")).toBeInTheDocument();
      expect(screen.getByText("A bright streak flashes from your pointing finger.")).toBeInTheDocument();
      expect(service.getCatalogSpell).toHaveBeenCalledWith(7, 5, SPELLS.magicMissile);

      // Collapsing and expanding again asks for nothing new.
      fireEvent.click(expand);
      expect(screen.queryByText("1 Action")).not.toBeInTheDocument();
      fireEvent.click(expand);
      expect(screen.getByText("1 Action")).toBeInTheDocument();
      expect(service.getCatalogSpell).toHaveBeenCalledTimes(1);
    });

    it("expands a spell of the available list too", async () => {
      vi.mocked(service.getCatalogSpell).mockResolvedValue(makeSpell({ id: SPELLS.fireBolt, name: "Fire Bolt" }));
      setup({ real: true });

      fireEvent.click(within(available()).getByRole("button", { name: "Fire Bolt" }));

      expect(await screen.findByText("1 Action")).toBeInTheDocument();
    });

    it("detailErrorIsSaid", async () => {
      vi.mocked(service.getCatalogSpell).mockRejectedValueOnce(new Error("down")).mockResolvedValueOnce(fireball);
      setup({ real: true, block: { chosen: [SPELLS.magicMissile] } });
      const expand = within(chosen()).getByRole("button", { name: "Magic Missile" });

      fireEvent.click(expand);
      expect(await screen.findByText("Could not load this spell.")).toBeInTheDocument();

      // Expanding again retries.
      fireEvent.click(expand);
      fireEvent.click(expand);
      await waitFor(() => expect(screen.getByText("1 Action")).toBeInTheDocument());
      expect(service.getCatalogSpell).toHaveBeenCalledTimes(2);
    });
  });

  it("changes nothing by rendering, filtering or expanding", () => {
    const { onChange } = setup({ block: { stored: [SPELLS.guidance], chosen: [SPELLS.guidance] } });

    fireEvent.change(screen.getByLabelText("Filter by name"), { target: { value: "fire" } });
    fireEvent.click(within(chosen()).getByRole("button", { name: "Guidance" }));

    expect(onChange).not.toHaveBeenCalled();
  });
});
