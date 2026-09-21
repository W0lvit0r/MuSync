import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor, within } from "@testing-library/react";
import ClassEntryAssignment from "./ClassEntryAssignment";
import { ClassDTO, ClassEntryDTO } from "@/types/ClassesTypes";

function cls(overrides: Partial<ClassDTO>): ClassDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Barbarian",
    casterProgression: null,
    hitDie: null,
    mainAbilities: [],
    replacesClassId: null,
    budgets: [],
    features: [],
    ...overrides,
  };
}

const CLASSES = [
  cls({ id: 3, campaignId: null, name: "Cleric" }),
  cls({ id: 9, campaignId: 7, name: "Cleric (Homebrew)", replacesClassId: 3 }),
  cls({ id: 4, campaignId: null, name: "Wizard" }),
];

function entry(overrides: Partial<ClassEntryDTO>): ClassEntryDTO {
  return {
    entryId: 40,
    characterId: 8,
    characterName: "Tess",
    entryName: "Cleric",
    level: 3,
    classId: 9,
    className: "Cleric (Homebrew)",
    ...overrides,
  };
}

describe("ClassEntryAssignment", () => {
  it("lists each entry with its character, level and current class", () => {
    render(
      <ClassEntryAssignment
        entries={[entry({}), entry({ entryId: 41, characterName: "Bo", entryName: "Wizard", level: 1, classId: null, className: null })]}
        classes={CLASSES}
        onAssign={vi.fn()}
      />,
    );
    expect(screen.getByText("Tess — Cleric 3 (now: Cleric (Homebrew))")).toBeInTheDocument();
    expect(screen.getByText("Bo — Wizard 1 (now: none)")).toBeInTheDocument();
  });

  it("offers every class, grouped into SRD and campaign", () => {
    render(<ClassEntryAssignment entries={[entry({})]} classes={CLASSES} onAssign={vi.fn()} />);
    const select = screen.getByLabelText("Class for Tess Cleric") as HTMLSelectElement;
    expect(select.value).toBe("9");
    const groups = select.querySelectorAll("optgroup");
    expect(Array.from(groups).map((g) => g.label)).toEqual(["SRD classes", "Campaign classes"]);
    expect(within(groups[0] as HTMLElement).getAllByRole("option").map((o) => o.textContent)).toEqual([
      "Cleric",
      "Wizard",
    ]);
    expect(within(groups[1] as HTMLElement).getAllByRole("option").map((o) => o.textContent)).toEqual([
      "Cleric (Homebrew)",
    ]);
  });

  it("assigns the chosen class to the entry", async () => {
    const onAssign = vi.fn().mockResolvedValue(undefined);
    render(<ClassEntryAssignment entries={[entry({})]} classes={CLASSES} onAssign={onAssign} />);
    fireEvent.change(screen.getByLabelText("Class for Tess Cleric"), { target: { value: "3" } });
    await waitFor(() => expect(onAssign).toHaveBeenCalledWith(40, 3));
  });

  it("shows a rejected assign's message inline", async () => {
    const onAssign = vi
      .fn()
      .mockRejectedValue(new Error("classId must be a global class or a class of this campaign"));
    render(<ClassEntryAssignment entries={[entry({})]} classes={CLASSES} onAssign={onAssign} />);
    fireEvent.change(screen.getByLabelText("Class for Tess Cleric"), { target: { value: "3" } });
    expect(
      await screen.findByText("classId must be a global class or a class of this campaign"),
    ).toBeInTheDocument();
  });

  it("says so when the campaign has no class entries", () => {
    render(<ClassEntryAssignment entries={[]} classes={CLASSES} onAssign={vi.fn()} />);
    expect(screen.getByText("No character has a class entry yet.")).toBeInTheDocument();
  });
});
