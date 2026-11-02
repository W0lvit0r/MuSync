import { describe, it, expect, vi, afterEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import BackgroundDetail, { BackgroundDetailProps } from "./BackgroundDetail";
import { BackgroundDTO } from "@/types/BackgroundsTypes";
import type { BackgroundTreeApi } from "@/hooks/useBackgroundsData";

vi.mock("@/services/characterSheetService", () => ({
  getProficiencyLabels: vi.fn().mockResolvedValue({
    armorProficiencies: {},
    weaponProficiencies: {},
    toolProficiencies: {},
    languages: {},
  }),
}));

function background(overrides: Partial<BackgroundDTO> = {}): BackgroundDTO {
  return {
    id: 3,
    campaignId: 7,
    global: false,
    name: "Soldier (Nox)",
    description: "Drilled.",
    gold: 10,
    features: [],
    equipment: [
      { id: 31, quantity: 1, label: "A weapon", items: [{ id: 8, name: "Shortsword" }, { id: 9, name: "Dagger" }] },
      { id: 32, quantity: 3, label: null, items: [{ id: 12, name: "Rope" }] },
    ],
    ...overrides,
  };
}

const ITEMS = [
  { id: 8, name: "Shortsword" },
  { id: 9, name: "Dagger" },
  { id: 12, name: "Rope" },
  { id: 14, name: "Torch" },
];

function renderDetail(b: BackgroundDTO, extra: Partial<BackgroundDetailProps> = {}) {
  const props: BackgroundDetailProps = {
    background: b,
    items: ITEMS,
    itemsError: null,
    onSave: vi.fn().mockResolvedValue(undefined),
    onDelete: vi.fn().mockResolvedValue(undefined),
    api: { createFeature: vi.fn() } as unknown as BackgroundTreeApi,
    proficiencyLabels: null,
    skillDefinitions: [],
    spells: [],
    referenceError: null,
    ...extra,
  };
  const view = render(<BackgroundDetail {...props} />);
  const rerenderWith = (next: BackgroundDTO) => view.rerender(<BackgroundDetail {...props} background={next} />);
  return { ...props, rerenderWith };
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe("BackgroundDetail", () => {
  it("shows a global background read-only, with its gold and equipment", () => {
    renderDetail(background({ global: true, campaignId: null, name: "Acolyte" }));

    expect(screen.queryByRole("button", { name: "Save" })).toBeNull();
    expect(screen.queryByRole("button", { name: "Delete background" })).toBeNull();
    expect(screen.queryByRole("button", { name: "+ Add Feature" })).toBeNull();
    expect(screen.queryByRole("button", { name: "+ Add row" })).toBeNull();
    expect(screen.getByLabelText("Background name")).toBeDisabled();
    expect(screen.getByLabelText("Gold")).toHaveValue(10);
    expect(screen.getByLabelText("Gold")).toBeDisabled();
    expect(screen.getByText("Shortsword")).toBeInTheDocument();
    expect(screen.getByText("Rope")).toBeInTheDocument();
  });

  it("saves name, description, gold and the whole equipment list", async () => {
    const props = renderDetail(background());

    fireEvent.change(screen.getByLabelText("Background name"), { target: { value: " Veteran (Nox) " } });
    fireEvent.change(screen.getByLabelText("Background description"), { target: { value: "" } });
    fireEvent.change(screen.getByLabelText("Gold"), { target: { value: "15" } });
    fireEvent.change(screen.getByLabelText("Row 1 label"), { target: { value: "A blade" } });
    fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
    fireEvent.change(screen.getByLabelText("Row 3 add item"), { target: { value: "14" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    await waitFor(() =>
      expect(props.onSave).toHaveBeenCalledWith({
        name: "Veteran (Nox)",
        description: null,
        gold: 15,
        equipment: [
          { quantity: 1, label: "A blade", itemIds: [8, 9] },
          { quantity: 3, label: null, itemIds: [12] },
          { quantity: 1, label: null, itemIds: [14] },
        ],
      }),
    );
  });

  it("sends [] when the equipment is emptied (a PUT requires it)", async () => {
    const props = renderDetail(background({ equipment: [] }));
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    await waitFor(() =>
      expect(props.onSave).toHaveBeenCalledWith({ name: "Soldier (Nox)", description: "Drilled.", gold: 10, equipment: [] }),
    );
  });

  it("refuses a negative gold and an empty row before calling the server", () => {
    const props = renderDetail(background());

    fireEvent.change(screen.getByLabelText("Gold"), { target: { value: "-1" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(screen.getByText("Gold must be a whole number of 0 or more.")).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Gold"), { target: { value: "1" } });
    fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(screen.getByText("Equipment row 3 needs at least one item.")).toBeInTheDocument();
    expect(props.onSave).not.toHaveBeenCalled();
  });

  it("shows the server's message when saving fails", async () => {
    renderDetail(background(), { onSave: vi.fn().mockRejectedValue(new Error("Unknown item.")) });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(await screen.findByText("Unknown item.")).toBeInTheDocument();
  });

  it("keeps the draft when a save response brings new row ids", () => {
    const props = renderDetail(background());
    fireEvent.change(screen.getByLabelText("Row 2 quantity"), { target: { value: "5" } });

    // A tree mutation replaces the DTO: same fields, rows with new (or null) ids.
    props.rerenderWith(
      background({
        equipment: [
          { id: null, quantity: 1, label: "A weapon", items: [{ id: 8, name: "Shortsword" }, { id: 9, name: "Dagger" }] },
          { id: null, quantity: 3, label: null, items: [{ id: 12, name: "Rope" }] },
        ],
      }),
    );
    expect(screen.getByLabelText("Row 2 quantity")).toHaveValue(5);
  });

  it("offers Granted and Choice only for a new part, with no level field", () => {
    renderDetail(background());
    fireEvent.click(screen.getByRole("button", { name: "+ Add Feature" }));

    const kinds = Array.from(screen.getByLabelText("Kind").querySelectorAll("option")).map((o) => o.textContent);
    expect(kinds).toEqual(["Granted", "Choice"]);
    expect(screen.queryByLabelText("Level")).toBeNull();
  });

  it("creates a part through the tree api at level 1", async () => {
    const createFeature = vi.fn().mockResolvedValue(undefined);
    renderDetail(background(), { api: { createFeature } as unknown as BackgroundTreeApi });
    fireEvent.click(screen.getByRole("button", { name: "+ Add Feature" }));
    // The detail's own Name/Description labels come first; the modal is last.
    const last = <T,>(list: T[]): T => list[list.length - 1];
    fireEvent.change(last(screen.getAllByLabelText("Name")), { target: { value: "Military Rank" } });
    fireEvent.change(last(screen.getAllByLabelText("Description")), { target: { value: "Soldiers respect you." } });
    fireEvent.click(last(screen.getAllByRole("button", { name: "Save" })));

    await waitFor(() =>
      expect(createFeature).toHaveBeenCalledWith({
        kind: "GRANTED",
        level: 1,
        name: "Military Rank",
        description: "Soldiers respect you.",
      }),
    );
  });

  it("deletes only after asking", async () => {
    const props = renderDetail(background());
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);

    fireEvent.click(screen.getByRole("button", { name: "Delete background" }));
    expect(props.onDelete).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole("button", { name: "Delete background" }));
    await waitFor(() => expect(props.onDelete).toHaveBeenCalled());
    expect(confirm).toHaveBeenCalledTimes(2);
  });
});
