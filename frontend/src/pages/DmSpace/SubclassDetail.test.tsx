import { describe, it, expect, vi, afterEach } from "vitest";
import { render, screen, fireEvent, waitFor, cleanup } from "@testing-library/react";
import SubclassDetail, { SubclassDetailProps } from "./SubclassDetail";
import { SubclassDTO } from "@/types/ClassesTypes";

vi.mock("@/services/characterSheetService", () => ({
  getProficiencyLabels: vi.fn().mockResolvedValue({
    armorProficiencies: { HEAVY_ARMOR: "Heavy Armor" },
    weaponProficiencies: {},
    toolProficiencies: {},
    languages: {},
  }),
}));

function sub(overrides: Partial<SubclassDTO>): SubclassDTO {
  return {
    id: 4,
    classId: 3,
    className: "Barbarian",
    campaignId: 7,
    name: "Path of the Storm",
    inherited: false,
    features: [
      {
        id: 10, kind: "GRANTED", name: "Storm Aura", level: 3, description: "Crackles.",
        maxUses: null, regainAt: null, actions: [], passives: [], options: [], pickCounts: [],
      },
    ],
    ...overrides,
  };
}

function treeApi() {
  return {
    createFeature: vi.fn().mockResolvedValue(undefined),
    updateFeature: vi.fn(),
    deleteFeature: vi.fn(),
    createOption: vi.fn(),
    createAction: vi.fn(),
    updateAction: vi.fn(),
    deleteAction: vi.fn(),
    createPassive: vi.fn(),
    updatePassive: vi.fn(),
    deletePassive: vi.fn(),
    createEffect: vi.fn(),
    updateEffect: vi.fn(),
    deleteEffect: vi.fn(),
  };
}

