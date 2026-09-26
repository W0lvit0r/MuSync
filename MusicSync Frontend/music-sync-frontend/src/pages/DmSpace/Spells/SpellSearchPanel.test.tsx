import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import SpellSearchPanel from "./SpellSearchPanel";
import { fakeSpellSearch, makePage, makeSpell } from "@/test/spellFixtures";

const fireball = makeSpell();
const zap = makeSpell({ id: 9, campaignId: 7, name: "Zap", level: 0, school: "ABJURATION" });

function rows(container: HTMLElement) {
  return Array.from(container.querySelectorAll("li[data-spell-id]")) as HTMLElement[];
}

describe("SpellSearchPanel", () => {
  it("renders each spell with level, school and a Homebrew badge only for homebrew", () => {
    const { container } = render(
      <SpellSearchPanel search={fakeSpellSearch({ result: makePage([zap, fireball]) })} />,
    );

    const [zapRow, fireballRow] = rows(container);
    expect(within(zapRow).getByText("Zap")).toBeInTheDocument();
    expect(within(zapRow).getByText("Cantrip · Abjuration")).toBeInTheDocument();
    expect(within(zapRow).getByText("Homebrew")).toBeInTheDocument();
    expect(within(fireballRow).getByText("Lvl 3 · Evocation")).toBeInTheDocument();
    expect(within(fireballRow).queryByText("Homebrew")).not.toBeInTheDocument();
  });

  it("forwards filter changes", () => {
    const search = fakeSpellSearch();
    render(<SpellSearchPanel search={search} />);

    fireEvent.change(screen.getByRole("searchbox", { name: "Search spells by name" }), {
      target: { value: "fire" },
    });
    fireEvent.change(screen.getByRole("combobox", { name: "Filter by level" }), {
      target: { value: "0" },
    });
    fireEvent.change(screen.getByRole("combobox", { name: "Filter by school" }), {
      target: { value: "EVOCATION" },
    });

    expect(search.setFilters).toHaveBeenNthCalledWith(1, { name: "fire" });
    expect(search.setFilters).toHaveBeenNthCalledWith(2, { level: 0 });
    expect(search.setFilters).toHaveBeenNthCalledWith(3, { school: "EVOCATION" });
  });

  it("clears level and school filters with the Any option", () => {
    const search = fakeSpellSearch({ filters: { name: "", level: 3, school: "EVOCATION" } });
    render(<SpellSearchPanel search={search} />);

    fireEvent.change(screen.getByRole("combobox", { name: "Filter by level" }), {
      target: { value: "" },
    });
    fireEvent.change(screen.getByRole("combobox", { name: "Filter by school" }), {
      target: { value: "" },
    });

    expect(search.setFilters).toHaveBeenNthCalledWith(1, { level: null });
    expect(search.setFilters).toHaveBeenNthCalledWith(2, { school: null });
  });

  it("selects a spell on click and marks the selected row", () => {
    const onSelect = vi.fn();
    const { container } = render(
      <SpellSearchPanel
        search={fakeSpellSearch({ result: makePage([zap, fireball]) })}
        selectedSpellId={42}
        onSelect={onSelect}
      />,
    );

    fireEvent.click(screen.getByText("Zap"));

    expect(onSelect).toHaveBeenCalledWith(zap);
    expect(rows(container)[1]).toHaveAttribute("data-selected", "true");
    expect(rows(container)[0]).toHaveAttribute("data-selected", "false");
  });

  it("renders a row action without selecting the row", () => {
    const onSelect = vi.fn();
    const onAdd = vi.fn();
    render(
      <SpellSearchPanel
        search={fakeSpellSearch()}
        onSelect={onSelect}
        renderRowAction={(spell) => <button onClick={() => onAdd(spell.id)}>Add</button>}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "Add" }));

    expect(onAdd).toHaveBeenCalledWith(42);
    expect(onSelect).not.toHaveBeenCalled();
  });

  it("pages through the results", () => {
    const search = fakeSpellSearch({
      result: makePage([fireball], { totalElements: 45, totalPages: 3 }),
    });
    const { rerender } = render(<SpellSearchPanel search={search} />);

    expect(screen.getByText("Page 1 / 3 · 45 spells")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Previous page" })).toBeDisabled();
    fireEvent.click(screen.getByRole("button", { name: "Next page" }));
    expect(search.setPage).toHaveBeenCalledWith(1);

    const lastPage = { ...search, page: 2 };
    rerender(<SpellSearchPanel search={lastPage} />);
    expect(screen.getByRole("button", { name: "Next page" })).toBeDisabled();
    fireEvent.click(screen.getByRole("button", { name: "Previous page" }));
    expect(search.setPage).toHaveBeenCalledWith(1);
  });

  it("shows loading, error and empty states", () => {
    const { rerender } = render(
      <SpellSearchPanel search={fakeSpellSearch({ result: null, loading: true })} />,
    );
    expect(screen.getByText("Loading spells...")).toBeInTheDocument();

    rerender(<SpellSearchPanel search={fakeSpellSearch({ error: "Failed to load spells." })} />);
    expect(screen.getByText("Failed to load spells.")).toBeInTheDocument();

    rerender(<SpellSearchPanel search={fakeSpellSearch({ result: makePage([]) })} />);
    expect(screen.getByText("No spells match.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Next page" })).not.toBeInTheDocument();
  });
});
