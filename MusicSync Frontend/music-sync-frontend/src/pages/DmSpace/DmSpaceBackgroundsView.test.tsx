import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import DmSpaceBackgroundsView from "./DmSpaceBackgroundsView";
import { useBackgroundsData, UseBackgroundsDataResult, BackgroundTreeApi } from "@/hooks/useBackgroundsData";
import { BackgroundDTO, BackgroundSummaryDTO } from "@/types/BackgroundsTypes";

vi.mock("@/hooks/useBackgroundsData", () => ({
  useBackgroundsData: vi.fn(),
}));
vi.mock("@/services/characterSheetService", () => ({
  getProficiencyLabels: vi.fn().mockResolvedValue({
    armorProficiencies: {},
    weaponProficiencies: {},
    toolProficiencies: {},
    languages: {},
  }),
}));

const LIST: BackgroundSummaryDTO[] = [
  { id: 1, name: "Acolyte", global: true },
  { id: 3, name: "Soldier (Nox)", global: false },
];

const SOLDIER: BackgroundDTO = {
  id: 3, campaignId: 7, global: false, name: "Soldier (Nox)", description: null, gold: 10,
  features: [], equipment: [],
};

const BASE: UseBackgroundsDataResult = {
  backgrounds: [],
  loading: false,
  error: null,
  selected: null,
  selectedLoading: false,
  selectedError: null,
  selectBackground: vi.fn(),
  createBackground: vi.fn(),
  updateBackground: vi.fn(),
  deleteBackground: vi.fn(),
  treeApiFor: () => ({}) as BackgroundTreeApi,
  items: [],
  itemsError: null,
  proficiencyLabels: null,
  skillDefinitions: [],
  spells: [],
  referenceError: null,
};

function renderAt(url: string) {
  render(
    <MemoryRouter initialEntries={[url]}>
      <Routes>
        <Route path="/dm-space/:campaignId/:isOwner/backgrounds" element={<DmSpaceBackgroundsView />} />
        <Route path="/dm-space/:campaignId/:isOwner" element={<div>DM-Space page</div>} />
        <Route path="/homepage/:campaignId/:isOwner" element={<div>Homepage</div>} />
      </Routes>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(useBackgroundsData).mockReturnValue(BASE);
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("DmSpaceBackgroundsView", () => {
  it("redirects a non-owner to the Homepage", () => {
    renderAt("/dm-space/7/0/backgrounds");
    expect(screen.getByText("Homepage")).toBeInTheDocument();
  });

  it("lists the backgrounds and selects one", () => {
    const selectBackground = vi.fn().mockResolvedValue(undefined);
    vi.mocked(useBackgroundsData).mockReturnValue({ ...BASE, backgrounds: LIST, selectBackground });
    renderAt("/dm-space/7/1/backgrounds");

    expect(screen.getByRole("button", { name: "Acolyte" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Soldier (Nox)" }));

    expect(selectBackground).toHaveBeenCalledWith(3);
  });

  it("creates a background with a name", async () => {
    const createBackground = vi.fn().mockResolvedValue(SOLDIER);
    vi.mocked(useBackgroundsData).mockReturnValue({ ...BASE, backgrounds: LIST, createBackground });
    renderAt("/dm-space/7/1/backgrounds");

    fireEvent.click(screen.getByRole("button", { name: "+ Create Background" }));
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Soldier (Nox)" } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    await waitFor(() =>
      expect(createBackground).toHaveBeenCalledWith({ name: "Soldier (Nox)", description: null, gold: 0, equipment: [] }),
    );
  });

  it("shows the conflict message in the create dialog", async () => {
    const message = "Acolyte is an SRD background; use a different name, e.g. 'Acolyte (Homebrew)'";
    const createBackground = vi.fn().mockRejectedValue(new Error(message));
    vi.mocked(useBackgroundsData).mockReturnValue({ ...BASE, backgrounds: LIST, createBackground });
    renderAt("/dm-space/7/1/backgrounds");

    fireEvent.click(screen.getByRole("button", { name: "+ Create Background" }));
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Acolyte" } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    expect(await screen.findByText(message)).toBeInTheDocument();
  });

  it("asks before deleting", async () => {
    const deleteBackground = vi.fn().mockResolvedValue(undefined);
    vi.mocked(useBackgroundsData).mockReturnValue({ ...BASE, backgrounds: LIST, selected: SOLDIER, deleteBackground });
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    renderAt("/dm-space/7/1/backgrounds");

    fireEvent.click(screen.getByRole("button", { name: "Delete background" }));
    expect(deleteBackground).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole("button", { name: "Delete background" }));
    await waitFor(() => expect(deleteBackground).toHaveBeenCalledWith(3));
    expect(confirm).toHaveBeenCalledTimes(2);
  });

  it("saves the selected background through the hook", async () => {
    const updateBackground = vi.fn().mockResolvedValue(undefined);
    vi.mocked(useBackgroundsData).mockReturnValue({ ...BASE, backgrounds: LIST, selected: SOLDIER, updateBackground });
    renderAt("/dm-space/7/1/backgrounds");

    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    await waitFor(() =>
      expect(updateBackground).toHaveBeenCalledWith(3, { name: "Soldier (Nox)", description: null, gold: 10, equipment: [] }),
    );
  });

  it("shows a failed detail load inline", () => {
    vi.mocked(useBackgroundsData).mockReturnValue({ ...BASE, backgrounds: LIST, selectedError: "Failed to load background." });
    renderAt("/dm-space/7/1/backgrounds");
    expect(screen.getByText("Failed to load background.")).toBeInTheDocument();
  });
});
