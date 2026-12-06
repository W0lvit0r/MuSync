import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import DmSpaceSubclassesView from "./DmSpaceSubclassesView";
import { useSubclassesData, UseSubclassesDataResult } from "@/hooks/useSubclassesData";
import { SubclassDTO, SubclassGroupDTO } from "@/types/ClassesTypes";

vi.mock("@/hooks/useSubclassesData", () => ({
  useSubclassesData: vi.fn(),
}));

function sub(overrides: Partial<SubclassDTO>): SubclassDTO {
  return {
    id: 4,
    classId: 3,
    className: "Barbarian",
    campaignId: 7,
    name: "Path of the Storm",
    inherited: false,
    features: [],
    ...overrides,
  };
}

const GROUPS: SubclassGroupDTO[] = [
  {
    classId: 3,
    className: "Barbarian",
    classCampaignId: null,
    selectionFeatureName: "Primal Path",
    selectionLevel: 3,
    subclasses: [sub({})],
  },
  {
    classId: 5,
    className: "Wizard",
    classCampaignId: null,
    selectionFeatureName: "Arcane Tradition",
    selectionLevel: 2,
    subclasses: [sub({ id: 8, classId: 5, className: "Wizard", name: "School of Storms" })],
  },
  {
    classId: 9,
    className: "Barbarian (Homebrew)",
    classCampaignId: 7,
    selectionFeatureName: "Wild Path",
    selectionLevel: 3,
    subclasses: [sub({ inherited: true })],
  },
];

function hookResult(overrides: Partial<UseSubclassesDataResult> = {}): UseSubclassesDataResult {
  const noop = vi.fn().mockResolvedValue(undefined);
  return {
    groups: GROUPS,
    loading: false,
    error: null,
    reload: noop,
    createSubclass: vi.fn(),
    renameSubclass: noop,
    deleteSubclass: noop,
    treeApiFor: () => ({
      createFeature: noop,
      updateFeature: noop,
      deleteFeature: noop,
      createOption: noop,
      createAction: noop,
      updateAction: noop,
      deleteAction: noop,
      createPassive: noop,
      updatePassive: noop,
      deletePassive: noop,
      createEffect: noop,
      updateEffect: noop,
      deleteEffect: noop,
    }),
    skillDefinitions: [],
    spells: [],
    spellClasses: [],
    referenceError: null,
    setCasterProgression: noop,
    clearCasterProgression: noop,
    setSpellcastingAbility: noop,
    setSpellListClass: noop,
    subclassBudgets: {},
    subclassBudgetsError: {},
    loadSubclassBudgets: noop,
    setSubclassBudgets: noop,
    ...overrides,
  };
}

function renderView(url: string) {
  render(
    <MemoryRouter initialEntries={[url]}>
      <Routes>
        <Route path="/dm-space/:campaignId/:isOwner/subclasses" element={<DmSpaceSubclassesView />} />
        <Route path="/dm-space/:campaignId/:isOwner" element={<div>DM-Space page</div>} />
        <Route path="/homepage/:campaignId/:isOwner" element={<div>Homepage</div>} />
      </Routes>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(useSubclassesData).mockReturnValue(hookResult());
});

describe("DmSpaceSubclassesView", () => {
  it("renders every group", () => {
    renderView("/dm-space/7/1/subclasses");
    expect(screen.getByRole("heading", { name: "Subclasses" })).toBeInTheDocument();
    expect(screen.getByText("Barbarian · Primal Path (level 3)")).toBeInTheDocument();
    expect(screen.getByText("Wizard · Arcane Tradition (level 2)")).toBeInTheDocument();
    expect(screen.getByText("Barbarian (Homebrew) · Wild Path (level 3)")).toBeInTheDocument();
    expect(useSubclassesData).toHaveBeenCalledWith(7);
  });

  it("filters by ?classId= and clears the filter with Show all classes", () => {
    renderView("/dm-space/7/1/subclasses?classId=3");
    expect(screen.getByText("Barbarian · Primal Path (level 3)")).toBeInTheDocument();
    expect(screen.queryByText("Wizard · Arcane Tradition (level 2)")).toBeNull();
    expect(screen.queryByText("Barbarian (Homebrew) · Wild Path (level 3)")).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "Show all classes" }));
    expect(screen.getByText("Wizard · Arcane Tradition (level 2)")).toBeInTheDocument();
  });

  it("shows the selected occurrence of a subclass with its own read-only state", () => {
    renderView("/dm-space/7/1/subclasses");
    const storms = screen.getAllByRole("button", { name: /Path of the Storm/ });

    fireEvent.click(storms[0]);
    expect(screen.getByLabelText("Subclass name")).toHaveValue("Path of the Storm");

    fireEvent.click(storms[1]);
    expect(screen.getByText("Inherited from Barbarian (read-only)")).toBeInTheDocument();
    expect(screen.queryByLabelText("Subclass name")).toBeNull();
  });

  it("creates a subclass and selects it", async () => {
    const created = sub({ id: 12, name: "Path of the Zealot" });
    const groupsAfter = GROUPS.map((g) =>
      g.classId === 3 ? { ...g, subclasses: [...g.subclasses, created] } : g,
    );
    let current = hookResult();
    const createSubclass = vi.fn().mockImplementation(async () => {
      current = hookResult({ groups: groupsAfter, createSubclass });
      return created;
    });
    current = hookResult({ createSubclass });
    vi.mocked(useSubclassesData).mockImplementation(() => current);

    renderView("/dm-space/7/1/subclasses?classId=3");
    fireEvent.click(screen.getByRole("button", { name: "+ Create Subclass" }));
    expect(screen.getByRole("combobox", { name: "Class" })).toHaveValue("3");
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Path of the Zealot" } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    await waitFor(() =>
      expect(screen.getByLabelText("Subclass name")).toHaveValue("Path of the Zealot"),
    );
    expect(createSubclass).toHaveBeenCalledWith(3, "Path of the Zealot", null);
  });

  it("loads real budgets when selecting an editable subclass, but not a read-only one", () => {
    const loadSubclassBudgets = vi.fn();
    vi.mocked(useSubclassesData).mockReturnValue(hookResult({ loadSubclassBudgets }));
    renderView("/dm-space/7/1/subclasses");
    const storms = screen.getAllByRole("button", { name: /Path of the Storm/ });

    fireEvent.click(storms[0]);
    expect(loadSubclassBudgets).toHaveBeenCalledWith(4);

    loadSubclassBudgets.mockClear();
    fireEvent.click(storms[1]);
    expect(loadSubclassBudgets).not.toHaveBeenCalled();
  });

  it("navigates back to DM-Space", () => {
    renderView("/dm-space/7/1/subclasses");
    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(screen.getByText("DM-Space page")).toBeInTheDocument();
  });

  it("redirects a non-owner to the Homepage", () => {
    renderView("/dm-space/7/0/subclasses");
    expect(screen.getByText("Homepage")).toBeInTheDocument();
  });
});
