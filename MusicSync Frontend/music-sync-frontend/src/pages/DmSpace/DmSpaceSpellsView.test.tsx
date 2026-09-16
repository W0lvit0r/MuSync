import { describe, it, expect, vi, beforeEach } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes, useLocation } from "react-router-dom";
import DmSpaceSpellsView from "./DmSpaceSpellsView";

vi.mock("./Spells/SpellsTab", () => ({
  default: ({ campaignId }: { campaignId: number }) => <div>Spells tab for {campaignId}</div>,
}));
vi.mock("./Spells/SpellListsTab", () => ({
  default: ({ onDirtyChange }: { onDirtyChange: (dirty: boolean) => void }) => (
    <button onClick={() => onDirtyChange(true)}>Make dirty</button>
  ),
}));

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location">{location.pathname + location.search}</div>;
}

function renderView(initialEntry: string) {
  return render(
    <MemoryRouter initialEntries={[initialEntry]}>
      <Routes>
        <Route
          path="/dm-space/:campaignId/:isOwner/spells"
          element={
            <>
              <DmSpaceSpellsView />
              <LocationProbe />
            </>
          }
        />
        <Route path="/dm-space/:campaignId/:isOwner" element={<div>DM-Space hub</div>} />
        <Route path="/homepage/:campaignId/:isOwner" element={<div>Homepage</div>} />
      </Routes>
    </MemoryRouter>,
  );
}

function tab(name: string) {
  return screen.getByRole("tab", { name });
}

beforeEach(() => {
  vi.restoreAllMocks();
});

describe("DmSpaceSpellsView", () => {
  it("opens the Spells tab by default", () => {
    renderView("/dm-space/7/1/spells");

    expect(screen.getByText("Spells tab for 7")).toBeInTheDocument();
    expect(tab("Spells")).toHaveAttribute("aria-selected", "true");
    expect(tab("Spell Lists")).toHaveAttribute("aria-selected", "false");
  });

  it("opens the tab named in the query string", () => {
    renderView("/dm-space/7/1/spells?tab=lists");

    expect(screen.getByRole("button", { name: "Make dirty" })).toBeInTheDocument();
    expect(tab("Spell Lists")).toHaveAttribute("aria-selected", "true");
  });

  it("switches tabs through the query string", () => {
    renderView("/dm-space/7/1/spells");

    fireEvent.click(tab("Spell Lists"));

    expect(screen.getByTestId("location")).toHaveTextContent("/dm-space/7/1/spells?tab=lists");
    expect(screen.getByRole("button", { name: "Make dirty" })).toBeInTheDocument();
  });

  it("asks before leaving the Spell Lists tab with unsaved changes", () => {
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    renderView("/dm-space/7/1/spells?tab=lists");
    fireEvent.click(screen.getByRole("button", { name: "Make dirty" }));

    fireEvent.click(tab("Spells"));
    expect(confirm).toHaveBeenCalledWith("Discard unsaved changes?");
    expect(tab("Spell Lists")).toHaveAttribute("aria-selected", "true");

    fireEvent.click(tab("Spells"));
    expect(screen.getByText("Spells tab for 7")).toBeInTheDocument();

    fireEvent.click(tab("Spell Lists"));
    expect(confirm).toHaveBeenCalledTimes(2);
  });

  it("asks before going back with unsaved changes", () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    renderView("/dm-space/7/1/spells?tab=lists");
    fireEvent.click(screen.getByRole("button", { name: "Make dirty" }));

    fireEvent.click(screen.getByRole("button", { name: "Back" }));

    expect(window.confirm).toHaveBeenCalledWith("Discard unsaved changes?");
    expect(screen.getByText("DM-Space hub")).toBeInTheDocument();
  });

  it("goes back without asking when nothing changed", () => {
    const confirm = vi.spyOn(window, "confirm");
    renderView("/dm-space/7/1/spells");

    fireEvent.click(screen.getByRole("button", { name: "Back" }));

    expect(confirm).not.toHaveBeenCalled();
    expect(screen.getByText("DM-Space hub")).toBeInTheDocument();
  });

  it("blocks page unload only while there are unsaved changes", () => {
    renderView("/dm-space/7/1/spells?tab=lists");
    const clean = new Event("beforeunload", { cancelable: true });
    window.dispatchEvent(clean);
    expect(clean.defaultPrevented).toBe(false);

    fireEvent.click(screen.getByRole("button", { name: "Make dirty" }));
    const dirty = new Event("beforeunload", { cancelable: true });
    window.dispatchEvent(dirty);
    expect(dirty.defaultPrevented).toBe(true);
  });

  it("redirects a non-owner to the Homepage", () => {
    renderView("/dm-space/7/0/spells");

    expect(screen.getByText("Homepage")).toBeInTheDocument();
  });
});
