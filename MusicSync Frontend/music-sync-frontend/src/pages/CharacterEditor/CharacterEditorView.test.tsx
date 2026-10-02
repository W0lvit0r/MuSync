import { describe, it, expect, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes, useLocation } from "react-router-dom";
import CharacterEditorView from "./CharacterEditorView";
import * as service from "@/services/characterSheetService";
import { loadAuthData } from "@/utils/storage";
import { buildCatalog, buildEditorData } from "@/test/characterEditorFixtures";
import { buildCharacterDTO } from "@/test/characterSheetFixtures";

vi.mock("@/services/characterSheetService", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/services/characterSheetService")>();
  return {
    ...actual,
    getCharacterCatalog: vi.fn(),
    createCharacter: vi.fn(),
    getCharacterForEdit: vi.fn(),
    updateCharacter: vi.fn(),
    deleteImportAdjustment: vi.fn(),
    getProficiencyLabels: vi.fn(),
  };
});
vi.mock("@/utils/storage");

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location">{location.pathname}</div>;
}

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/charactersheet/:campaignId/:isOwner" element={<div>Selector</div>} />
        <Route path="/charactersheet/:campaignId/:isOwner/new" element={<><CharacterEditorView /><LocationProbe /></>} />
        <Route path="/charactersheet/:campaignId/:isOwner/:characterId" element={<><div>Sheet</div><LocationProbe /></>} />
        <Route path="/charactersheet/:campaignId/:isOwner/:characterId/edit" element={<><CharacterEditorView /><LocationProbe /></>} />
      </Routes>
    </MemoryRouter>,
  );
}

async function renderCreate() {
  renderAt("/charactersheet/7/1/new");
  await screen.findByRole("tablist");
}

async function renderEdit() {
  renderAt("/charactersheet/7/1/9/edit");
  await screen.findByRole("tablist");
}

const tab = (name: string) => screen.getByRole("tab", { name: new RegExp(`^${name}`) });
const finish = () => fireEvent.click(screen.getByRole("button", { name: "Finish" }));

beforeEach(() => {
  vi.restoreAllMocks();
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "player", jwt: "token" });
  vi.mocked(service.getCharacterCatalog).mockResolvedValue(buildCatalog());
  vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData());
});

