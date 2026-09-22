import { describe, it, expect, vi, afterEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import SubclassDetail, { SubclassDetailProps } from "./SubclassDetail";
import { SubclassDTO } from "@/types/ClassesTypes";

function sub(overrides: Partial<SubclassDTO>): SubclassDTO {
  return {
    id: 4,
    classId: 3,
    className: "Barbarian",
    campaignId: 7,
    name: "Path of the Storm",
    inherited: false,
    features: [
      {
        id: 10, kind: "GRANTED", name: "Storm Aura", level: 3, description: "Crackles.",
        maxUses: null, regainAt: null, actions: [], passives: [], options: [], pickCounts: [],
      },
    ],
    ...overrides,
  };
}

function treeApi() {
  return {
    createFeature: vi.fn().mockResolvedValue(undefined),
    updateFeature: vi.fn(),
    deleteFeature: vi.fn(),
    createOption: vi.fn(),
    createAction: vi.fn(),
    updateAction: vi.fn(),
    deleteAction: vi.fn(),
    createPassive: vi.fn(),
    updatePassive: vi.fn(),
    deletePassive: vi.fn(),
    createEffect: vi.fn(),
    updateEffect: vi.fn(),
    deleteEffect: vi.fn(),
  };
}

function renderDetail(overrides: Partial<SubclassDetailProps> = {}) {
  const props: SubclassDetailProps = {
    subclass: sub({}),
    selectionLevel: 3,
    onRename: vi.fn().mockResolvedValue(undefined),
    onDelete: vi.fn().mockResolvedValue(undefined),
    api: treeApi(),
    skillDefinitions: [],
    spells: [],
    referenceError: null,
    ...overrides,
  };
  render(<SubclassDetail {...props} />);
  return props;
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe("SubclassDetail", () => {
  it("an editable subclass shows Rename, Delete and + Add Feature and its features", () => {
    renderDetail();
    expect(screen.getByRole("heading", { name: "Path of the Storm" })).toBeInTheDocument();
    expect(screen.getByLabelText("Subclass name")).toHaveValue("Path of the Storm");
    expect(screen.getByRole("button", { name: "Save name" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Delete subclass" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "+ Add Feature" })).toBeInTheDocument();
    expect(screen.getByText("Level 3 — Storm Aura")).toBeInTheDocument();
    expect(screen.queryByText(/read-only/)).toBeNull();
  });

  it("renames through onRename", async () => {
    const props = renderDetail();
    fireEvent.change(screen.getByLabelText("Subclass name"), {
      target: { value: "Path of the Tempest" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Save name" }));
    await waitFor(() => expect(props.onRename).toHaveBeenCalledWith("Path of the Tempest"));
  });

  it("a global subclass is read-only", () => {
    renderDetail({ subclass: sub({ campaignId: null }) });
    expect(screen.getByText("SRD subclass (read-only)")).toBeInTheDocument();
    expect(screen.queryByLabelText("Subclass name")).toBeNull();
    expect(screen.queryByRole("button", { name: "Save name" })).toBeNull();
    expect(screen.queryByRole("button", { name: "Delete subclass" })).toBeNull();
    expect(screen.queryByRole("button", { name: "+ Add Feature" })).toBeNull();
    expect(screen.getByText("Level 3 — Storm Aura")).toBeInTheDocument();
  });

  it("an inherited subclass is read-only and names its class", () => {
    renderDetail({ subclass: sub({ inherited: true }) });
    expect(screen.getByText("Inherited from Barbarian (read-only)")).toBeInTheDocument();
    expect(screen.queryByLabelText("Subclass name")).toBeNull();
    expect(screen.queryByRole("button", { name: "Delete subclass" })).toBeNull();
    expect(screen.queryByRole("button", { name: "+ Add Feature" })).toBeNull();
  });

  it("the Add Feature modal refuses a level below the selection level", async () => {
    const props = renderDetail();
    fireEvent.click(screen.getByRole("button", { name: "+ Add Feature" }));
    expect(screen.getByRole("combobox", { name: "Kind" })).toBeInTheDocument();
    const kindOptions = Array.from(
      (screen.getByRole("combobox", { name: "Kind" }) as HTMLSelectElement).options,
    ).map((o) => o.value);
    expect(kindOptions).toEqual(["GRANTED", "CHOICE"]);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Early" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "2" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Too soon." } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(await screen.findByText("Level must be at least 3.")).toBeInTheDocument();
    expect(props.api.createFeature).not.toHaveBeenCalled();
  });

  it("the Edit Feature modal refuses a level below the selection level", async () => {
    const props = renderDetail();
    fireEvent.click(screen.getByRole("button", { name: "Edit feature Storm Aura" }));
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "2" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(await screen.findByText("Level must be at least 3.")).toBeInTheDocument();
    expect(props.api.updateFeature).not.toHaveBeenCalled();
  });

  it("deletes after confirming", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const props = renderDetail();
    fireEvent.click(screen.getByRole("button", { name: "Delete subclass" }));
    await waitFor(() => expect(props.onDelete).toHaveBeenCalled());
  });

  it("shows a delete 409 message inline", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    renderDetail({
      onDelete: vi.fn().mockRejectedValue(new Error("Subclass is used by a character's class entry")),
    });
    fireEvent.click(screen.getByRole("button", { name: "Delete subclass" }));
    expect(
      await screen.findByText("Subclass is used by a character's class entry"),
    ).toBeInTheDocument();
  });
});
