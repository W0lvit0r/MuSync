import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import CreateSubclassModal from "./CreateSubclassModal";
import { SubclassGroupDTO } from "@/types/ClassesTypes";

const GROUPS: SubclassGroupDTO[] = [
  {
    classId: 3,
    className: "Barbarian",
    classCampaignId: null,
    selectionFeatureName: "Primal Path",
    selectionLevel: 3,
    subclasses: [],
  },
  {
    classId: 9,
    className: "Wizard",
    classCampaignId: 7,
    selectionFeatureName: "Arcane Tradition",
    selectionLevel: 2,
    subclasses: [],
  },
];

function renderModal(overrides: Partial<Parameters<typeof CreateSubclassModal>[0]> = {}) {
  const props = {
    groups: GROUPS,
    initialClassId: null,
    onClose: vi.fn(),
    onSubmit: vi.fn().mockResolvedValue(undefined),
    ...overrides,
  };
  render(<CreateSubclassModal {...props} />);
  return props;
}

describe("CreateSubclassModal", () => {
  it("offers one option per group, labelled with its selection level", () => {
    renderModal();
    const select = screen.getByRole("combobox", { name: "Class" });
    const labels = Array.from((select as HTMLSelectElement).options).map((o) => o.text);
    expect(labels).toEqual(["Barbarian — Selection at level 3", "Wizard — Selection at level 2"]);
    expect(select).toHaveValue("3");
  });

  it("preselects the class from the filter", () => {
    renderModal({ initialClassId: 9 });
    expect(screen.getByRole("combobox", { name: "Class" })).toHaveValue("9");
  });

  it("requires a name", async () => {
    const props = renderModal();
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "   " } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));
    expect(await screen.findByText("Name is required.")).toBeInTheDocument();
    expect(props.onSubmit).not.toHaveBeenCalled();
  });

  it("rejects a name over 120 characters", async () => {
    const props = renderModal();
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "x".repeat(121) } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));
    expect(
      await screen.findByText("Name must be at most 120 characters."),
    ).toBeInTheDocument();
    expect(props.onSubmit).not.toHaveBeenCalled();
  });

  it("submits the chosen class, the trimmed name and null progression by default, then closes", async () => {
    const props = renderModal();
    fireEvent.change(screen.getByRole("combobox", { name: "Class" }), {
      target: { value: "9" },
    });
    fireEvent.change(screen.getByLabelText("Name"), {
      target: { value: "  School of Storms  " },
    });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));
    await waitFor(() => expect(props.onClose).toHaveBeenCalled());
    expect(props.onSubmit).toHaveBeenCalledWith(9, "School of Storms", null);
  });

  it("offers Inherit from class plus every caster progression, defaulting to Inherit", () => {
    renderModal();
    const select = screen.getByLabelText("Caster progression") as HTMLSelectElement;
    expect(select).toHaveValue("");
    expect(Array.from(select.options).map((o) => o.text)).toEqual([
      "Inherit from class",
      "Non-caster",
      "Full caster (Bard, Cleric, Druid, Sorcerer, Wizard)",
      "Half caster (Paladin, Ranger)",
      "Half caster, rounded up (Artificer)",
      "Third caster (Eldritch Knight, Arcane Trickster)",
      "Pact Magic (Warlock)",
    ]);
  });

  it("submits the selected caster progression", async () => {
    const props = renderModal();
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "School of Storms" } });
    fireEvent.change(screen.getByLabelText("Caster progression"), {
      target: { value: "THIRD" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));
    await waitFor(() => expect(props.onSubmit).toHaveBeenCalledWith(3, "School of Storms", "THIRD"));
  });

  it("shows a server error inline and stays open", async () => {
    const props = renderModal({
      onSubmit: vi.fn().mockRejectedValue(new Error("A subclass with this name already exists")),
    });
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Dup" } });
    fireEvent.click(screen.getByRole("button", { name: "Create" }));
    expect(
      await screen.findByText("A subclass with this name already exists"),
    ).toBeInTheDocument();
    expect(props.onClose).not.toHaveBeenCalled();
  });
});
