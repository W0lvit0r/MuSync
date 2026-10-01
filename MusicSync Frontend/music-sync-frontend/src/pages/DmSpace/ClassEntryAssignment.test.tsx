import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor, within } from "@testing-library/react";
import ClassEntryAssignment from "./ClassEntryAssignment";
import { ClassDTO, ClassEntryDTO, SubclassGroupDTO } from "@/types/ClassesTypes";

function cls(overrides: Partial<ClassDTO>): ClassDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Barbarian",
    casterProgression: null,
    hitDie: null,
    mainAbilities: [],
    savingThrowProficiencies: [],
    spellcastingAbility: null,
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
    subclassId: null,
    subclassName: null,
    linkedSubclassName: null,
    ...overrides,
  };
}

const SUBCLASS_GROUPS: SubclassGroupDTO[] = [
  {
    classId: 9,
    className: "Cleric (Homebrew)",
    classCampaignId: 7,
    selectionFeatureName: "Divine Domain",
    selectionLevel: 1,
    subclasses: [
      { id: 21, classId: 9, className: "Cleric (Homebrew)", campaignId: 7, name: "Life Domain", inherited: false, features: [] },
      { id: 22, classId: 9, className: "Cleric (Homebrew)", campaignId: 7, name: "Light Domain", inherited: false, features: [] },
    ],
  },
];

function baseProps(overrides: Partial<Parameters<typeof ClassEntryAssignment>[0]> = {}) {
  return {
    entries: [entry({})],
    classes: CLASSES,
    onAssign: vi.fn().mockResolvedValue(undefined),
    subclassGroups: SUBCLASS_GROUPS,
    onAssignSubclass: vi.fn().mockResolvedValue(undefined),
    ...overrides,
  };
}

describe("ClassEntryAssignment", () => {
  it("lists each entry with its character, level and current class", () => {
    render(
      <ClassEntryAssignment
        {...baseProps({
          entries: [
            entry({}),
            entry({ entryId: 41, characterName: "Bo", entryName: "Wizard", level: 1, classId: null, className: null }),
          ],
        })}
      />,
    );
    expect(screen.getByText("Tess — Cleric 3 (now: Cleric (Homebrew))")).toBeInTheDocument();
    expect(screen.getByText("Bo — Wizard 1 (now: none)")).toBeInTheDocument();
  });

  it("offers every class, grouped into SRD and campaign", () => {
    render(<ClassEntryAssignment {...baseProps()} />);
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
    render(<ClassEntryAssignment {...baseProps({ onAssign })} />);
    fireEvent.change(screen.getByLabelText("Class for Tess Cleric"), { target: { value: "3" } });
    await waitFor(() => expect(onAssign).toHaveBeenCalledWith(40, 3));
  });

  it("shows a rejected assign's message inline", async () => {
    const onAssign = vi
      .fn()
      .mockRejectedValue(new Error("classId must be a global class or a class of this campaign"));
    render(<ClassEntryAssignment {...baseProps({ onAssign })} />);
    fireEvent.change(screen.getByLabelText("Class for Tess Cleric"), { target: { value: "3" } });
    expect(
      await screen.findByText("classId must be a global class or a class of this campaign"),
    ).toBeInTheDocument();
  });

  it("says so when the campaign has no class entries", () => {
    render(<ClassEntryAssignment {...baseProps({ entries: [] })} />);
    expect(screen.getByText("No character has a class entry yet.")).toBeInTheDocument();
  });

  describe("subclass dropdown", () => {
    it("lists the linked class's group subclasses and assigns on change", async () => {
      const onAssignSubclass = vi.fn().mockResolvedValue(undefined);
      render(<ClassEntryAssignment {...baseProps({ onAssignSubclass })} />);
      const select = screen.getByLabelText("Subclass for Tess Cleric") as HTMLSelectElement;
      expect(Array.from(select.querySelectorAll("option")).map((o) => o.textContent)).toEqual([
        "—",
        "Life Domain",
        "Light Domain",
      ]);
      fireEvent.change(select, { target: { value: "21" } });
      await waitFor(() => expect(onAssignSubclass).toHaveBeenCalledWith(40, 21));
    });

    it("choosing — sends null", async () => {
      const onAssignSubclass = vi.fn().mockResolvedValue(undefined);
      render(
        <ClassEntryAssignment
          {...baseProps({
            entries: [entry({ subclassId: 21 })],
            onAssignSubclass,
          })}
        />,
      );
      const select = screen.getByLabelText("Subclass for Tess Cleric") as HTMLSelectElement;
      fireEvent.change(select, { target: { value: "" } });
      await waitFor(() => expect(onAssignSubclass).toHaveBeenCalledWith(40, null));
    });

    it("is disabled without a class", () => {
      render(
        <ClassEntryAssignment
          {...baseProps({
            entries: [entry({ classId: null, className: null })],
          })}
        />,
      );
      expect(screen.getByLabelText("Subclass for Tess Cleric")).toBeDisabled();
    });

    it("is disabled without a group for the linked class", () => {
      render(
        <ClassEntryAssignment
          {...baseProps({
            entries: [entry({ classId: 4, className: "Wizard" })],
          })}
        />,
      );
      expect(screen.getByLabelText("Subclass for Tess Cleric")).toBeDisabled();
    });

    it("shows a link missing from its group as an extra option", () => {
      render(
        <ClassEntryAssignment
          {...baseProps({
            entries: [entry({ subclassId: 99, linkedSubclassName: "Tempest Domain" })],
          })}
        />,
      );
      const select = screen.getByLabelText("Subclass for Tess Cleric") as HTMLSelectElement;
      expect(Array.from(select.querySelectorAll("option")).map((o) => o.textContent)).toEqual([
        "—",
        "Life Domain",
        "Light Domain",
        "Tempest Domain",
      ]);
      expect(select).toHaveValue("99");
      expect(select).not.toBeDisabled();
    });

    it("shows and keeps enabled a link when the groups have none for its class", () => {
      render(
        <ClassEntryAssignment
          {...baseProps({
            subclassGroups: [],
            entries: [entry({ subclassId: 21, linkedSubclassName: "Life Domain" })],
          })}
        />,
      );
      const select = screen.getByLabelText("Subclass for Tess Cleric") as HTMLSelectElement;
      expect(Array.from(select.querySelectorAll("option")).map((o) => o.textContent)).toEqual([
        "—",
        "Life Domain",
      ]);
      expect(select).toHaveValue("21");
      expect(select).not.toBeDisabled();
    });

    it("shows an import hint when unlinked and hides it when linked", () => {
      const { rerender } = render(
        <ClassEntryAssignment
          {...baseProps({
            entries: [entry({ subclassId: null, subclassName: "Life Domain (Nox)" })],
          })}
        />,
      );
      expect(screen.getByText("Imported: Life Domain (Nox)")).toBeInTheDocument();

      rerender(
        <ClassEntryAssignment
          {...baseProps({
            entries: [entry({ subclassId: 21, subclassName: "Life Domain (Nox)" })],
          })}
        />,
      );
      expect(screen.queryByText("Imported: Life Domain (Nox)")).toBeNull();
    });

    it("shows a rejected subclass assignment's message inline", async () => {
      const onAssignSubclass = vi
        .fn()
        .mockRejectedValue(new Error("Subclass does not belong to the linked class."));
      render(<ClassEntryAssignment {...baseProps({ onAssignSubclass })} />);
      fireEvent.change(screen.getByLabelText("Subclass for Tess Cleric"), { target: { value: "21" } });
      expect(
        await screen.findByText("Subclass does not belong to the linked class."),
      ).toBeInTheDocument();
    });
  });
});
