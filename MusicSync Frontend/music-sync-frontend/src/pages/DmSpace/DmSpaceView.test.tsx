import { describe, it, expect } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import DmSpaceView from "./DmSpaceView";

describe("DmSpaceView", () => {
  it("renders the Classes tile and navigates to it when clicked", () => {
    render(
      <MemoryRouter initialEntries={["/dm-space/7/1"]}>
        <Routes>
          <Route path="/dm-space/:campaignId/:isOwner" element={<DmSpaceView />} />
          <Route path="/dm-space/:campaignId/:isOwner/classes" element={<div>Classes page</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole("button", { name: "Classes" }));
    expect(screen.getByText("Classes page")).toBeInTheDocument();
  });

  it("navigates back to the Homepage", () => {
    render(
      <MemoryRouter initialEntries={["/dm-space/7/1"]}>
        <Routes>
          <Route path="/dm-space/:campaignId/:isOwner" element={<DmSpaceView />} />
          <Route path="/homepage/:campaignId/:isOwner" element={<div>Homepage</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(screen.getByText("Homepage")).toBeInTheDocument();
  });

  it("redirects a non-owner to the Homepage", () => {
    render(
      <MemoryRouter initialEntries={["/dm-space/7/0"]}>
        <Routes>
          <Route path="/dm-space/:campaignId/:isOwner" element={<DmSpaceView />} />
          <Route path="/homepage/:campaignId/:isOwner" element={<div>Homepage</div>} />
        </Routes>
      </MemoryRouter>,
    );

    expect(screen.getByText("Homepage")).toBeInTheDocument();
  });

  it("renders the Spells tile and navigates to it when clicked", () => {
    render(
      <MemoryRouter initialEntries={["/dm-space/7/1"]}>
        <Routes>
          <Route path="/dm-space/:campaignId/:isOwner" element={<DmSpaceView />} />
          <Route path="/dm-space/:campaignId/:isOwner/spells" element={<div>Spells page</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole("button", { name: "Spells" }));
    expect(screen.getByText("Spells page")).toBeInTheDocument();
  });
});
