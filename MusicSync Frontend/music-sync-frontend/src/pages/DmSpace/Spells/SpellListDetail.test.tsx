import { describe, it, expect, vi } from "vitest";
import { act, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import SpellListDetail from "./SpellListDetail";
import { ClassOption } from "@/hooks/useSpellLists";
import { SpellListDraftChanges, useSpellListDraft } from "@/hooks/useSpellListDraft";
import { SpellListDTO } from "@/types/SpellsTypes";
import { fakeSpellSearch, makePage, makeSpell } from "@/test/spellFixtures";

const CLASS_OPTIONS: ClassOption[] = [
  { id: 3, name: "Wizard", global: true },
  { id: 12, name: "Runeblade", global: false },
  { id: 13, name: "Hexblade", global: false },
];

const LIST: SpellListDTO = {
  id: 1,
  campaignId: 7,
  name: "Wizard List",
  classes: [
    { id: 3, name: "Wizard" },
    { id: 12, name: "Runeblade" },
  ],
  spells: [
    { id: 42, name: "Fireball" },
    { id: 7, name: "Counterspell" },
  ],
};

const search = fakeSpellSearch({
  result: makePage([makeSpell(), makeSpell({ id: 43, name: "Shield", level: 1, school: "ABJURATION" })]),
});

function Harness({
  list = LIST,
  classOptions = CLASS_OPTIONS,
  onSaveContents,
}: {
  list?: SpellListDTO;
  classOptions?: ClassOption[];
  onSaveContents: (changes: SpellListDraftChanges) => Promise<void>;
}) {
  const draft = useSpellListDraft(list);
  return (
    <SpellListDetail
      list={list}
      classOptions={classOptions}
      draft={draft}
      search={search}
      onSaveContents={onSaveContents}
    />
  );
}

function removeButtons() {
  return screen.getAllByRole("button", { name: /^Remove / }).map((b) => b.getAttribute("aria-label"));
}

describe("SpellListDetail", () => {
  it("shows the list's classes and spells without a save bar", () => {
    render(<Harness onSaveContents={vi.fn()} />);

    expect(screen.getByRole("heading", { name: "Wizard List" })).toBeInTheDocument();
    expect(screen.getByLabelText("Wizard")).toBeChecked();
    expect(screen.getByLabelText("Runeblade")).toBeChecked();
    expect(screen.getByLabelText("Hexblade")).not.toBeChecked();
    expect(removeButtons()).toEqual(["Remove Counterspell", "Remove Fireball"]);
    expect(screen.getByText("Spells in this list (2)")).toBeInTheDocument();
    expect(screen.queryByText("Unsaved changes")).not.toBeInTheDocument();
  });

  it("shows empty states", () => {
    render(
      <Harness
        list={{ ...LIST, classes: [], spells: [] }}
        classOptions={[]}
        onSaveContents={vi.fn()}
      />,
    );

    expect(screen.getByText("No classes yet.")).toBeInTheDocument();
    expect(screen.getByText("No spells yet.")).toBeInTheDocument();
  });

  it("shows SRD and campaign classes in separate groups", () => {
    render(<Harness onSaveContents={vi.fn()} />);

    const srdGroup = screen.getByText("SRD classes").closest("div") as HTMLElement;
    const campaignGroup = screen.getByText("Campaign classes").closest("div") as HTMLElement;
    expect(within(srdGroup).getByLabelText("Wizard")).toBeInTheDocument();
    expect(within(campaignGroup).getByLabelText("Runeblade")).toBeInTheDocument();
    expect(within(campaignGroup).getByLabelText("Hexblade")).toBeInTheDocument();
    expect(within(srdGroup).queryByLabelText("Runeblade")).not.toBeInTheDocument();
  });

  it("a global class can be toggled", () => {
    render(<Harness onSaveContents={vi.fn()} />);

    expect(screen.getByLabelText("Wizard")).toBeChecked();
    fireEvent.click(screen.getByLabelText("Wizard"));

    expect(screen.getByLabelText("Wizard")).not.toBeChecked();
    expect(screen.getByText("Unsaved changes")).toBeInTheDocument();
  });

  it("adds spells from the search and marks them as added", () => {
    render(<Harness onSaveContents={vi.fn()} />);

    expect(screen.getByRole("button", { name: "Added" })).toBeDisabled();
    fireEvent.click(screen.getByRole("button", { name: "Add Shield" }));

    expect(removeButtons()).toContain("Remove Shield");
    expect(screen.getAllByRole("button", { name: "Added" })).toHaveLength(2);
    expect(screen.getByText("Unsaved changes")).toBeInTheDocument();
  });

  it("saves class and spell changes together", async () => {
    const onSaveContents = vi.fn().mockResolvedValue(undefined);
    render(<Harness onSaveContents={onSaveContents} />);

    fireEvent.click(screen.getByLabelText("Hexblade"));
    fireEvent.click(screen.getByRole("button", { name: "Remove Fireball" }));
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    await waitFor(() =>
      expect(onSaveContents).toHaveBeenCalledWith({
        classes: { classIds: [3, 12, 13] },
        spellIds: [7],
      }),
    );
  });

  it("discards changes", () => {
    render(<Harness onSaveContents={vi.fn()} />);

    fireEvent.click(screen.getByRole("button", { name: "Remove Fireball" }));
    fireEvent.click(screen.getByRole("button", { name: "Discard" }));

    expect(removeButtons()).toEqual(["Remove Counterspell", "Remove Fireball"]);
    expect(screen.queryByText("Unsaved changes")).not.toBeInTheDocument();
  });

  it("locks the draft while a save is in flight", async () => {
    let resolveSave: (() => void) | undefined;
    const onSaveContents = vi.fn(
      () =>
        new Promise<void>((resolve) => {
          resolveSave = resolve;
        }),
    );
    render(<Harness onSaveContents={onSaveContents} />);

    fireEvent.click(screen.getByRole("button", { name: "Remove Fireball" }));
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(screen.getByRole("button", { name: "Saving..." })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Discard" })).toBeDisabled();
    expect(screen.getByLabelText("Hexblade")).toBeDisabled();
    expect(screen.getByRole("button", { name: "Remove Counterspell" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Add Shield" })).toBeDisabled();

    const savePromise = onSaveContents.mock.results[0].value as Promise<void>;
    await act(async () => {
      resolveSave?.();
      await savePromise;
    });
  });

  it("keeps the changes and shows the error when saving fails", async () => {
    render(
      <Harness onSaveContents={vi.fn().mockRejectedValue(new Error("one or more ids are null"))} />,
    );

    fireEvent.click(screen.getByRole("button", { name: "Remove Fireball" }));
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(await screen.findByText("one or more ids are null")).toBeInTheDocument();
    expect(screen.getByText("Unsaved changes")).toBeInTheDocument();
    expect(removeButtons()).toEqual(["Remove Counterspell"]);
  });
});
