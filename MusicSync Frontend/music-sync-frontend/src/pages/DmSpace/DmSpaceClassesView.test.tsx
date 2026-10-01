import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import DmSpaceClassesView from "./DmSpaceClassesView";
import { loadAuthData } from "@/utils/storage";
import * as classesService from "@/services/classesService";
import { useSubclassesData, UseSubclassesDataResult } from "@/hooks/useSubclassesData";
import { ClassDTO } from "@/types/ClassesTypes";

vi.mock("@/utils/storage");
vi.mock("@/services/classesService", async (importOriginal) => {
  const actual =
    await importOriginal<typeof import("@/services/classesService")>();
  return {
    ...actual,
    getClasses: vi.fn(),
    setClassBudgets: vi.fn(),
    copyClass: vi.fn(),
    getClassEntries: vi.fn(),
    createFeature: vi.fn(),
  };
});
// This view takes only the groups side of the hook (reference data off:
// useClassesData already fetches the skills and spells).
vi.mock("@/hooks/useSubclassesData", () => ({ useSubclassesData: vi.fn() }));

function subclassesData(
  overrides: Partial<UseSubclassesDataResult> = {},
): UseSubclassesDataResult {
  return {
    groups: [],
    loading: false,
    error: null,
    reload: vi.fn().mockResolvedValue(undefined),
    createSubclass: vi.fn(),
    renameSubclass: vi.fn(),
    deleteSubclass: vi.fn(),
    treeApiFor: vi.fn(),
    skillDefinitions: [],
    spells: [],
    referenceError: null,
    ...overrides,
  } as unknown as UseSubclassesDataResult;
}

function cls(overrides: Partial<ClassDTO>): ClassDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Barbarian",
    casterProgression: null,
    hitDie: null,
    mainAbilities: [],
    savingThrowProficiencies: [],
    spellcastingAbility: null,
    replacesClassId: null,
    budgets: [],
    features: [],
    ...overrides,
  };
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "dm", jwt: "token" });
  vi.mocked(classesService.getClasses).mockResolvedValue([
    cls({ id: 1, name: "Barbarian" }),
    cls({ id: 2, name: "Cleric", campaignId: null, hitDie: "D8" }),
  ]);
  vi.mocked(classesService.getClassEntries).mockResolvedValue([
    {
      entryId: 40, characterId: 8, characterName: "Tess", entryName: "Cleric",
      level: 3, classId: 2, className: "Cleric",
      subclassId: null, subclassName: null, linkedSubclassName: null,
    },
  ]);
  vi.mocked(useSubclassesData).mockReturnValue(subclassesData());
});

function renderView() {
  render(
    <MemoryRouter initialEntries={["/dm-space/7/1/classes"]}>
      <Routes>
        <Route path="/dm-space/:campaignId/:isOwner/classes" element={<DmSpaceClassesView />} />
      </Routes>
    </MemoryRouter>,
  );
}

