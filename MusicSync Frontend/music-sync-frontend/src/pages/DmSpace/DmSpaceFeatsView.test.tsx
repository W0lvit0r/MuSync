import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import DmSpaceFeatsView from "./DmSpaceFeatsView";
import { useFeatsData, UseFeatsDataResult, FeatTreeApi } from "@/hooks/useFeatsData";
import { FeatDTO, FeatSummaryDTO } from "@/types/FeatsTypes";

vi.mock("@/hooks/useFeatsData", () => ({
  useFeatsData: vi.fn(),
}));

const LIST: FeatSummaryDTO[] = [
  { id: 1, name: "Alert", global: true, repeatable: false },
  { id: 3, name: "Tough (Nox)", global: false, repeatable: false },
];

const TOUGH: FeatDTO = {
  id: 3, campaignId: 7, global: false, name: "Tough (Nox)", description: null, repeatable: false,
  prerequisites: [], features: [],
};

const BASE: UseFeatsDataResult = {
  feats: [],
  loading: false,
  error: null,
  selected: null,
  selectedLoading: false,
  selectedError: null,
  selectFeat: vi.fn(),
  createFeat: vi.fn(),
  updateFeat: vi.fn(),
  deleteFeat: vi.fn(),
  treeApiFor: () => ({}) as FeatTreeApi,
  classes: [],
  proficiencyLabels: null,
  skillDefinitions: [],
  spells: [],
  referenceError: null,
};

function renderAt(url: string) {
  render(
    <MemoryRouter initialEntries={[url]}>
      <Routes>
        <Route path="/dm-space/:campaignId/:isOwner/feats" element={<DmSpaceFeatsView />} />
        <Route path="/dm-space/:campaignId/:isOwner" element={<div>DM-Space page</div>} />
        <Route path="/homepage/:campaignId/:isOwner" element={<div>Homepage</div>} />
      </Routes>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(useFeatsData).mockReturnValue(BASE);
});

describe("DmSpaceFeatsView", () => {
  it("redirects a non-owner to the Homepage", () => {
    renderAt("/dm-space/7/0/feats");
    expect(screen.getByText("Homepage")).toBeInTheDocument();
  });

  it("selects a feat from the list", () => {
    const selectFeat = vi.fn().mockResolvedValue(undefined);
    vi.mocked(useFeatsData).mockReturnValue({ ...BASE, feats: LIST, selectFeat });
    renderAt("/dm-space/7/1/feats");

    fireEvent.click(screen.getByRole("button", { name: "Tough (Nox)" }));

    expect(selectFeat).toHaveBeenCalledWith(3);
  });

  it("saves the selected feat through the hook", async () => {
    const updateFeat = vi.fn().mockResolvedValue(undefined);
    vi.mocked(useFeatsData).mockReturnValue({ ...BASE, feats: LIST, selected: TOUGH, updateFeat });
    renderAt("/dm-space/7/1/feats");

    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    await waitFor(() =>
      expect(updateFeat).toHaveBeenCalledWith(3, expect.objectContaining({ name: "Tough (Nox)", prerequisites: [] })),
    );
  });

  it("shows a failed detail load inline", () => {
    vi.mocked(useFeatsData).mockReturnValue({ ...BASE, feats: LIST, selectedError: "Failed to load feat." });
    renderAt("/dm-space/7/1/feats");
    expect(screen.getByText("Failed to load feat.")).toBeInTheDocument();
  });

  it("creates a feat and shows the server's message inline", async () => {
    const createFeat = vi.fn().mockRejectedValue(new Error("Tough is an SRD feat"));
    vi.mocked(useFeatsData).mockReturnValue({ ...BASE, feats: LIST, createFeat });
    renderAt("/dm-space/7/1/feats");

    fireEvent.click(screen.getByRole("button", { name: "+ Create Feat" }));
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Tough" } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));

    expect(await screen.findByText("Tough is an SRD feat")).toBeInTheDocument();
  });
});
