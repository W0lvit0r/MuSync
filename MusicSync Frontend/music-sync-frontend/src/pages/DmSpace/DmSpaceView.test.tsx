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

  it("renders an enabled Subclasses tile in place of the placeholder and navigates to it", () => {
    render(
      <MemoryRouter initialEntries={["/dm-space/7/1"]}>
        <Routes>
          <Route path="/dm-space/:campaignId/:isOwner" element={<DmSpaceView />} />
          <Route
            path="/dm-space/7/1/subclasses"
            element={<div>Subclasses page</div>}
          />
        </Routes>
      </MemoryRouter>,
    );

    expect(screen.queryByText("folgt")).toBeNull();
    const tile = screen.getByRole("button", { name: "Subclasses" });
    expect(tile).toBeEnabled();
    fireEvent.click(tile);
    expect(screen.getByText("Subclasses page")).toBeInTheDocument();
  });

  it("renders a Species tile that navigates to the species view", () => {
    render(
      <MemoryRouter initialEntries={["/dm-space/7/1"]}>
        <Routes>
          <Route path="/dm-space/:campaignId/:isOwner" element={<DmSpaceView />} />
          <Route
            path="/dm-space/7/1/species"
            element={<div>Species page</div>}
          />
        </Routes>
      </MemoryRouter>,
    );

    const tile = screen.getByRole("button", { name: "Species" });
    expect(tile).toBeEnabled();
    fireEvent.click(tile);
    expect(screen.getByText("Species page")).toBeInTheDocument();
  });

  it("renders a Feats tile that navigates to the feats view", () => {
    render(
      <MemoryRouter initialEntries={["/dm-space/7/1"]}>
        <Routes>
          <Route path="/dm-space/:campaignId/:isOwner" element={<DmSpaceView />} />
          <Route path="/dm-space/7/1/feats" element={<div>Feats page</div>} />
        </Routes>
      </MemoryRouter>,
    );

    const tile = screen.getByRole("button", { name: "Feats" });
    expect(tile).toBeEnabled();
    fireEvent.click(tile);
    expect(screen.getByText("Feats page")).toBeInTheDocument();
  });
});

describe("DmSpaceView backgrounds tile", () => {
  it("renders a Backgrounds tile that navigates to the backgrounds view", () => {
    render(
      <MemoryRouter initialEntries={["/dm-space/7/1"]}>
        <Routes>
          <Route path="/dm-space/:campaignId/:isOwner" element={<DmSpaceView />} />
          <Route path="/dm-space/7/1/backgrounds" element={<div>Backgrounds page</div>} />
        </Routes>
      </MemoryRouter>,
    );

    const tile = screen.getByRole("button", { name: "Backgrounds" });
    expect(tile).toBeEnabled();
    fireEvent.click(tile);
    expect(screen.getByText("Backgrounds page")).toBeInTheDocument();
  });
});
