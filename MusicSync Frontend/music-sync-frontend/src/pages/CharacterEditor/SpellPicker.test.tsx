import { useState } from "react";
import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import SpellPicker from "./SpellPicker";
import ChoicePicker from "./ChoicePicker";
import {
  buildPick, buildPickContext, buildSpellCatalog, buildSpellPick, buildSpells, buildValidDraft,
  HIGH_ELF, SPELL_CHOICES, SPELL_CLASSES, SPELLS,
} from "@/test/characterEditorFixtures";
import type { PickDraft } from "@/types/CharacterEditorTypes";
import type { PickContext } from "./editorFields";

// A Warlock 3 (Pact of the Tome picked unless `picks` says otherwise) and a
// High Elf: the choices of buildSpellCatalog() are all open.
function setup(
  featureId: number,
  picks: PickDraft[] = [],
  context: Partial<PickContext> = {},
  asChoicePicker = false,
) {
  const draft = buildValidDraft({
    classes: [{ classId: SPELL_CLASSES.warlock, level: 3, subclassId: null }],
    speciesId: HIGH_ELF,
    size: "MEDIUM",
    picks: [buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.tome] }), ...picks],
  });
  const onChange = vi.fn();
  const pickContext = buildPickContext(draft, buildSpellCatalog(), { onChange, ...context });
  const choice = pickContext.open.find((c) => c.feature.id === featureId)!;
  render(asChoicePicker
    ? <ChoicePicker choice={choice} context={pickContext} />
    : <SpellPicker choice={choice} context={pickContext} />);
  return { onChange, pickContext };
}

const names = () => screen.getAllByRole("checkbox").map((box) => (box as HTMLInputElement).labels?.[0].textContent);
const radioNames = () => screen.getAllByRole("radio").map((r) => (r as HTMLInputElement).labels?.[0].textContent);

// The picker with picks that follow its toggles, as in the editor.
function Live({ featureId, initial }: { featureId: number; initial: PickDraft[] }) {
  const [picks, setPicks] = useState<PickDraft[]>([
    buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.tome] }), ...initial,
  ]);
  const draft = buildValidDraft({
    classes: [{ classId: SPELL_CLASSES.warlock, level: 3, subclassId: null }],
    speciesId: HIGH_ELF,
    size: "MEDIUM",
    picks,
  });
  const pickContext = buildPickContext(draft, buildSpellCatalog(), { onChange: setPicks });
  const choice = pickContext.open.find((c) => c.feature.id === featureId)!;
  return <SpellPicker choice={choice} context={pickContext} />;
}

