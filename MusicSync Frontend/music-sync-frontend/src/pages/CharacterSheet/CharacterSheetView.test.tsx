// src/pages/CharacterSheet/CharacterSheetView.test.tsx
import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import CharacterSheetView from "./CharacterSheetView";
import * as useCharacterSheetDataModule from "@/hooks/useCharacterSheetData";

vi.mock("@/hooks/useCharacterSheetData");

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route
          path="/charactersheet/:campaignId/:isOwner"
          element={<CharacterSheetView />}
        />
        <Route
          path="/homepage/:campaignId/:isOwner"
          element={<div>Homepage</div>}
        />
      </Routes>
    </MemoryRouter>,
  );
}

function mockHook(
  overrides: Partial<
    ReturnType<typeof useCharacterSheetDataModule.useCharacterSheetData>
  >,
) {
  vi.mocked(useCharacterSheetDataModule.useCharacterSheetData).mockReturnValue(
    {
      character: null,
      loading: false,
      error: null,
      importing: false,
      importError: null,
      importCharacter: vi.fn(),
      ...overrides,
    },
  );
}

describe("CharacterSheetView", () => {
  it("shows a loading state", () => {
    mockHook({ loading: true });
    renderAt("/charactersheet/7/1");
    expect(screen.getByText("Loading...")).toBeInTheDocument();
  });

  it("shows an error state", () => {
    mockHook({ error: "Failed to load character." });
    renderAt("/charactersheet/7/1");
    expect(screen.getByText("Failed to load character.")).toBeInTheDocument();
  });

  it("shows the import panel when there is no character yet", () => {
    mockHook({ character: null });
    renderAt("/charactersheet/7/1");
    expect(
      screen.getByText(/Import a D&D Beyond PDF export/i),
    ).toBeInTheDocument();
  });

  it("shows the loaded character's name and species", () => {
    mockHook({
      character: {
        id: 1,
        name: "Gordon Tumbleweed",
        species: "Lightfoot Halfling",
      } as any,
    });
    renderAt("/charactersheet/7/1");
    expect(
      screen.getByText("Gordon Tumbleweed — Lightfoot Halfling"),
    ).toBeInTheDocument();
  });

  it("navigates back to the homepage", () => {
    mockHook({ character: null });
    renderAt("/charactersheet/7/1");
    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(screen.getByText("Homepage")).toBeInTheDocument();
  });
});
