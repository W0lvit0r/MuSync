import { describe, it, expect } from "vitest";
import { getDropZone, computeDropTarget } from "./computeDropTarget";

describe("getDropZone", () => {
  it("is 'before' in the top quarter", () => {
    expect(getDropZone(5, 30)).toBe("before");
  });

  it("is 'inside' in the middle half", () => {
    expect(getDropZone(15, 30)).toBe("inside");
  });

  it("is 'after' in the bottom quarter", () => {
    expect(getDropZone(25, 30)).toBe("after");
  });

  it("widens the 'inside' zone beyond an even three-way split", () => {
    // ratio 0.3 - would have been "before" under an even 1/3 split, but
    // the "inside" zone is intentionally wider (nesting is otherwise
    // fiddly to hit on a short row).
    expect(getDropZone(9, 30)).toBe("inside");
  });

  it("falls back to 'inside' for a zero-height element", () => {
    expect(getDropZone(0, 0)).toBe("inside");
  });
});

describe("computeDropTarget", () => {
  const hovered = { id: 3, parentPageId: 1, position: 1 };

  it("targets the hovered node itself as parent for 'inside'", () => {
    expect(computeDropTarget(hovered, "inside")).toEqual({
      newParentPageId: 3,
      newPosition: 0,
    });
  });

  it("targets the hovered node's position for 'before'", () => {
    expect(computeDropTarget(hovered, "before")).toEqual({
      newParentPageId: 1,
      newPosition: 1,
    });
  });

  it("targets one past the hovered node's position for 'after'", () => {
    expect(computeDropTarget(hovered, "after")).toEqual({
      newParentPageId: 1,
      newPosition: 2,
    });
  });

  it("targets top level when the hovered node has no parent", () => {
    const rootHovered = { id: 7, parentPageId: null, position: 0 };
    expect(computeDropTarget(rootHovered, "before")).toEqual({
      newParentPageId: null,
      newPosition: 0,
    });
  });
});
