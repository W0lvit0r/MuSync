import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import DmSpaceClassesView from "./DmSpaceClassesView";
import { loadAuthData } from "@/utils/storage";
import * as classesService from "@/services/classesService";

vi.mock("@/utils/storage");
vi.mock("@/services/classesService", async (importOriginal) => {
  const actual =
    await importOriginal<typeof import("@/services/classesService")>();
  return { ...actual, getClasses: vi.fn() };
});

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "dm", jwt: "token" });
  vi.mocked(classesService.getClasses).mockResolvedValue([
    {
      id: 1,
      campaignId: 7,
      name: "Barbarian",
      casterProgression: null,
      hitDie: null,
      mainAbilities: [],
      replacesClassId: null,
      budgets: [],
      features: [],
    },
  ]);
});

describe("DmSpaceClassesView", () => {
  it("renders the class list and an empty detail state", async () => {
    render(
      <MemoryRouter initialEntries={["/dm-space/7/1/classes"]}>
        <Routes>
          <Route path="/dm-space/:campaignId/:isOwner/classes" element={<DmSpaceClassesView />} />
        </Routes>
      </MemoryRouter>,
    );

    expect(await screen.findByText("Barbarian")).toBeInTheDocument();
    expect(screen.getByText(/select a class/i)).toBeInTheDocument();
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
