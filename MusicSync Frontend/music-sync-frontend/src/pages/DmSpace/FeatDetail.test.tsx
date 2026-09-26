import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import FeatDetail, { FeatDetailProps } from "./FeatDetail";
import { emptyPrerequisite } from "./featPrerequisites";
import { FeatDTO } from "@/types/FeatsTypes";
import type { FeatTreeApi } from "@/hooks/useFeatsData";

function feat(overrides: Partial<FeatDTO> = {}): FeatDTO {
  return {
    id: 3, campaignId: 7, global: false, name: "Tough (Nox)", description: null, repeatable: false,
    prerequisites: [], features: [], ...overrides,
  };
}

function renderDetail(f: FeatDTO, extra: Partial<FeatDetailProps> = {}) {
  const props: FeatDetailProps = {
    feat: f,
    otherFeats: [{ id: 2, name: "Grappler (Nox)", global: false, repeatable: false }],
    onSave: vi.fn().mockResolvedValue(undefined),
    onDelete: vi.fn().mockResolvedValue(undefined),
    api: { createFeature: vi.fn(), createSelection: vi.fn() } as unknown as FeatTreeApi,
    classes: [],
    proficiencyLabels: null,
    skillDefinitions: [],
    spells: [],
    referenceError: null,
    ...extra,
  };
  const view = render(<FeatDetail {...props} />);
  // Rerenders with the same props except a new `feat` object, the way a tree
  // mutation or a save response replaces it in useFeatsData.
  const rerenderWithFeat = (nextFeat: FeatDTO) => view.rerender(<FeatDetail {...props} feat={nextFeat} />);
  return { ...props, rerenderWithFeat };
}

describe("FeatDetail", () => {
  it("saves name, description, repeatable and the whole prerequisite list (D22)", async () => {
    const props = renderDetail(feat({ prerequisites: [emptyPrerequisite("MIN_LEVEL")] }));

    fireEvent.change(screen.getByLabelText("Feat name"), { target: { value: "Hardy (Nox)" } });
    fireEvent.click(screen.getByLabelText("Repeatable"));
    fireEvent.click(screen.getByRole("button", { name: "+ Add prerequisite" }));
    fireEvent.change(screen.getByLabelText("Prerequisite 2 type"), { target: { value: "FEAT" } });
    fireEvent.change(screen.getByLabelText("Prerequisite 2 feat"), { target: { value: "2" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    await waitFor(() =>
      expect(props.onSave).toHaveBeenCalledWith({
        name: "Hardy (Nox)",
        description: null,
        repeatable: true,
        prerequisites: [
          { type: "MIN_LEVEL", value: 4, abilities: [], proficiencyCategory: null, proficiencyValue: null, requiredFeatId: null, text: null },
          { type: "FEAT", value: null, abilities: [], proficiencyCategory: null, proficiencyValue: null, requiredFeatId: 2, text: null },
        ],
      }),
    );
  });

  it("refuses an incomplete prerequisite before calling the server", () => {
    const props = renderDetail(feat());
    fireEvent.click(screen.getByRole("button", { name: "+ Add prerequisite" }));
    fireEvent.change(screen.getByLabelText("Prerequisite 1 type"), { target: { value: "TEXT" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(screen.getByText("Prerequisite 1: the text is required.")).toBeInTheDocument();
    expect(props.onSave).not.toHaveBeenCalled();
  });

  it("shows the server's message inline when saving fails", async () => {
    renderDetail(feat(), {
      onSave: vi.fn().mockRejectedValue(new Error("A character has Tough (Nox) more than once")),
    });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(await screen.findByText("A character has Tough (Nox) more than once")).toBeInTheDocument();
  });

  it("shows the delete conflict message", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    renderDetail(feat(), { onDelete: vi.fn().mockRejectedValue(new Error("Tough (Nox) is linked to 1 character")) });

    fireEvent.click(screen.getByRole("button", { name: "Delete feat" }));

    expect(await screen.findByText("Tough (Nox) is linked to 1 character")).toBeInTheDocument();
  });

  it("a global feat is read-only", () => {
    renderDetail(feat({ global: true, campaignId: null }));
    expect(screen.getByText("SRD feat (read-only)")).toBeInTheDocument();
    expect(screen.getByLabelText("Feat name")).toBeDisabled();
    expect(screen.queryByRole("button", { name: "Save" })).toBeNull();
    expect(screen.queryByRole("button", { name: "Delete feat" })).toBeNull();
    expect(screen.queryByRole("button", { name: "+ Add Feature" })).toBeNull();
  });

  it("adds parts through the feat-mode modal", () => {
    renderDetail(feat());
    fireEvent.click(screen.getByRole("button", { name: "+ Add Feature" }));
    expect(screen.queryByLabelText("Level")).toBeNull();
    expect(screen.getByRole("option", { name: "Selection" })).toBeInTheDocument();
  });

  // Regression coverage for the savedKey effect (FeatDetail.tsx ~61-70): keyed
  // on the saved field values, not the FeatDTO object, so a tree mutation
  // (which replaces `feat` with a new object) doesn't clobber an unsaved
  // draft. This is the species fix-wave bug, reintroduced here as a test.
  it("keeps an unsaved name and prerequisite edit when a tree mutation replaces the feat with an unchanged-but-new object", () => {
    const original = feat({ prerequisites: [emptyPrerequisite("MIN_LEVEL")] });
    const props = renderDetail(original);

    fireEvent.change(screen.getByLabelText("Feat name"), { target: { value: "Tougher (Nox)" } });
    fireEvent.click(screen.getByRole("button", { name: "+ Add prerequisite" }));
    fireEvent.change(screen.getByLabelText("Prerequisite 2 type"), { target: { value: "TEXT" } });
    fireEvent.change(screen.getByLabelText("Prerequisite 2 text"), { target: { value: "unsaved text" } });

    // A fresh FeatDTO object, same saved fields, but `features` changed --
    // exactly what a feature-tree mutation's response looks like.
    const afterTreeMutation: FeatDTO = {
      ...original,
      features: [
        {
          id: 1, kind: "GRANTED", name: "New Part", level: 1, description: "x",
          maxUses: null, regainAt: null, actions: [], passives: [], options: [], pickCounts: [],
        },
      ],
    };
    props.rerenderWithFeat(afterTreeMutation);

    expect(screen.getByLabelText("Feat name")).toHaveValue("Tougher (Nox)");
    expect(screen.getByLabelText("Prerequisite 2 text")).toHaveValue("unsaved text");
  });

  it("resets the name input to the server's new value after a save response changes it", () => {
    const original = feat();
    const props = renderDetail(original);

    fireEvent.change(screen.getByLabelText("Feat name"), { target: { value: "Draft name, not yet saved" } });

    const afterSave: FeatDTO = { ...original, name: "Tough II (Nox)" };
    props.rerenderWithFeat(afterSave);

    expect(screen.getByLabelText("Feat name")).toHaveValue("Tough II (Nox)");
  });
});
