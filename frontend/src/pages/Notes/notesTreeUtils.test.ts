import { describe, it, expect } from "vitest";
import { NotePageDTO } from "@/types/NotesTypes";
import {
  findNodeById,
  containsId,
  wouldCreateCycle,
  replaceNodeFields,
  removeNode,
  appendRootNode,
} from "./notesTreeUtils";

function page(overrides: Partial<NotePageDTO>): NotePageDTO {
  return {
    id: 1,
    ownerId: 5,
    title: "Untitled",
    content: "",
    parentPageId: null,
    position: 0,
    visibility: "PRIVATE",
    children: [],
    ...overrides,
  };
}

const tree: NotePageDTO[] = [
  page({
    id: 1,
    title: "Sessions",
    children: [
      page({ id: 2, title: "Session 1", parentPageId: 1 }),
      page({
        id: 3,
        title: "Session 2",
        parentPageId: 1,
        position: 1,
        children: [page({ id: 4, title: "Spell Management", parentPageId: 3 })],
      }),
    ],
  }),
  page({ id: 5, title: "NPCs", position: 1 }),
];

describe("findNodeById", () => {
  it("finds a top-level node", () => {
    expect(findNodeById(tree, 5)?.title).toBe("NPCs");
  });

  it("finds a deeply nested node", () => {
    expect(findNodeById(tree, 4)?.title).toBe("Spell Management");
  });

  it("returns null when not found", () => {
    expect(findNodeById(tree, 999)).toBeNull();
  });
});

describe("containsId", () => {
  it("is true for the node itself", () => {
    expect(containsId(tree[0], 1)).toBe(true);
  });

  it("is true for a descendant", () => {
    expect(containsId(tree[0], 4)).toBe(true);
  });

  it("is false for an unrelated node", () => {
    expect(containsId(tree[0], 5)).toBe(false);
  });
});

describe("wouldCreateCycle", () => {
  it("is true when dropping a node onto itself", () => {
    expect(wouldCreateCycle(tree, 1, 1)).toBe(true);
  });

  it("is true when dropping a node onto its own descendant", () => {
    expect(wouldCreateCycle(tree, 1, 4)).toBe(true);
  });

  it("is false when dropping under an unrelated node", () => {
    expect(wouldCreateCycle(tree, 4, 5)).toBe(false);
  });

  it("is false when dropping to top level", () => {
    expect(wouldCreateCycle(tree, 4, null)).toBe(false);
  });
});

describe("replaceNodeFields", () => {
  it("patches title/content/visibility without touching children or position", () => {
    const updated = replaceNodeFields(tree, 3, {
      title: "Session 2 (renamed)",
      visibility: "PUBLIC",
    });
    const node = findNodeById(updated, 3)!;
    expect(node.title).toBe("Session 2 (renamed)");
    expect(node.visibility).toBe("PUBLIC");
    expect(node.position).toBe(1);
    expect(node.children).toHaveLength(1);
    expect(node.children[0].id).toBe(4);
  });

  it("leaves unrelated nodes untouched", () => {
    const updated = replaceNodeFields(tree, 3, { title: "X" });
    expect(findNodeById(updated, 2)?.title).toBe("Session 1");
  });
});

describe("removeNode", () => {
  it("removes a top-level node and its subtree", () => {
    const updated = removeNode(tree, 1);
    expect(findNodeById(updated, 1)).toBeNull();
    expect(findNodeById(updated, 4)).toBeNull();
    expect(updated).toHaveLength(1);
  });

  it("removes a nested node without touching its siblings", () => {
    const updated = removeNode(tree, 2);
    expect(findNodeById(updated, 2)).toBeNull();
    expect(findNodeById(updated, 3)).not.toBeNull();
  });
});

describe("appendRootNode", () => {
  it("appends a new top-level page", () => {
    const created = page({ id: 6, title: "New Page", position: 2 });
    const updated = appendRootNode(tree, created);
    expect(updated).toHaveLength(3);
    expect(updated[2].id).toBe(6);
  });
});
