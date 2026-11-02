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
          path="/charactersheet/:campaignId/:isOwner/:characterId"
          element={<CharacterSheetView />}
        />
        <Route
          path="/charactersheet/:campaignId/:isOwner"
          element={<div>Selector</div>}
        />
        <Route
          path="/charactersheet/:campaignId/:isOwner/:characterId/edit"
          element={<div>Editor</div>}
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
      userId: 5,
      ...overrides,
    },
  );
}

describe("CharacterSheetView", () => {
  it("shows a loading state", () => {
    mockHook({ loading: true });
    renderAt("/charactersheet/7/1/1");
    expect(screen.getByText("Loading...")).toBeInTheDocument();
  });

  it("shows an error state", () => {
    mockHook({ error: "Failed to load character." });
    renderAt("/charactersheet/7/1/1");
    expect(screen.getByText("Failed to load character.")).toBeInTheDocument();
  });

  it("shows the loaded character's name, species, and class line", () => {
    mockHook({ character: buildCharacterDTO() });
    renderAt("/charactersheet/7/1/1");
    expect(screen.getByText("Gordon Tumbleweed")).toBeInTheDocument();
    expect(screen.getByText("Lightfoot Halfling")).toBeInTheDocument();
    expect(screen.getByText("Cleric 5")).toBeInTheDocument();
  });

  it("shows the loaded character's battle stats (Defenses & Movement)", () => {
    mockHook({
      character: buildCharacterDTO({ currentHp: 83, maxHp: modified(83), armorClass: modified(19) }),
    });
    renderAt("/charactersheet/7/1/1");
    expect(screen.getByText("83 / 83")).toBeInTheDocument();
    expect(screen.getByText("19")).toBeInTheDocument();
  });

  it("shows the character's feats", () => {
    mockHook({
      character: buildCharacterDTO({
        feats: [{ id: 1, featName: "Tough", featId: 10, linkedFeatName: "Tough", linked: true, picks: [] }],
      }),
    });
    renderAt("/charactersheet/7/1/1");
    expect(screen.getByText("Feats")).toBeInTheDocument();
    expect(screen.getByTestId("feat-1")).toHaveTextContent("Tough");
  });

  it("shows the linked background's features", () => {
    mockHook({
      character: buildCharacterDTO({
        backgroundFeatures: [{ name: "Shelter of the Faithful", description: "Free healing at temples." }],
      }),
    });
    renderAt("/charactersheet/7/1/1");
    expect(screen.getByText("Background features")).toBeInTheDocument();
    expect(screen.getByTestId("background-features")).toHaveTextContent("Shelter of the Faithful");
  });

  it("shows no background block without features", () => {
    mockHook({ character: buildCharacterDTO({ backgroundFeatures: [] }) });
    renderAt("/charactersheet/7/1/1");
    expect(screen.queryByTestId("background-features")).not.toBeInTheDocument();
  });

  it("shows the loaded character's skill panel tabs", () => {
    mockHook({ character: buildCharacterDTO() });
    renderAt("/charactersheet/7/1/1");
    expect(screen.getByRole("button", { name: "Combat" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Exploration" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Social" })).toBeInTheDocument();
  });

  it("shows the Battle-View under the default Combat panel", () => {
    mockHook({ character: buildCharacterDTO() });
    renderAt("/charactersheet/7/1/1");
    expect(screen.getByText("Battle view")).toBeInTheDocument();
  });

  // spells-e4 Task 6 R2: BattleView's spellbook read needs the user.
  it("passes the user's id to the Battle-View", () => {
    mockHook({ character: buildCharacterDTO(), userId: 5 });
    renderAt("/charactersheet/7/1/1");
    expect(screen.getByText("Battle view")).toHaveAttribute("data-user-id", "5");
  });

  // Same `userId ?? 0` fallback SkillPanels already gets from this view.
  it("passes 0 to the Battle-View while the user id is unknown", () => {
    mockHook({ character: buildCharacterDTO(), userId: null });
    renderAt("/charactersheet/7/1/1");
    expect(screen.getByText("Battle view")).toHaveAttribute("data-user-id", "0");
  });

  it("hides the Battle-View outside the Combat panel", () => {
    mockHook({ character: buildCharacterDTO() });
    renderAt("/charactersheet/7/1/1");
    fireEvent.click(screen.getByRole("button", { name: "Social" }));
    expect(screen.queryByText("Battle view")).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Combat" }));
    expect(screen.getByText("Battle view")).toBeInTheDocument();
  });

  it("loads the character with the id from the URL", () => {
    mockHook({ character: buildCharacterDTO() });
    renderAt("/charactersheet/7/1/42");
    expect(
      useCharacterSheetDataModule.useCharacterSheetData,
    ).toHaveBeenCalledWith(7, 42);
  });

  it("navigates back to the selector", () => {
    mockHook({ character: buildCharacterDTO() });
    renderAt("/charactersheet/7/1/1");
    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(screen.getByText("Selector")).toBeInTheDocument();
  });

  it("shows Edit to the character's owner and navigates to the editor", () => {
    mockHook({ character: buildCharacterDTO({ id: 3, ownerId: 5 }), userId: 5 });
    renderAt("/charactersheet/7/0/3");
    fireEvent.click(screen.getByRole("button", { name: "Edit" }));
    expect(screen.getByText("Editor")).toBeInTheDocument();
  });

  it("shows Edit to the DM even when not the owner", () => {
    mockHook({ character: buildCharacterDTO({ ownerId: 8 }), userId: 5 });
    renderAt("/charactersheet/7/1/1");
    expect(screen.getByRole("button", { name: "Edit" })).toBeInTheDocument();
  });

  it("hides Edit for another player's character", () => {
    mockHook({ character: buildCharacterDTO({ ownerId: 8 }), userId: 5 });
    renderAt("/charactersheet/7/0/1");
    expect(
      screen.queryByRole("button", { name: "Edit" }),
    ).not.toBeInTheDocument();
  });

  it("shows Character not found. for an unknown id", () => {
    mockHook({ error: "Character not found." });
    renderAt("/charactersheet/7/1/99");
    expect(screen.getByText("Character not found.")).toBeInTheDocument();
  });
});