describe("DmSpaceClassesView", () => {
  it("renders the class list and an empty detail state", async () => {
    renderView();

    expect(await screen.findByText("Barbarian")).toBeInTheDocument();
    expect(screen.getByText(/select a class/i)).toBeInTheDocument();
  });

  it("shows a selected global class read-only", async () => {
    renderView();
    fireEvent.click(await screen.findByText("Cleric"));

    expect(screen.getByText("Read-only SRD class")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Save Rules" })).toBeNull();
  });

  it("saves a homebrew class's budgets through the budgets endpoint", async () => {
    const rows = [{ classLevel: 1, cantripsKnown: 3, spellsKnown: null }];
    vi.mocked(classesService.setClassBudgets).mockResolvedValue(
      cls({ id: 1, name: "Barbarian", budgets: rows }),
    );
    renderView();
    fireEvent.click(await screen.findByText("Barbarian"));
    fireEvent.change(screen.getByLabelText("Level 1 cantrips"), { target: { value: "3" } });
    fireEvent.click(screen.getByRole("button", { name: "Save Budgets" }));

    await waitFor(() =>
      expect(classesService.setClassBudgets).toHaveBeenCalledWith(7, 5, 1, rows),
    );
  });

  it("selects the copy after copying a global class as homebrew", async () => {
    vi.mocked(classesService.copyClass).mockResolvedValue(
      cls({ id: 9, name: "Cleric (Homebrew)", hitDie: "D8", replacesClassId: 2 }),
    );
    renderView();
    fireEvent.click(await screen.findByText("Cleric"));
    fireEvent.click(screen.getByRole("button", { name: "Copy as homebrew" }));

    expect(
      await screen.findByRole("heading", { name: "Cleric (Homebrew)" }),
    ).toBeInTheDocument();
    expect(classesService.copyClass).toHaveBeenCalledWith(7, 5, 2);
    expect(screen.queryByText("Read-only SRD class")).toBeNull();
    expect(screen.getByLabelText("Replaces SRD class")).toHaveValue("2");
  });

  it("lists the campaign's class entries on the class detail", async () => {
    renderView();
    fireEvent.click(await screen.findByText("Barbarian"));

    expect(await screen.findByText("Tess — Cleric 3 (now: Cleric)")).toBeInTheDocument();
    expect(classesService.getClassEntries).toHaveBeenCalledWith(7, 5);
  });

  it("loads the subclass groups without their reference data", async () => {
    renderView();
    await screen.findByText("Barbarian");
    expect(useSubclassesData).toHaveBeenCalledWith(7, { referenceData: false });
  });

  it("reloads the subclass groups after adding a feature", async () => {
    const reload = vi.fn().mockResolvedValue(undefined);
    vi.mocked(useSubclassesData).mockReturnValue(subclassesData({ reload }));
    vi.mocked(classesService.createFeature).mockResolvedValue(
      cls({
        id: 1,
        features: [
          {
            id: 30, kind: "SUBCLASS_SELECTION", name: "Primal Path", level: 3,
            description: "Choose a path.", maxUses: null, regainAt: null,
            actions: [], passives: [], options: [], pickCounts: [],
          },
        ],
      }),
    );
    renderView();
    fireEvent.click(await screen.findByText("Barbarian"));
    fireEvent.click(screen.getByRole("button", { name: "+ Add Feature" }));
    fireEvent.change(screen.getByLabelText("Kind"), { target: { value: "SUBCLASS_SELECTION" } });
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Primal Path" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "3" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Choose a path." } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    await waitFor(() => expect(classesService.createFeature).toHaveBeenCalled());
    await waitFor(() => expect(reload).toHaveBeenCalled());
  });

  it("reloads the subclass groups after copying a class", async () => {
    const reload = vi.fn().mockResolvedValue(undefined);
    vi.mocked(useSubclassesData).mockReturnValue(subclassesData({ reload }));
    vi.mocked(classesService.copyClass).mockResolvedValue(
      cls({ id: 9, name: "Cleric (Homebrew)", hitDie: "D8", replacesClassId: 2 }),
    );
    renderView();
    fireEvent.click(await screen.findByText("Cleric"));
    fireEvent.click(screen.getByRole("button", { name: "Copy as homebrew" }));

    await screen.findByRole("heading", { name: "Cleric (Homebrew)" });
    await waitFor(() => expect(reload).toHaveBeenCalled());
  });

  it("shows a subclass groups load error in red on the class detail", async () => {
    vi.mocked(useSubclassesData).mockReturnValue(
      subclassesData({ error: "Failed to load subclasses." }),
    );
    renderView();
    fireEvent.click(await screen.findByText("Barbarian"));

    const message = screen.getByText("Failed to load subclasses.");
    expect(message).toHaveClass("text-xs", "text-red-500");
  });

  it("redirects a non-owner to the Homepage", () => {
    render(
      <MemoryRouter initialEntries={["/dm-space/7/0/classes"]}>
        <Routes>
          <Route path="/dm-space/:campaignId/:isOwner/classes" element={<DmSpaceClassesView />} />
          <Route path="/homepage/:campaignId/:isOwner" element={<div>Homepage</div>} />
        </Routes>
      </MemoryRouter>,
    );

    expect(screen.getByText("Homepage")).toBeInTheDocument();
  });
});
