// src/pages/CharacterSheet/CharacterSheetView.test.tsx
import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import CharacterSheetView from "./CharacterSheetView";
import * as useCharacterSheetDataModule from "@/hooks/useCharacterSheetData";
import { buildCharacterDTO, modified } from "@/test/characterSheetFixtures";

vi.mock("@/hooks/useCharacterSheetData");
// BattleView calls useCharacterActions itself (auth, campaign/inventory
// calls) -- none of that is this file's concern, so it's stubbed out and
// exercised by BattleView's own tests instead.
vi.mock("./BattleView/BattleView", () => ({
  default: () => <div>Battle view</div>,
}));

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
      userId: 5,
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

  it("shows the loaded character's name, species, and class line", () => {
    mockHook({ character: buildCharacterDTO() });
    renderAt("/charactersheet/7/1");
    expect(screen.getByText("Gordon Tumbleweed")).toBeInTheDocument();
    expect(screen.getByText("Lightfoot Halfling")).toBeInTheDocument();
    expect(screen.getByText("Cleric 5")).toBeInTheDocument();
  });

  it("shows the loaded character's battle stats (Defenses & Movement)", () => {
    mockHook({
      character: buildCharacterDTO({ currentHp: 83, maxHp: 83, armorClass: modified(19) }),
    });
    renderAt("/charactersheet/7/1");
    expect(screen.getByText("83 / 83")).toBeInTheDocument();
    expect(screen.getByText("19")).toBeInTheDocument();
  });

  it("shows the loaded character's skill panel tabs", () => {
    mockHook({ character: buildCharacterDTO() });
    renderAt("/charactersheet/7/1");
    expect(screen.getByRole("button", { name: "Combat" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Exploration" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Social" })).toBeInTheDocument();
  });

  it("shows the Battle-View under the default Combat panel", () => {
    mockHook({ character: buildCharacterDTO() });
    renderAt("/charactersheet/7/1");
    expect(screen.getByText("Battle view")).toBeInTheDocument();
  });

  it("hides the Battle-View outside the Combat panel", () => {
    mockHook({ character: buildCharacterDTO() });
    renderAt("/charactersheet/7/1");
    fireEvent.click(screen.getByRole("button", { name: "Social" }));
    expect(screen.queryByText("Battle view")).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Combat" }));
    expect(screen.getByText("Battle view")).toBeInTheDocument();
  });

  it("navigates back to the homepage", () => {
    mockHook({ character: null });
    renderAt("/charactersheet/7/1");
    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(screen.getByText("Homepage")).toBeInTheDocument();
  });
});
