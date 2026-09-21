import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import DmSpaceClassesView from "./DmSpaceClassesView";
import { loadAuthData } from "@/utils/storage";
import * as classesService from "@/services/classesService";
import { ClassDTO } from "@/types/ClassesTypes";

vi.mock("@/utils/storage");
vi.mock("@/services/classesService", async (importOriginal) => {
  const actual =
    await importOriginal<typeof import("@/services/classesService")>();
  return { ...actual, getClasses: vi.fn(), setClassBudgets: vi.fn() };
});

function cls(overrides: Partial<ClassDTO>): ClassDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Barbarian",
    casterProgression: null,
    hitDie: null,
    mainAbilities: [],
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