describe("CharacterEditorView", () => {
  it("shows the five tabs in order with General active", async () => {
    await renderCreate();

    expect(screen.getAllByRole("tab").map((t) => t.textContent)).toEqual([
      "General", "Class", "Species", "Abilities", "Background",
    ]);
    expect(tab("General")).toHaveAttribute("aria-selected", "true");
    expect(screen.getByLabelText("Name")).toBeInTheDocument();
  });

  it("switches tabs and shows the Background placeholder", async () => {
    await renderCreate();

    fireEvent.click(tab("Background"));
    expect(tab("Background")).toHaveAttribute("aria-selected", "true");
    expect(screen.getByText("folgt…")).toBeInTheDocument();
  });

  it("Finish jumps to the first tab with an error and marks every failing tab", async () => {
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({ classes: [] }));
    await renderEdit();
    fireEvent.click(tab("Abilities"));

    finish();

    expect(tab("Class")).toHaveAttribute("aria-selected", "true");
    expect(screen.getByTestId("tab-error-CLASS")).toBeInTheDocument();
    expect(screen.queryByTestId("tab-error-GENERAL")).not.toBeInTheDocument();
    expect(screen.getByText("Add at least one class.")).toBeInTheDocument();
    expect(service.updateCharacter).not.toHaveBeenCalled();
  });

  it("marks failing fields with their message on every tab", async () => {
    await renderCreate();

    finish();

    expect(tab("General")).toHaveAttribute("aria-selected", "true");
    for (const t of ["GENERAL", "CLASS", "SPECIES", "ABILITIES"]) {
      expect(screen.getByTestId(`tab-error-${t}`)).toBeInTheDocument();
    }
    expect(screen.getByLabelText("Name")).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByText("Name is required.")).toBeInTheDocument();

    fireEvent.click(tab("Abilities"));
    expect(screen.getByLabelText("Strength")).toHaveAttribute("aria-invalid", "true");
    expect(screen.getAllByText("Enter a score from 1 to 20.")).toHaveLength(6);
  });

  it("clears a fixed field's error after Finish", async () => {
    await renderCreate();
    finish();

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Ivy" } });

    expect(screen.getByLabelText("Name")).not.toHaveAttribute("aria-invalid");
    expect(screen.queryByTestId("tab-error-GENERAL")).not.toBeInTheDocument();
  });

  it("saves and opens the character's sheet", async () => {
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    await renderEdit();

    finish();

    await waitFor(() => expect(screen.getByTestId("location")).toHaveTextContent(/^\/charactersheet\/7\/1\/9$/));
    expect(screen.getByText("Sheet")).toBeInTheDocument();
    expect(service.updateCharacter).toHaveBeenCalledWith(7, 9, 5, expect.objectContaining({ name: "Ivy" }));
  });

  it("saves an imported character whose unchanged score is above 20", async () => {
    const data = buildEditorData();
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(
      buildEditorData({ abilities: { ...data.abilities, STR: 24 } }),
    );
    vi.mocked(service.updateCharacter).mockResolvedValue(buildCharacterDTO({ id: 9 }));
    await renderEdit();

    finish();

    await waitFor(() => expect(screen.getByTestId("location")).toHaveTextContent(/^\/charactersheet\/7\/1\/9$/));
    expect(service.updateCharacter).toHaveBeenCalledWith(7, 9, 5,
      expect.objectContaining({ abilities: expect.objectContaining({ STR: 24 }) }));
  });

  it("shows Saving… while the save runs", async () => {
    vi.mocked(service.updateCharacter).mockReturnValue(new Promise(() => {}));
    await renderEdit();

    finish();

    expect(await screen.findByRole("button", { name: "Saving…" })).toBeDisabled();
  });

  it("shows the server's field errors the same way", async () => {
    vi.mocked(service.updateCharacter).mockRejectedValue({
      isAxiosError: true,
      response: {
        status: 400,
        data: {
          message: "The character has 1 problem(s).",
          fieldErrors: [{ tab: "GENERAL", field: "age", message: "Max 255 characters." }],
        },
      },
    });
    await renderEdit();
    fireEvent.click(tab("Abilities"));

    finish();

    expect(await screen.findByText("Max 255 characters.")).toBeInTheDocument();
    expect(tab("General")).toHaveAttribute("aria-selected", "true");
    expect(screen.getByLabelText("Age")).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByTestId("tab-error-GENERAL")).toBeInTheDocument();
  });

  it("shows the message of a failed save without field errors", async () => {
    vi.mocked(service.updateCharacter).mockRejectedValue({
      isAxiosError: true,
      response: { status: 403, data: { message: "Not allowed." } },
    });
    await renderEdit();

    finish();

    expect(await screen.findByText("Not allowed.")).toBeInTheDocument();
  });

  it("Back without changes goes to the selector in create mode", async () => {
    const confirm = vi.spyOn(window, "confirm");
    await renderCreate();

    fireEvent.click(screen.getByRole("button", { name: "Back" }));

    expect(screen.getByText("Selector")).toBeInTheDocument();
    expect(confirm).not.toHaveBeenCalled();
  });

  it("Back with unsaved changes asks first and stays when cancelled", async () => {
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    await renderEdit();
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Ivy the Bold" } });

    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(confirm).toHaveBeenCalledWith("Discard unsaved changes?");
    expect(screen.getByTestId("location")).toHaveTextContent("/charactersheet/7/1/9/edit");

    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(screen.getByTestId("location")).toHaveTextContent(/^\/charactersheet\/7\/1\/9$/);
  });

  it("guards reload and close while dirty", async () => {
    await renderCreate();
    const clean = new Event("beforeunload", { cancelable: true });
    window.dispatchEvent(clean);
    expect(clean.defaultPrevented).toBe(false);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Ivy" } });

    const dirty = new Event("beforeunload", { cancelable: true });
    window.dispatchEvent(dirty);
    expect(dirty.defaultPrevented).toBe(true);
  });

  it("asks before the layout's Ctrl+N leaves a dirty draft", async () => {
    const layoutShortcut = vi.fn();
    window.addEventListener("keydown", layoutShortcut);
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    try {
      await renderCreate();

      fireEvent.keyDown(document.body, { key: "n", ctrlKey: true });
      expect(confirm).not.toHaveBeenCalled();
      expect(layoutShortcut).toHaveBeenCalledTimes(1);

      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Ivy" } });

      const cancelled = fireEvent.keyDown(document.body, { key: "n", ctrlKey: true });
      expect(confirm).toHaveBeenCalledWith("Discard unsaved changes?");
      expect(cancelled).toBe(false);
      expect(layoutShortcut).toHaveBeenCalledTimes(1);

      fireEvent.keyDown(document.body, { key: "N", ctrlKey: true });
      expect(confirm).toHaveBeenCalledTimes(2);
      expect(layoutShortcut).toHaveBeenCalledTimes(2);

      fireEvent.keyDown(document.body, { key: "m", ctrlKey: true });
      expect(confirm).toHaveBeenCalledTimes(2);
    } finally {
      window.removeEventListener("keydown", layoutShortcut);
    }
  });

  it("lists imported adjustments and deletes one after confirmation", async () => {
    const armor = { kind: "VALUE" as const, id: 3, target: "ARMOR_CLASS", value: 11 };
    const stealth = { kind: "SKILL" as const, id: 4, target: "Stealth", value: -2 };
    vi.mocked(service.getCharacterForEdit).mockResolvedValue(buildEditorData({ adjustments: [armor, stealth] }));
    vi.mocked(service.deleteImportAdjustment).mockResolvedValue(buildEditorData({ adjustments: [stealth] }));
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    await renderEdit();

    expect(screen.getByText("ARMOR_CLASS +11 (imported)")).toBeInTheDocument();
    expect(screen.getByText("Stealth -2 (imported)")).toBeInTheDocument();

    const remove = screen.getByRole("button", { name: "Remove ARMOR_CLASS +11 (imported)" });
    fireEvent.click(remove);
    expect(confirm).toHaveBeenCalledTimes(1);
    expect(service.deleteImportAdjustment).not.toHaveBeenCalled();

    fireEvent.click(remove);
    await waitFor(() => expect(screen.queryByText("ARMOR_CLASS +11 (imported)")).not.toBeInTheDocument());
    expect(service.deleteImportAdjustment).toHaveBeenCalledWith(7, 9, 5, "VALUE", 3);
  });

  it("shows no adjustment list in create mode", async () => {
    await renderCreate();

    expect(screen.queryByText(/\(imported\)/)).not.toBeInTheDocument();
  });

  it("shows the load error", async () => {
    vi.mocked(service.getCharacterForEdit).mockRejectedValue(new Error("down"));
    renderAt("/charactersheet/7/1/9/edit");

    expect(await screen.findByText("Failed to load the character editor.")).toBeInTheDocument();
  });
});
