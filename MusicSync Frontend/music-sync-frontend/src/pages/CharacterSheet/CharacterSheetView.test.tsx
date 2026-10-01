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
  // Echoes userId so the tests below can check what CharacterSheetView passes.
  default: ({ userId }: { userId: number }) => <div data-user-id={userId}>Battle view</div>,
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
      character: buildCharacterDTO({ currentHp: 83, maxHp: modified(83), armorClass: modified(19) }),
    });
    renderAt("/charactersheet/7/1");
    expect(screen.getByText("83 / 83")).toBeInTheDocument();
    expect(screen.getByText("19")).toBeInTheDocument();
  });

  it("shows the character's feats", () => {
    mockHook({
      character: buildCharacterDTO({
        feats: [{ id: 1, featName: "Tough", featId: 10, linkedFeatName: "Tough", linked: true, picks: [] }],
      }),
    });
    renderAt("/charactersheet/7/1");
    expect(screen.getByText("Feats")).toBeInTheDocument();
    expect(screen.getByTestId("feat-1")).toHaveTextContent("Tough");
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

  // spells-e4 Task 6 R2: BattleView's spellbook read needs the user.
  it("passes the user's id to the Battle-View", () => {
    mockHook({ character: buildCharacterDTO(), userId: 5 });
    renderAt("/charactersheet/7/1");
    expect(screen.getByText("Battle view")).toHaveAttribute("data-user-id", "5");
  });

  // Same `userId ?? 0` fallback SkillPanels already gets from this view.
  it("passes 0 to the Battle-View while the user id is unknown", () => {
    mockHook({ character: buildCharacterDTO(), userId: null });
    renderAt("/charactersheet/7/1");
    expect(screen.getByText("Battle view")).toHaveAttribute("data-user-id", "0");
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
