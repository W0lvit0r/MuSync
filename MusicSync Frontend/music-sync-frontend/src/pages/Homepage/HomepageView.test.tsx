import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import HomepageView from "./HomepageView";
import * as CampaignSocketModule from "@/context/CampaignSocketContext";

vi.mock("@/context/CampaignSocketContext");

describe("HomepageView", () => {
  it("navigates to the Notes view when the Notes button is clicked", () => {
    vi.mocked(CampaignSocketModule.useCampaignSocket).mockReturnValue({
      players: [],
      boardMode: "floating",
      setBoardMode: vi.fn(),
    } as any);

    render(
      <MemoryRouter initialEntries={["/homepage/7/1"]}>
        <Routes>
          <Route path="/homepage/:campaignId/:isOwner" element={<HomepageView />} />
          <Route path="/notes/:campaignId/:isOwner" element={<div>Notes page</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole("button", { name: "Notes" }));
    expect(screen.getByText("Notes page")).toBeInTheDocument();
  });

  it("navigates to the Character Sheet view when the Character Sheet button is clicked", () => {
    vi.mocked(CampaignSocketModule.useCampaignSocket).mockReturnValue({
      players: [],
      boardMode: "floating",
      setBoardMode: vi.fn(),
    } as any);

    render(
      <MemoryRouter initialEntries={["/homepage/7/1"]}>
        <Routes>
          <Route path="/homepage/:campaignId/:isOwner" element={<HomepageView />} />
          <Route
            path="/charactersheet/:campaignId/:isOwner"
            element={<div>Character Sheet page</div>}
          />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole("button", { name: "Character Sheet" }));
    expect(screen.getByText("Character Sheet page")).toBeInTheDocument();
  });

  it("shows the DM-Space tile and navigates to it for the owner", () => {
    vi.mocked(CampaignSocketModule.useCampaignSocket).mockReturnValue({
      players: [],
      boardMode: "floating",
      setBoardMode: vi.fn(),
    } as any);

    render(
      <MemoryRouter initialEntries={["/homepage/7/1"]}>
        <Routes>
          <Route path="/homepage/:campaignId/:isOwner" element={<HomepageView />} />
          <Route path="/dm-space/:campaignId/:isOwner" element={<div>DM-Space page</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole("button", { name: "DM-Space" }));
    expect(screen.getByText("DM-Space page")).toBeInTheDocument();
  });

  it("does not show a DM-Space tile for a non-owner", () => {
    vi.mocked(CampaignSocketModule.useCampaignSocket).mockReturnValue({
      players: [],
      boardMode: "floating",
      setBoardMode: vi.fn(),
    } as any);

    render(
      <MemoryRouter initialEntries={["/homepage/7/0"]}>
        <Routes>
          <Route path="/homepage/:campaignId/:isOwner" element={<HomepageView />} />
        </Routes>
      </MemoryRouter>,
    );

    expect(screen.queryByRole("button", { name: "DM-Space" })).toBeNull();
  });
});
