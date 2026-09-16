import { describe, it, expect, vi, beforeEach } from "vitest";
import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import SpellListsTab from "./SpellListsTab";
import * as spellsService from "@/services/spellsService";
import * as classesService from "@/services/classesService";
import { loadAuthData } from "@/utils/storage";
import { SpellListDTO } from "@/types/SpellsTypes";
import { makePage, makeSpell } from "@/test/spellFixtures";

vi.mock("@/services/spellsService");
vi.mock("@/services/classesService", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/services/classesService")>();
  return { ...actual, getClasses: vi.fn() };
});
vi.mock("@/utils/storage");

const WIZARD: SpellListDTO = {
  id: 1,
  campaignId: 7,
  name: "Wizard List",
  globalClasses: [],
  homebrewClasses: [],
  spells: [{ id: 42, name: "Fireball" }],
};
const CLERIC: SpellListDTO = { ...WIZARD, id: 2, name: "Cleric List", spells: [] };

async function renderTab(onDirtyChange = vi.fn()) {
  render(<SpellListsTab campaignId={7} onDirtyChange={onDirtyChange} />);
  await screen.findByText("Wizard List");
  return onDirtyChange;
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.restoreAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "dm", jwt: "token" });
  vi.mocked(spellsService.getSpellLists).mockResolvedValue([WIZARD, CLERIC]);
  vi.mocked(classesService.getClasses).mockResolvedValue([]);
  vi.mocked(spellsService.searchSpells).mockResolvedValue(
    makePage([makeSpell(), makeSpell({ id: 43, name: "Shield", level: 1 })]),
  );
});

describe("SpellListsTab", () => {
  it("adds a spell to the selected list and saves it", async () => {
    const onDirtyChange = await renderTab();
    expect(screen.getByText("Select or create a spell list.")).toBeInTheDocument();

    fireEvent.click(screen.getByText("Wizard List"));
    fireEvent.click(await screen.findByRole("button", { name: "Add Shield" }));
    expect(onDirtyChange).toHaveBeenLastCalledWith(true);

    vi.mocked(spellsService.setSpellListSpells).mockResolvedValue({
      ...WIZARD,
      spells: [...WIZARD.spells, { id: 43, name: "Shield" }],
    });
    vi.mocked(spellsService.getSpellLists).mockResolvedValue([
      { ...WIZARD, spells: [...WIZARD.spells, { id: 43, name: "Shield" }] },
      CLERIC,
    ]);
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    await waitFor(() => expect(screen.queryByText("Unsaved changes")).not.toBeInTheDocument());
    expect(spellsService.setSpellListSpells).toHaveBeenCalledWith(7, 5, 1, [42, 43]);
    expect(spellsService.setSpellListClasses).not.toHaveBeenCalled();
    expect(onDirtyChange).toHaveBeenLastCalledWith(false);
  });

  it("asks before switching lists with unsaved changes", async () => {
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    await renderTab();
    fireEvent.click(screen.getByText("Wizard List"));
    fireEvent.click(await screen.findByRole("button", { name: "Remove Fireball" }));

    fireEvent.click(screen.getByText("Cleric List"));
    expect(confirm).toHaveBeenCalledWith("Discard unsaved changes?");
    expect(screen.getByRole("heading", { name: "Wizard List" })).toBeInTheDocument();

    fireEvent.click(screen.getByText("Cleric List"));
    expect(screen.getByRole("heading", { name: "Cleric List" })).toBeInTheDocument();
    expect(screen.queryByText("Unsaved changes")).not.toBeInTheDocument();
  });

  it("keeps the selected list locked while a save is in flight", async () => {
    const confirm = vi.spyOn(window, "confirm");
    let resolveSave: ((value: SpellListDTO) => void) | undefined;
    vi.mocked(spellsService.setSpellListSpells).mockReturnValue(
      new Promise<SpellListDTO>((resolve) => {
        resolveSave = resolve;
      }),
    );
    await renderTab();

    fireEvent.click(screen.getByText("Wizard List"));
    fireEvent.click(await screen.findByRole("button", { name: "Remove Fireball" }));
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    fireEvent.click(screen.getByText("Cleric List"));
    expect(confirm).not.toHaveBeenCalled();
    expect(screen.getByRole("heading", { name: "Wizard List" })).toBeInTheDocument();

    vi.mocked(spellsService.getSpellLists).mockResolvedValue([{ ...WIZARD, spells: [] }, CLERIC]);
    await act(async () => {
      resolveSave?.({ ...WIZARD, spells: [] });
    });
    await waitFor(() => expect(screen.queryByText("Unsaved changes")).not.toBeInTheDocument());
  });

  it("switches lists without asking when nothing changed", async () => {
    const confirm = vi.spyOn(window, "confirm");
    await renderTab();

    fireEvent.click(screen.getByText("Wizard List"));
    fireEvent.click(screen.getByText("Cleric List"));

    expect(confirm).not.toHaveBeenCalled();
    expect(screen.getByRole("heading", { name: "Cleric List" })).toBeInTheDocument();
  });

  it("refuses to create a list while changes are unsaved and the DM cancels", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(false);
    await renderTab();
    fireEvent.click(screen.getByText("Wizard List"));
    fireEvent.click(await screen.findByRole("button", { name: "Remove Fireball" }));

    fireEvent.click(screen.getByRole("button", { name: "+ New Spell List" }));
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Druid List" } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    expect(await screen.findByText("Save or discard your changes first.")).toBeInTheDocument();
    expect(spellsService.createSpellList).not.toHaveBeenCalled();
  });

  it("shows the load error", async () => {
    vi.mocked(spellsService.getSpellLists).mockRejectedValue(new Error("boom"));
    render(<SpellListsTab campaignId={7} onDirtyChange={vi.fn()} />);

    expect(await screen.findByText("Failed to load spell lists.")).toBeInTheDocument();
  });
});
