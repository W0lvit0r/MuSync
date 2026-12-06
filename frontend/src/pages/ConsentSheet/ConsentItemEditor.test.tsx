import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import ConsentItemEditor from "./ConsentItemEditor";
import { useConsentItemsData } from "@/hooks/useConsentItemsData";
import { ConsentItemDTO } from "@/types/ConsentSheetTypes";

vi.mock("@/hooks/useConsentItemsData");

function item(overrides: Partial<ConsentItemDTO>): ConsentItemDTO {
  return {
    id: 1,
    name: "Blood",
    description: "desc",
    ordering: 1,
    ...overrides,
  };
}

function hookResult(
  overrides: Partial<ReturnType<typeof useConsentItemsData>> = {},
): ReturnType<typeof useConsentItemsData> {
  return {
    items: [],
    loading: false,
    error: null,
    actionError: null,
    clearActionError: vi.fn(),
    addItem: vi.fn().mockResolvedValue(true),
    renameItem: vi.fn().mockResolvedValue(true),
    removeItem: vi.fn().mockResolvedValue(true),
    ...overrides,
  };
}

beforeEach(() => {
  vi.clearAllMocks();
});

describe("ConsentItemEditor", () => {
  it("lists the campaign's topics", () => {
    vi.mocked(useConsentItemsData).mockReturnValue(
      hookResult({
        items: [item({ id: 10, name: "Blood" }), item({ id: 11, name: "Clowns" })],
      }),
    );

    render(<ConsentItemEditor campaignId={7} onItemsChanged={vi.fn()} />);

    expect(screen.getByText("Blood")).toBeInTheDocument();
    expect(screen.getByText("Clowns")).toBeInTheDocument();
  });

  it("shows an empty state when the DM has deleted everything", () => {
    vi.mocked(useConsentItemsData).mockReturnValue(hookResult({ items: [] }));

    render(<ConsentItemEditor campaignId={7} onItemsChanged={vi.fn()} />);

    expect(screen.getByText(/no topics/i)).toBeInTheDocument();
  });

  it("adds a topic and notifies the parent", async () => {
    const addItem = vi.fn().mockResolvedValue(true);
    const onItemsChanged = vi.fn();
    vi.mocked(useConsentItemsData).mockReturnValue(
      hookResult({ items: [], addItem }),
    );
    render(<ConsentItemEditor campaignId={7} onItemsChanged={onItemsChanged} />);

    await userEvent.click(screen.getByRole("button", { name: /add topic/i }));
    await userEvent.type(screen.getByPlaceholderText(/topic name/i), "Clowns");
    await userEvent.click(screen.getByRole("button", { name: /^add$/i }));

    expect(addItem).toHaveBeenCalledWith("Clowns");
    await waitFor(() => expect(onItemsChanged).toHaveBeenCalled());
  });

  it("keeps the input open and filled when the add is rejected", async () => {
    const addItem = vi.fn().mockResolvedValue(false);
    const onItemsChanged = vi.fn();
    vi.mocked(useConsentItemsData).mockReturnValue(
      hookResult({
        items: [],
        addItem,
        actionError: "a topic with that name already exists in this campaign",
      }),
    );
    render(<ConsentItemEditor campaignId={7} onItemsChanged={onItemsChanged} />);

    await userEvent.click(screen.getByRole("button", { name: /add topic/i }));
    await userEvent.type(screen.getByPlaceholderText(/topic name/i), "Blood");
    await userEvent.click(screen.getByRole("button", { name: /^add$/i }));

    expect(screen.getByPlaceholderText(/topic name/i)).toHaveValue("Blood");
    expect(screen.getByText(/already exists/i)).toBeInTheDocument();
    expect(onItemsChanged).not.toHaveBeenCalled();
  });

  it("renames a topic through the inline editor", async () => {
    const renameItem = vi.fn().mockResolvedValue(true);
    vi.mocked(useConsentItemsData).mockReturnValue(
      hookResult({ items: [item({ id: 10, name: "Blood" })], renameItem }),
    );
    render(<ConsentItemEditor campaignId={7} onItemsChanged={vi.fn()} />);

    await userEvent.click(screen.getByRole("button", { name: /rename Blood/i }));
    const input = screen.getByDisplayValue("Blood");
    await userEvent.clear(input);
    await userEvent.type(input, "Gore{Enter}");

    expect(renameItem).toHaveBeenCalledWith(10, "Gore");
  });

  it("abandons a rename on Escape", async () => {
    const renameItem = vi.fn();
    vi.mocked(useConsentItemsData).mockReturnValue(
      hookResult({ items: [item({ id: 10, name: "Blood" })], renameItem }),
    );
    render(<ConsentItemEditor campaignId={7} onItemsChanged={vi.fn()} />);

    await userEvent.click(screen.getByRole("button", { name: /rename Blood/i }));
    await userEvent.type(screen.getByDisplayValue("Blood"), "{Escape}");

    expect(renameItem).not.toHaveBeenCalled();
    expect(screen.getByText("Blood")).toBeInTheDocument();
  });

  it("asks for confirmation before deleting and says the answers are lost", async () => {
    const removeItem = vi.fn().mockResolvedValue(true);
    vi.mocked(useConsentItemsData).mockReturnValue(
      hookResult({ items: [item({ id: 10, name: "Blood" })], removeItem }),
    );
    render(<ConsentItemEditor campaignId={7} onItemsChanged={vi.fn()} />);

    await userEvent.click(screen.getByRole("button", { name: /delete Blood/i }));

    expect(screen.getByText(/every player's answer/i)).toBeInTheDocument();
    expect(removeItem).not.toHaveBeenCalled();

    await userEvent.click(screen.getByRole("button", { name: /^delete$/i }));

    expect(removeItem).toHaveBeenCalledWith(10);
  });

  it("does not delete when the confirmation is cancelled", async () => {
    const removeItem = vi.fn();
    vi.mocked(useConsentItemsData).mockReturnValue(
      hookResult({ items: [item({ id: 10, name: "Blood" })], removeItem }),
    );
    render(<ConsentItemEditor campaignId={7} onItemsChanged={vi.fn()} />);

    await userEvent.click(screen.getByRole("button", { name: /delete Blood/i }));
    await userEvent.click(screen.getByRole("button", { name: /cancel/i }));

    expect(removeItem).not.toHaveBeenCalled();
  });

  it("surfaces a load error instead of the list", () => {
    vi.mocked(useConsentItemsData).mockReturnValue(
      hookResult({ error: "Failed to load consent topics." }),
    );

    render(<ConsentItemEditor campaignId={7} onItemsChanged={vi.fn()} />);

    expect(screen.getByText("Failed to load consent topics.")).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: /add topic/i }),
    ).not.toBeInTheDocument();
  });
});
