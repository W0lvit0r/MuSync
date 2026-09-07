import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import NotesTree, { NotesTreeProps } from "./NotesTree";
import { NotePageDTO } from "@/types/NotesTypes";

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
    visibility: "PUBLIC",
    children: [page({ id: 2, title: "Session 1", parentPageId: 1 })],
  }),
  page({
    id: 3,
    title: "A Very Long Page Title That Should Truncate Visually",
  }),
];

function baseProps(): NotesTreeProps {
  return {
    tree,
    scope: "personal",
    onScopeChange: vi.fn(),
    selectedPageId: 2,
    onSelect: vi.fn(),
    currentUserId: 5,
    onCreatePage: vi.fn(),
    onMove: vi.fn().mockResolvedValue(undefined),
    onDelete: vi.fn().mockResolvedValue(undefined),
  };
}

describe("NotesTree", () => {
  it("renders the NOTES header and top-level + nested pages", () => {
    render(<NotesTree {...baseProps()} />);
    expect(screen.getByText("NOTES")).toBeInTheDocument();
    expect(screen.getByText("Sessions")).toBeInTheDocument();
    expect(screen.getByText("Session 1")).toBeInTheDocument();
  });

  it("shows a lock icon only for private pages", () => {
    render(<NotesTree {...baseProps()} />);
    const sessionsRow = screen.getByText("Sessions").closest("[data-page-id]");
    const session1Row = screen.getByText("Session 1").closest("[data-page-id]");
    expect(sessionsRow?.querySelector("[data-lock-icon]")).toBeNull();
    expect(session1Row?.querySelector("[data-lock-icon]")).not.toBeNull();
  });

  it("highlights the selected page", () => {
    render(<NotesTree {...baseProps()} />);
    const row = screen.getByText("Session 1").closest("[data-page-id]");
    expect(row).toHaveAttribute("data-selected", "true");
  });

  it("truncates a long title but keeps the full title in a tooltip attribute", () => {
    render(<NotesTree {...baseProps()} />);
    const title = screen.getByText(
      "A Very Long Page Title That Should Truncate Visually",
    );
    expect(title).toHaveClass("truncate");
    expect(title).toHaveAttribute(
      "title",
      "A Very Long Page Title That Should Truncate Visually",
    );
  });

  it("calls onSelect when a row is clicked", () => {
    const props = baseProps();
    render(<NotesTree {...props} />);
    fireEvent.click(screen.getByText("Sessions"));
    expect(props.onSelect).toHaveBeenCalledWith(1);
  });

  it("calls onCreatePage when the New Page button is clicked", () => {
    const props = baseProps();
    render(<NotesTree {...props} />);
    fireEvent.click(screen.getByRole("button", { name: /new page/i }));
    expect(props.onCreatePage).toHaveBeenCalled();
  });

  it("calls onScopeChange when switching to Party", () => {
    const props = baseProps();
    render(<NotesTree {...props} />);
    fireEvent.click(screen.getByRole("button", { name: /party/i }));
    expect(props.onScopeChange).toHaveBeenCalledWith("party");
  });

  it("does not render drag handles or delete controls for pages you don't own", () => {
    const props = baseProps();
    props.currentUserId = 999;
    render(<NotesTree {...props} />);
    const row = screen.getByText("Sessions").closest("[data-page-id]");
    expect(row).toHaveAttribute("draggable", "false");
    expect(row?.querySelector("[data-delete-button]")).toBeNull();
  });

  it("does not render drag handles or delete controls in party scope", () => {
    const props = baseProps();
    props.scope = "party";
    render(<NotesTree {...props} />);
    const row = screen.getByText("Sessions").closest("[data-page-id]");
    expect(row).toHaveAttribute("draggable", "false");
    expect(row?.querySelector("[data-delete-button]")).toBeNull();
  });

  it("shows a drop indicator on the hovered row while dragging, and clears it when the drag ends", () => {
    const props = baseProps();
    render(<NotesTree {...props} />);
    const sourceRow = screen
      .getByText("A Very Long Page Title That Should Truncate Visually")
      .closest("[data-page-id]")!;
    const targetRow = screen.getByText("Sessions").closest("[data-page-id]")!;
    const dataTransfer = { setData: vi.fn(), effectAllowed: "" };

    fireEvent.dragStart(sourceRow, { dataTransfer });
    // jsdom's getBoundingClientRect defaults to a zero-height rect, which
    // getDropZone treats as "inside" - enough to prove the indicator wires
    // up end-to-end without needing to mock layout geometry.
    fireEvent.dragOver(targetRow, { dataTransfer, clientY: 5 });

    expect(targetRow).toHaveClass("ring-blue-400");

    fireEvent.dragEnd(sourceRow, { dataTransfer });

    expect(targetRow).not.toHaveClass("ring-blue-400");
  });
});