describe("SpellPicker", () => {
  it("listsOnlyFittingSpells", () => {
    setup(SPELL_CHOICES.tomeCantrips);
    // Cantrips of any class; no 1st-level spell, no homebrew of another campaign.
    expect(names()).toEqual(["Eldritch Blast", "Fire Bolt", "Frost Bolt", "Guidance"]);
  });

  it("classListIsRespected", () => {
    setup(SPELL_CHOICES.highElfCantrip);
    expect(screen.getAllByRole("radio").map((r) => (r as HTMLInputElement).labels?.[0].textContent)).toEqual(["Fire Bolt"]);
  });

  it("searchFilters", () => {
    setup(SPELL_CHOICES.tomeCantrips);

    fireEvent.change(screen.getByLabelText("Search spells"), { target: { value: "BOLT" } });

    expect(names()).toEqual(["Fire Bolt", "Frost Bolt"]);
  });

  it("pickedSpellsComeFirst", () => {
    setup(SPELL_CHOICES.tomeCantrips, [buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.guidance)]);
    expect(names()).toEqual(["Guidance", "Eldritch Blast", "Fire Bolt", "Frost Bolt"]);
    expect(screen.getByRole("checkbox", { name: "Guidance" })).toBeChecked();
  });

  // Keyboard: a toggle must not move rows under the cursor.
  it("pickingARowKeepsItsPosition", () => {
    render(<Live featureId={SPELL_CHOICES.tomeCantrips} initial={[]} />);

    fireEvent.click(screen.getByRole("checkbox", { name: "Guidance" }));

    expect(screen.getByRole("checkbox", { name: "Guidance" })).toBeChecked();
    expect(names()).toEqual(["Eldritch Blast", "Fire Bolt", "Frost Bolt", "Guidance"]);

    fireEvent.click(screen.getByRole("checkbox", { name: "Guidance" }));

    expect(screen.getByRole("checkbox", { name: "Guidance" })).not.toBeChecked();
    expect(names()).toEqual(["Eldritch Blast", "Fire Bolt", "Frost Bolt", "Guidance"]);
  });

  it("pickingAnotherRadioKeepsTheOrder", () => {
    render(<Live
      featureId={SPELL_CHOICES.attackCantrip}
      initial={[buildSpellPick(SPELL_CHOICES.attackCantrip, SPELLS.fireBolt)]}
    />);
    expect(radioNames()).toEqual(["Fire Bolt", "Eldritch Blast"]);

    fireEvent.click(screen.getByRole("radio", { name: "Eldritch Blast" }));

    expect(screen.getByRole("radio", { name: "Eldritch Blast" })).toBeChecked();
    expect(screen.getByRole("radio", { name: "Fire Bolt" })).not.toBeChecked();
    expect(radioNames()).toEqual(["Fire Bolt", "Eldritch Blast"]);
  });

  it("changingTheSearchPutsThePickedRowsFirstAgain", () => {
    render(<Live featureId={SPELL_CHOICES.tomeCantrips} initial={[]} />);
    fireEvent.click(screen.getByRole("checkbox", { name: "Guidance" }));
    expect(names()).toEqual(["Eldritch Blast", "Fire Bolt", "Frost Bolt", "Guidance"]);

    fireEvent.change(screen.getByLabelText("Search spells"), { target: { value: "o" } });
    fireEvent.change(screen.getByLabelText("Search spells"), { target: { value: "" } });

    expect(names()).toEqual(["Guidance", "Eldritch Blast", "Fire Bolt", "Frost Bolt"]);
  });

  it("togglingCallsOnChangeWithSpellIds", () => {
    const { onChange, pickContext } = setup(SPELL_CHOICES.tomeCantrips, [
      buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.guidance),
      buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.detectMagic),
    ]);

    fireEvent.click(screen.getByRole("checkbox", { name: "Fire Bolt" }));

    // The other choice's spell pick and the Pact Boon option are carried through.
    expect(onChange).toHaveBeenCalledWith([
      pickContext.picks[0],
      buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.guidance, SPELLS.fireBolt),
      buildSpellPick(SPELL_CHOICES.ritualBook, SPELLS.detectMagic),
    ]);
  });

  it("disablesUncheckedRowsWhenFull", () => {
    setup(SPELL_CHOICES.tomeCantrips, [
      buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.guidance, SPELLS.fireBolt, SPELLS.frostBolt),
    ]);
    expect(screen.getByRole("checkbox", { name: "Eldritch Blast" })).toBeDisabled();
    expect(screen.getByRole("checkbox", { name: "Guidance" })).toBeEnabled();
  });

  it("singlePickUsesRadiosAndCanBeCleared", () => {
    const { onChange } = setup(SPELL_CHOICES.attackCantrip, [buildSpellPick(SPELL_CHOICES.attackCantrip, SPELLS.fireBolt)]);
    expect(screen.queryAllByRole("checkbox")).toHaveLength(0);
    const fireBolt = screen.getByRole("radio", { name: "Fire Bolt" });
    expect(fireBolt).toBeChecked();
    expect(screen.getByRole("radio", { name: "Eldritch Blast" })).toBeEnabled();

    fireEvent.click(fireBolt);

    // The emptied entry goes; the Pact Boon option stays.
    expect(onChange).toHaveBeenCalledTimes(1);
    expect(onChange).toHaveBeenCalledWith([buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.tome] })]);
  });

  it("ritualTagIsShown", () => {
    setup(SPELL_CHOICES.ritualBook);
    const row = screen.getByRole("checkbox", { name: "Detect Magic" }).parentElement!;
    expect(within(row).getByText("ritual")).toBeInTheDocument();
    expect(within(row).getByText("Divination")).toBeInTheDocument();
  });

  it("noRitualTagOnOtherSpells", () => {
    setup(SPELL_CHOICES.tomeCantrips);
    expect(screen.queryByText("ritual")).not.toBeInTheDocument();
  });

  it("unknownPickedSpellCanBeUnpicked", () => {
    const { onChange } = setup(SPELL_CHOICES.tomeCantrips, [buildSpellPick(SPELL_CHOICES.tomeCantrips, 9999)]);
    const unknown = screen.getByRole("checkbox", { name: "Spell #9999" });
    expect(unknown).toBeChecked();

    fireEvent.click(unknown);

    expect(onChange).toHaveBeenCalledWith([buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.tome] })]);
  });

  it("couldNotLoadState", () => {
    setup(SPELL_CHOICES.tomeCantrips, [], { spells: null });
    expect(screen.getByText("Could not load the spell list. Reload the page to pick or check spells."))
      .toBeInTheDocument();
    expect(screen.queryByText("No spell fits this choice.")).not.toBeInTheDocument();
  });

  it("couldNotLoadStatePickedSpellCanBeUnpicked", () => {
    const { onChange } = setup(
      SPELL_CHOICES.tomeCantrips, [buildSpellPick(SPELL_CHOICES.tomeCantrips, SPELLS.guidance)], { spells: null },
    );
    expect(screen.getByText("Could not load the spell list. Reload the page to pick or check spells."))
      .toBeInTheDocument();
    const row = screen.getByRole("checkbox", { name: `Spell #${SPELLS.guidance}` });
    expect(row).toBeChecked();

    fireEvent.click(row);

    expect(onChange).toHaveBeenCalledWith([buildPick(SPELL_CHOICES.pactBoon, { optionIds: [SPELL_CHOICES.tome] })]);
  });

  it("emptyState", () => {
    setup(SPELL_CHOICES.tomeCantrips, [], { spells: buildSpells().filter((spell) => spell.level > 0) });
    expect(screen.getByText("No spell fits this choice.")).toBeInTheDocument();
    expect(screen.queryByLabelText("Search spells")).not.toBeInTheDocument();
  });

  it("showsTheFieldError", () => {
    setup(SPELL_CHOICES.tomeCantrips, [], {
      errors: [{ tab: "CLASS", field: `picks[${SPELL_CHOICES.tomeCantrips}]`, message: "Pick at most 3." }],
    }, true);
    expect(screen.getAllByText("Pick at most 3.")).toHaveLength(1);
    expect(screen.getByLabelText("Search spells")).toBeInTheDocument();
  });
});
