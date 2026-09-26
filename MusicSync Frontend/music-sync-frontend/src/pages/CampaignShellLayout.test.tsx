import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, fireEvent } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import CampaignShellLayout from "./CampaignShellLayout";

const navigateMock = vi.fn();

vi.mock("react-router-dom", async () => {
  const actual = await vi.importActual<typeof import("react-router-dom")>(
    "react-router-dom",
  );
  return { ...actual, useNavigate: () => navigateMock };
});

vi.mock("@/context/CampaignSocketContext", () => ({
  CampaignSocketProvider: ({ children }: { children: React.ReactNode }) =>
    children,
}));

beforeEach(() => {
  navigateMock.mockClear();
});

function renderLayout(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route
          path="/inventory/:campaignId/:isOwner"
          element={<CampaignShellLayout auth={{ id: 1 }} />}
        >
          <Route index element={<div>Inventory page</div>} />
        </Route>
      </Routes>
    </MemoryRouter>,
  );
}

describe("CampaignShellLayout Ctrl+N shortcut", () => {
  it("navigates to the Notes view and prevents the browser default", () => {
    renderLayout("/inventory/7/1");

    const event = new KeyboardEvent("keydown", {
      key: "n",
      ctrlKey: true,
      bubbles: true,
      cancelable: true,
    });
    const preventDefaultSpy = vi.spyOn(event, "preventDefault");
    fireEvent(window, event);

    expect(preventDefaultSpy).toHaveBeenCalled();
    expect(navigateMock).toHaveBeenCalledWith("/notes/7/1");
  });

  it("ignores plain 'n' without Ctrl", () => {
    renderLayout("/inventory/7/1");

    fireEvent.keyDown(window, { key: "n", ctrlKey: false });

    expect(navigateMock).not.toHaveBeenCalled();
  });
});
