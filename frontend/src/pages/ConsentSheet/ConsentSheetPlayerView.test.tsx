import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import ConsentSheetPlayerView from "./ConsentSheetPlayerView";
import { useConsentSheetPlayerData } from "@/hooks/useConsentSheetPlayerData";
import { ConsentSheetEntryDTO } from "@/types/ConsentSheetTypes";

vi.mock("@/hooks/useConsentSheetPlayerData");

function entry(overrides: Partial<ConsentSheetEntryDTO>): ConsentSheetEntryDTO {
  return {
    topicId: 1,
    topicName: "Blood",
    description: "desc",
    color: null,
    ...overrides,
  };
}

function hookResult(
  overrides: Partial<ReturnType<typeof useConsentSheetPlayerData>> = {},
): ReturnType<typeof useConsentSheetPlayerData> {
  return {
    entries: [],
    loading: false,
    error: null,
    saving: false,
    saveError: null,
    saveSuccess: false,
    selectColor: vi.fn(),
    save: vi.fn(),
    ...overrides,
  };
}

function renderView() {
  return render(
    <MemoryRouter>
      <ConsentSheetPlayerView campaignId={7} isOwner="0" />
    </MemoryRouter>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
});

describe("ConsentSheetPlayerView", () => {
  it("renders one row per campaign topic", () => {
    vi.mocked(useConsentSheetPlayerData).mockReturnValue(
      hookResult({
        entries: [
          entry({ topicId: 10, topicName: "Blood" }),
          entry({ topicId: 11, topicName: "Clowns", description: null }),
        ],
      }),
    );

    renderView();

    expect(screen.getByText("Blood")).toBeInTheDocument();
    expect(screen.getByText("Clowns")).toBeInTheDocument();
  });

  it("renders a topic with no description without an empty paragraph", () => {
    vi.mocked(useConsentSheetPlayerData).mockReturnValue(
      hookResult({
        entries: [entry({ topicId: 11, topicName: "Clowns", description: null })],
      }),
    );

    const { container } = renderView();

    expect(screen.getByText("Clowns")).toBeInTheDocument();
    // The name is the only paragraph in the row's label block; a null
    // description must not leave a stray empty <p> behind it.
    const emptyParagraphs = Array.from(container.querySelectorAll("p")).filter(
      (p) => p.textContent === "",
    );
    expect(emptyParagraphs).toHaveLength(0);
  });

  it("shows an empty state and no Save button when the DM deleted every topic", () => {
    vi.mocked(useConsentSheetPlayerData).mockReturnValue(
      hookResult({ entries: [] }),
    );

    renderView();

    expect(screen.getByText(/no topics/i)).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: /save/i }),
    ).not.toBeInTheDocument();
  });

  it("still offers Save when there is at least one topic", () => {
    vi.mocked(useConsentSheetPlayerData).mockReturnValue(
      hookResult({ entries: [entry({ topicId: 10 })] }),
    );

    renderView();

    expect(screen.getByRole("button", { name: /save/i })).toBeInTheDocument();
  });

  it("shows the loading state before entries arrive", () => {
    vi.mocked(useConsentSheetPlayerData).mockReturnValue(
      hookResult({ loading: true }),
    );

    renderView();

    expect(screen.getByText(/loading/i)).toBeInTheDocument();
    expect(screen.queryByText(/no topics/i)).not.toBeInTheDocument();
  });
});
