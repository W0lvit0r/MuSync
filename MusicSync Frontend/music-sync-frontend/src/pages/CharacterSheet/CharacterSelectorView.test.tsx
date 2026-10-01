import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes, useLocation } from "react-router-dom";
import CharacterSelectorView from "./CharacterSelectorView";
import * as useCharacterListModule from "@/hooks/useCharacterList";
import { buildCharacterDTO } from "@/test/characterSheetFixtures";

vi.mock("@/hooks/useCharacterList");

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location">{location.pathname}</div>;
}

function renderAt() {
  return render(
    <MemoryRouter initialEntries={["/charactersheet/7/1"]}>
      <LocationProbe />
      <Routes>
        <Route
          path="/charactersheet/:campaignId/:isOwner"
          element={<CharacterSelectorView />}
        />
        <Route path="*" element={<div>Elsewhere</div>} />
      </Routes>
    </MemoryRouter>,
  );
}

function mockHook(
  overrides: Partial<ReturnType<typeof useCharacterListModule.useCharacterList>>,
) {
  vi.mocked(useCharacterListModule.useCharacterList).mockReturnValue({
    characters: [],
    loading: false,
    error: null,
    userId: 5,
    importing: false,
    importError: null,
    importCharacter: vi.fn().mockResolvedValue(null),
    ...overrides,
  });
}

const location = () => screen.getByTestId("location").textContent;

describe("CharacterSelectorView", () => {
  it("lists each character with species, class line and total level", () => {
    mockHook({
      characters: [
        buildCharacterDTO({ id: 1 }),
        buildCharacterDTO({ id: 2, name: "Second One" }),
      ],
    });
    renderAt();
    expect(screen.getByText("Gordon Tumbleweed")).toBeInTheDocument();
    expect(screen.getByText("Second One")).toBeInTheDocument();
    expect(screen.getAllByText("Lightfoot Halfling")).toHaveLength(2);
    expect(screen.getAllByText("Cleric 5")).toHaveLength(2);
    expect(screen.getAllByText("Level 5")).toHaveLength(2);
  });

  it("opens a character's sheet on click", () => {
    mockHook({ characters: [buildCharacterDTO({ id: 3, name: "Pick Me" })] });
    renderAt();
    fireEvent.click(screen.getByText("Pick Me"));
    expect(location()).toBe("/charactersheet/7/1/3");
  });

  it("Create navigates to the editor", () => {
    mockHook({});
    renderAt();
    fireEvent.click(screen.getByRole("button", { name: "Create" }));
    expect(location()).toBe("/charactersheet/7/1/new");
  });

  it("Import shows the import panel and navigates to the new sheet on success", async () => {
    const importCharacter = vi
      .fn()
      .mockResolvedValue(buildCharacterDTO({ id: 9 }));
    mockHook({ importCharacter });
    renderAt();
    expect(
      screen.queryByText(/Import a D&D Beyond PDF export/i),
    ).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Import" }));
    expect(
      screen.getByText(/Import a D&D Beyond PDF export/i),
    ).toBeInTheDocument();

    const file = new File(["x"], "a.pdf", { type: "application/pdf" });
    const input = document.querySelector(
      'input[type="file"]',
    ) as HTMLInputElement;
    fireEvent.change(input, { target: { files: [file] } });
    // The panel's own submit button comes after the toggle button.
    const importButtons = screen.getAllByRole("button", { name: "Import" });
    fireEvent.click(importButtons[importButtons.length - 1]);

    await waitFor(() => expect(location()).toBe("/charactersheet/7/1/9"));
    expect(importCharacter).toHaveBeenCalledWith(file);
  });

  it("shows an empty state", () => {
    mockHook({});
    renderAt();
    expect(screen.getByText("No characters yet.")).toBeInTheDocument();
  });

  it("Back goes to the homepage", () => {
    mockHook({});
    renderAt();
    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(location()).toBe("/homepage/7/1");
  });
});
