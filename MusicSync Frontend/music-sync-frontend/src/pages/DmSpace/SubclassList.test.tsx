import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, within } from "@testing-library/react";
import SubclassList from "./SubclassList";
import { SubclassDTO, SubclassGroupDTO } from "@/types/ClassesTypes";

function sub(overrides: Partial<SubclassDTO>): SubclassDTO {
  return {
    id: 4,
    classId: 3,
    className: "Barbarian",
    campaignId: 7,
    name: "Path of the Storm",
    inherited: false,
    features: [],
    ...overrides,
  };
}

const GROUPS: SubclassGroupDTO[] = [
  {
    classId: 3,
    className: "Barbarian",
    classCampaignId: null,
    selectionFeatureName: "Primal Path",
    selectionLevel: 3,
    subclasses: [
      sub({ id: 1, name: "Path of the Berserker", campaignId: null }),
      sub({ id: 4 }),
    ],
  },
  {
    classId: 9,
    className: "Barbarian (Homebrew)",
    classCampaignId: 7,
    selectionFeatureName: "Wild Path",
    selectionLevel: 2,
    subclasses: [sub({ id: 4, inherited: true })],
  },
];

function renderList(overrides: Partial<Parameters<typeof SubclassList>[0]> = {}) {
  const props = {
    groups: GROUPS,
    selected: null,
    onSelect: vi.fn(),
    onCreate: vi.fn(),
    ...overrides,
  };
  render(<SubclassList {...props} />);
  return props;
}

describe("SubclassList", () => {
  it("heads each group with its class, selection feature and level", () => {
    renderList();
    expect(screen.getByText("Barbarian · Primal Path (level 3)")).toBeInTheDocument();
    expect(
      screen.getByText("Barbarian (Homebrew) · Wild Path (level 2)"),
    ).toBeInTheDocument();
  });

  it("marks global subclasses SRD and inherited ones inherited", () => {
    renderList();
    const berserker = screen.getByRole("button", { name: /Path of the Berserker/ });
    expect(within(berserker).getByText("SRD")).toBeInTheDocument();

    const storms = screen.getAllByRole("button", { name: /Path of the Storm/ });
    expect(within(storms[0]).queryByText("inherited")).toBeNull();
    expect(within(storms[0]).queryByText("SRD")).toBeNull();
    expect(within(storms[1]).getByText("inherited")).toBeInTheDocument();
  });

  it("shows the empty state when no class has a Subclass Selection", () => {
    renderList({ groups: [] });
    expect(
      screen.getByText(
        "No class has a Subclass Selection feature yet. Add one to a class in Classes.",
      ),
    ).toBeInTheDocument();
  });

  it("selecting calls onSelect with the group's class id and the subclass id", () => {
    const props = renderList();
    const storms = screen.getAllByRole("button", { name: /Path of the Storm/ });
    fireEvent.click(storms[1]);
    expect(props.onSelect).toHaveBeenCalledWith(9, 4);
  });

  it("the create button calls onCreate", () => {
    const props = renderList();
    fireEvent.click(screen.getByRole("button", { name: "+ Create Subclass" }));
    expect(props.onCreate).toHaveBeenCalled();
  });

  it("offers Show all classes only when filtered", () => {
    const onShowAll = vi.fn();
    const { unmount } = render(
      <SubclassList groups={GROUPS} selected={null} onSelect={vi.fn()} onCreate={vi.fn()} />,
    );
    expect(screen.queryByRole("button", { name: "Show all classes" })).toBeNull();
    unmount();

    renderList({ onShowAll });
    fireEvent.click(screen.getByRole("button", { name: "Show all classes" }));
    expect(onShowAll).toHaveBeenCalled();
  });
});
