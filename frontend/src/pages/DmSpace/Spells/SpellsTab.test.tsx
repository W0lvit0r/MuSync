import { describe, it, expect, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import SpellsTab from "./SpellsTab";
import { useSpellSearch } from "@/hooks/useSpellSearch";
import { fakeSpellSearch, makePage, makeSpell } from "@/test/spellFixtures";

vi.mock("@/hooks/useSpellSearch");

const fireball = makeSpell();
const zap = makeSpell({ id: 9, campaignId: 7, name: "Zap", level: 0 });

let search: ReturnType<typeof fakeSpellSearch>;

beforeEach(() => {
  vi.clearAllMocks();
  search = fakeSpellSearch({ result: makePage([zap, fireball]) });
  vi.mocked(useSpellSearch).mockReturnValue(search);
});

describe("SpellsTab", () => {
  it("shows the selected spell's details", () => {
    render(<SpellsTab campaignId={7} />);

    expect(useSpellSearch).toHaveBeenCalledWith(7);
    expect(screen.getByText("Select a spell to see its details.")).toBeInTheDocument();

    fireEvent.click(screen.getByText("Fireball"));

    expect(screen.getByRole("heading", { name: "Fireball" })).toBeInTheDocument();
  });

  it("copies a global spell into a new homebrew spell and selects it", async () => {
    const copy = makeSpell({ id: 10, campaignId: 7, name: "Fireball (Homebrew)" });
    vi.mocked(search.createSpell).mockResolvedValue(copy);
    render(<SpellsTab campaignId={7} />);

    fireEvent.click(screen.getByText("Fireball"));
    fireEvent.click(screen.getByRole("button", { name: "Copy as homebrew" }));
    fireEvent.click(screen.getByRole("button", { name: "Create copy" }));

    await waitFor(() =>
      expect(screen.getByRole("heading", { name: "Fireball (Homebrew)" })).toBeInTheDocument(),
    );
    expect(search.createSpell).toHaveBeenCalledWith(
      expect.objectContaining({ name: "Fireball (Homebrew)", level: 3, rangeFeet: 150 }),
    );
    expect(screen.queryByRole("heading", { name: "Copy as Homebrew" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Edit" })).toBeInTheDocument();
  });

  it("edits a homebrew spell", async () => {
    vi.mocked(search.updateSpell).mockResolvedValue({ ...zap, name: "Zapper" });
    render(<SpellsTab campaignId={7} />);

    fireEvent.click(screen.getByText("Zap"));
    fireEvent.click(screen.getByRole("button", { name: "Edit" }));
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Zapper" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    await waitFor(() =>
      expect(screen.getByRole("heading", { name: "Zapper" })).toBeInTheDocument(),
    );
    expect(search.updateSpell).toHaveBeenCalledWith(9, expect.objectContaining({ name: "Zapper" }));
  });

  it("opens an empty form for a new spell", () => {
    render(<SpellsTab campaignId={7} />);

    fireEvent.click(screen.getByRole("button", { name: "+ New Spell" }));

    expect(screen.getByRole("heading", { name: "New Spell" })).toBeInTheDocument();
    expect(screen.getByLabelText("Name")).toHaveValue("");
  });
});