function renderDetail(overrides: Partial<SubclassDetailProps> = {}) {
  const props: SubclassDetailProps = {
    subclass: sub({}),
    selectionLevel: 3,
    onRename: vi.fn().mockResolvedValue(undefined),
    onDelete: vi.fn().mockResolvedValue(undefined),
    api: treeApi(),
    skillDefinitions: [],
    spells: [],
    referenceError: null,
    onSetCasterProgression: vi.fn().mockResolvedValue(undefined),
    onClearCasterProgression: vi.fn().mockResolvedValue(undefined),
    onSetSpellcastingAbility: vi.fn().mockResolvedValue(undefined),
    onSetSpellListClass: vi.fn().mockResolvedValue(undefined),
    budgets: [],
    budgetsLoaded: true,
    budgetsError: null,
    onRetryLoadBudgets: vi.fn(),
    onSaveBudgets: vi.fn().mockResolvedValue(undefined),
    ...overrides,
  };
  render(<SubclassDetail {...props} />);
  return props;
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe("SubclassDetail", () => {
  it("an editable subclass shows Rename, Delete and + Add Feature and its features", () => {
    renderDetail();
    expect(screen.getByRole("heading", { name: "Path of the Storm" })).toBeInTheDocument();
    expect(screen.getByLabelText("Subclass name")).toHaveValue("Path of the Storm");
    expect(screen.getByRole("button", { name: "Save name" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Delete subclass" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "+ Add Feature" })).toBeInTheDocument();
    expect(screen.getByText("Level 3 — Storm Aura")).toBeInTheDocument();
    expect(screen.queryByText(/read-only/)).toBeNull();
  });

  it("renames through onRename", async () => {
    const props = renderDetail();
    fireEvent.change(screen.getByLabelText("Subclass name"), {
      target: { value: "Path of the Tempest" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Save name" }));
    await waitFor(() => expect(props.onRename).toHaveBeenCalledWith("Path of the Tempest"));
  });

  it("a global subclass is read-only", () => {
    renderDetail({ subclass: sub({ campaignId: null }) });
    expect(screen.getByText("SRD subclass (read-only)")).toBeInTheDocument();
    expect(screen.queryByLabelText("Subclass name")).toBeNull();
    expect(screen.queryByRole("button", { name: "Save name" })).toBeNull();
    expect(screen.queryByRole("button", { name: "Delete subclass" })).toBeNull();
    expect(screen.queryByRole("button", { name: "+ Add Feature" })).toBeNull();
    expect(screen.getByText("Level 3 — Storm Aura")).toBeInTheDocument();
  });

  it("an inherited subclass is read-only and names its class", () => {
    renderDetail({ subclass: sub({ inherited: true }) });
    expect(screen.getByText("Inherited from Barbarian (read-only)")).toBeInTheDocument();
    expect(screen.queryByLabelText("Subclass name")).toBeNull();
    expect(screen.queryByRole("button", { name: "Delete subclass" })).toBeNull();
    expect(screen.queryByRole("button", { name: "+ Add Feature" })).toBeNull();
  });

  it("the Add Feature modal refuses a level below the selection level", async () => {
    const props = renderDetail();
    fireEvent.click(screen.getByRole("button", { name: "+ Add Feature" }));
    expect(screen.getByRole("combobox", { name: "Kind" })).toBeInTheDocument();
    const kindOptions = Array.from(
      (screen.getByRole("combobox", { name: "Kind" }) as HTMLSelectElement).options,
    ).map((o) => o.value);
    expect(kindOptions).toEqual(["GRANTED", "CHOICE"]);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Early" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "2" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Too soon." } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(await screen.findByText("Level must be at least 3.")).toBeInTheDocument();
    expect(props.api.createFeature).not.toHaveBeenCalled();
  });

  it("the Edit Feature modal refuses a level below the selection level", async () => {
    const props = renderDetail();
    fireEvent.click(screen.getByRole("button", { name: "Edit feature Storm Aura" }));
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "2" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(await screen.findByText("Level must be at least 3.")).toBeInTheDocument();
    expect(props.api.updateFeature).not.toHaveBeenCalled();
  });

  it("deletes after confirming", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = renderDetail();
    fireEvent.click(screen.getByRole("button", { name: "Delete subclass" }));
    await waitFor(() => expect(props.onDelete).toHaveBeenCalled());
  });

  it("shows a delete 409 message inline", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    renderDetail({
      onDelete: vi.fn().mockRejectedValue(new Error("Subclass is used by a character's class entry")),
    });
    fireEvent.click(screen.getByRole("button", { name: "Delete subclass" }));
    expect(
      await screen.findByText("Subclass is used by a character's class entry"),
    ).toBeInTheDocument();
  });

  it("warns on the Inherit option that it also resets the spellcasting ability when one is set", () => {
    renderDetail({ subclass: sub({ casterProgression: "THIRD", spellcastingAbility: "INT" }) });
    const select = screen.getByLabelText("Caster progression") as HTMLSelectElement;
    expect(select.options[0].text).toBe("Inherit from class (also resets spellcasting ability)");
  });

  it("defaults the caster-progression select to Inherit from class and lists every option", () => {
    renderDetail();
    const select = screen.getByLabelText("Caster progression") as HTMLSelectElement;
    expect(select).toHaveValue("");
    expect(Array.from(select.options).map((o) => o.text)).toEqual([
      "Inherit from class",
      "Non-caster",
      "Full caster (Bard, Cleric, Druid, Sorcerer, Wizard)",
      "Half caster (Paladin, Ranger)",
      "Half caster, rounded up (Artificer)",
      "Third caster (Eldritch Knight, Arcane Trickster)",
      "Pact Magic (Warlock)",
    ]);
  });

  it("shows the subclass's own override selected", () => {
    renderDetail({ subclass: sub({ casterProgression: "THIRD" }) });
    expect(screen.getByLabelText("Caster progression")).toHaveValue("THIRD");
  });

  it("selecting a progression PUTs it through onSetCasterProgression", async () => {
    const props = renderDetail();
    fireEvent.change(screen.getByLabelText("Caster progression"), {
      target: { value: "THIRD" },
    });
    await waitFor(() =>
      expect(props.onSetCasterProgression).toHaveBeenCalledWith("THIRD"),
    );
    expect(props.onClearCasterProgression).not.toHaveBeenCalled();
  });

  it("selecting Inherit from class calls onClearCasterProgression, never a PUT with null", async () => {
    const props = renderDetail({ subclass: sub({ casterProgression: "HALF" }) });
    fireEvent.change(screen.getByLabelText("Caster progression"), {
      target: { value: "" },
    });
    await waitFor(() => expect(props.onClearCasterProgression).toHaveBeenCalled());
    expect(props.onSetCasterProgression).not.toHaveBeenCalled();
  });

  const wizardOptions = [
    { id: 1, name: "Fighter" },
    { id: 2, name: "Wizard" },
  ];

  it("spellListSelectOnlyForACastingSubclass", () => {
    for (const casterProgression of [undefined, null, "NONE"] as const) {
      cleanup();
      renderDetail({ subclass: sub({ casterProgression }), spellClasses: wizardOptions });
      expect(screen.queryByLabelText("Spell list")).toBeNull();
    }
    cleanup();
    renderDetail({ subclass: sub({ casterProgression: "THIRD" }), spellClasses: wizardOptions });
    const select = screen.getByLabelText("Spell list") as HTMLSelectElement;
    expect(Array.from(select.options).map((o) => o.text)).toEqual([
      "Its class's list",
      "Fighter",
      "Wizard",
    ]);
    expect(select).toHaveValue("");
    expect(
      screen.getByText("The class whose spell list this subclass chooses from."),
    ).toBeInTheDocument();
  });

  it("loadsAndSendsTheSpellListClass", async () => {
    const props = renderDetail({
      subclass: sub({ casterProgression: "THIRD", spellListClassId: 1 }),
      spellClasses: wizardOptions,
    });
    expect(screen.getByLabelText("Spell list")).toHaveValue("1");
    fireEvent.change(screen.getByLabelText("Spell list"), { target: { value: "2" } });
    await waitFor(() => expect(props.onSetSpellListClass).toHaveBeenCalledWith(2));
    fireEvent.change(screen.getByLabelText("Spell list"), { target: { value: "" } });
    await waitFor(() => expect(props.onSetSpellListClass).toHaveBeenLastCalledWith(null));
  });

  it("leavingCastingClearsTheSpellListClass", async () => {
    // The form sends casterProgression NONE through onSetCasterProgression
    // (a PUT with no spellListClassId); the server clears the list for it.
    const props = renderDetail({
      subclass: sub({ casterProgression: "THIRD", spellListClassId: 2 }),
      spellClasses: wizardOptions,
    });
    fireEvent.change(screen.getByLabelText("Caster progression"), { target: { value: "NONE" } });
    await waitFor(() => expect(props.onSetCasterProgression).toHaveBeenCalledWith("NONE"));
    expect(props.onSetSpellListClass).not.toHaveBeenCalled();
  });

  it("storedClassMissingFromTheListIsKept", () => {
    renderDetail({
      subclass: sub({ casterProgression: "THIRD", spellListClassId: 99 }),
      spellClasses: wizardOptions,
    });
    const select = screen.getByLabelText("Spell list") as HTMLSelectElement;
    expect(select).toHaveValue("99");
    expect(select.options[select.selectedIndex].text).toBe("Class #99");
  });

  it("shows Spell list: Wizard on the card, also for a read-only subclass", () => {
    renderDetail({
      subclass: sub({ campaignId: null, casterProgression: "THIRD", spellListClassId: 2 }),
      spellClasses: wizardOptions,
    });
    expect(screen.getByText("Spell list: Wizard")).toBeInTheDocument();
    expect(screen.queryByLabelText("Spell list")).toBeNull();
  });

  it("shows no Spell list line when the subclass names none", () => {
    renderDetail({ subclass: sub({ casterProgression: "THIRD" }), spellClasses: wizardOptions });
    expect(screen.queryByText(/^Spell list:/)).toBeNull();
  });

  it("lists Inherit plus six abilities in the spellcasting ability select", () => {
    renderDetail();
    const select = screen.getByLabelText("Spellcasting ability") as HTMLSelectElement;
    expect(select).toHaveValue("");
    expect(Array.from(select.options).map((o) => o.text)).toEqual([
      "Inherit from class (also resets caster progression)", "STR", "DEX", "CON", "INT", "WIS", "CHA",
    ]);
  });

  it("labels the ability Inherit option as also resetting caster progression", () => {
    renderDetail();
    const select = screen.getByLabelText("Spellcasting ability") as HTMLSelectElement;
    expect(select.options[0].text).toBe("Inherit from class (also resets caster progression)");
    expect(select.options[0].disabled).toBe(false);
  });

  it("Inherit on the ability select clears via the DELETE callback when progression is null", async () => {
    const props = renderDetail({ subclass: sub({ casterProgression: null, spellcastingAbility: "INT" }) });
    fireEvent.change(screen.getByLabelText("Spellcasting ability"), { target: { value: "" } });
    await waitFor(() => expect(props.onClearCasterProgression).toHaveBeenCalled());
    expect(props.onSetSpellcastingAbility).not.toHaveBeenCalled();
  });

  it("Inherit on the ability select clears via the DELETE callback when progression is set", async () => {
    const props = renderDetail({ subclass: sub({ casterProgression: "THIRD", spellcastingAbility: "INT" }) });
    fireEvent.change(screen.getByLabelText("Spellcasting ability"), { target: { value: "" } });
    await waitFor(() => expect(props.onClearCasterProgression).toHaveBeenCalled());
    expect(props.onSetSpellcastingAbility).not.toHaveBeenCalled();
  });

  it("selecting an ability calls onSetSpellcastingAbility", async () => {
    const props = renderDetail();
    fireEvent.change(screen.getByLabelText("Spellcasting ability"), { target: { value: "INT" } });
    await waitFor(() => expect(props.onSetSpellcastingAbility).toHaveBeenCalledWith("INT"));
  });

  it("shows the Inherit reset of caster progression as Inherit for the ability too (backend clears both)", async () => {
    const props = renderDetail({
      subclass: sub({ casterProgression: "THIRD", spellcastingAbility: "INT" }),
    });
    expect(screen.getByLabelText("Spellcasting ability")).toHaveValue("INT");
    fireEvent.change(screen.getByLabelText("Caster progression"), { target: { value: "" } });
    await waitFor(() => expect(props.onClearCasterProgression).toHaveBeenCalled());
    // The caller replaces the subclass with the DELETE response.
    cleanup();
    renderDetail({ subclass: sub({ casterProgression: null, spellcastingAbility: null }) });
    expect(screen.getByLabelText("Spellcasting ability")).toHaveValue("");
  });

  it("shows the Spell budgets editor for a non-global subclass and saves through onSaveBudgets", async () => {
    const props = renderDetail({
      budgets: [{ classLevel: 3, cantripsKnown: 2, spellsKnown: null }],
    });
    expect(screen.getByLabelText("Level 3 cantrips")).toHaveValue(2);
    fireEvent.change(screen.getByLabelText("Level 5 spells"), { target: { value: "1" } });
    fireEvent.click(screen.getByRole("button", { name: "Save Budgets" }));
    await waitFor(() =>
      expect(props.onSaveBudgets).toHaveBeenCalledWith([
        { classLevel: 3, cantripsKnown: 2, spellsKnown: null },
        { classLevel: 5, cantripsKnown: null, spellsKnown: 1 },
      ]),
    );
  });

  it("a global subclass shows no caster-progression select and no budgets editor", () => {
    renderDetail({ subclass: sub({ campaignId: null }) });
    expect(screen.queryByLabelText("Caster progression")).toBeNull();
    expect(screen.queryByText("Spell budgets")).toBeNull();
    expect(screen.queryByRole("button", { name: "Save Budgets" })).toBeNull();
  });

  it("an inherited subclass shows no caster-progression select and no budgets editor", () => {
    renderDetail({ subclass: sub({ inherited: true }) });
    expect(screen.queryByLabelText("Caster progression")).toBeNull();
    expect(screen.queryByRole("button", { name: "Save Budgets" })).toBeNull();
  });

  // Critical fix: while the real rows haven't arrived yet (pending fetch),
  // Save must be gated -- otherwise a click PUTs the still-blank editor
  // state and the backend deletes every stored row.
  it("gates the budgets Save button and shows a loading placeholder before real rows arrive", () => {
    renderDetail({ budgetsLoaded: false });
    expect(screen.getByText("Loading budgets…")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Save Budgets" })).toBeDisabled();
  });

  it("shows the loaded rows and enables Save once budgetsLoaded flips true", () => {
    renderDetail({
      budgetsLoaded: true,
      budgets: [{ classLevel: 4, cantripsKnown: 1, spellsKnown: null }],
    });
    expect(screen.queryByText("Loading budgets…")).toBeNull();
    expect(screen.getByLabelText("Level 4 cantrips")).toHaveValue(1);
    expect(screen.getByRole("button", { name: "Save Budgets" })).not.toBeDisabled();
  });

  // Critical fix: a failed load must not silently re-enable saving with
  // blank rows -- Save stays disabled and the DM sees why, with a retry.
  it("keeps Save disabled and shows the error with a retry action when the load failed", () => {
    const props = renderDetail({
      budgetsLoaded: false,
      budgetsError: "Failed to load spell budgets.",
    });
    expect(screen.getByText("Failed to load spell budgets.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Save Budgets" })).toBeDisabled();
    fireEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(props.onRetryLoadBudgets).toHaveBeenCalled();
  });

  it("does not offer First class only on a subclass feature's proficiency grant (A11)", () => {
    const subclass = sub({});
    subclass.features[0].passives = [
      { id: 50, name: "Static", description: "Zap.", requiresAttunement: false, effects: [] },
    ];
    renderDetail({ subclass });
    fireEvent.click(screen.getByText("Level 3 — Storm Aura"));
    fireEvent.click(screen.getByRole("button", { name: "+ Add Effect to Static" }));
    fireEvent.change(screen.getByLabelText("Effect type"), { target: { value: "PROFICIENCY" } });
    expect(screen.getByLabelText("Category")).toBeInTheDocument();
    expect(screen.queryByLabelText(/First class only/)).not.toBeInTheDocument();
  });
});
