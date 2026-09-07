import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import NotesEditor from "./NotesEditor";
import { NotePageDTO } from "@/types/NotesTypes";

function page(overrides: Partial<NotePageDTO>): NotePageDTO {
  return {
    id: 1,
    ownerId: 5,
    title: "Session 2",
    content: "<h1>Recap</h1><p>Last time...</p>",
    parentPageId: null,
    position: 0,
    visibility: "PRIVATE",
    children: [],
    ...overrides,
  };
}

function getEditableElement(): HTMLElement {
  const wrapper = screen.getByTestId("notes-content");
  const editable = wrapper.querySelector("[contenteditable]");
  if (!editable) throw new Error("No contenteditable element found");
  return editable as HTMLElement;
}

beforeEach(() => {
  vi.useFakeTimers();
});

afterEach(() => {
  vi.useRealTimers();
  vi.restoreAllMocks();
});

describe("NotesEditor", () => {
  it("shows an empty state when no page is selected", () => {
    render(
      <NotesEditor
        page={null}
        isOwnPage={false}
        onUpdate={vi.fn()}
        onSetVisibility={vi.fn()}
      />,
    );
    expect(screen.getByText(/select a page/i)).toBeInTheDocument();
  });

  it("renders the title and sanitized content for the selected page", () => {
    render(
      <NotesEditor
        page={page({ content: "<h1>Recap</h1><script>evil()</script>" })}
        isOwnPage={true}
        onUpdate={vi.fn()}
        onSetVisibility={vi.fn()}
      />,
    );
    expect(screen.getByDisplayValue("Session 2")).toBeInTheDocument();
    expect(document.querySelector("script")).toBeNull();
    expect(screen.getByRole("heading", { name: "Recap", level: 1 })).toBeInTheDocument();
  });

  it("hides the toolbar and disables editing for a page you don't own", () => {
    render(
      <NotesEditor
        page={page({})}
        isOwnPage={false}
        onUpdate={vi.fn()}
        onSetVisibility={vi.fn()}
      />,
    );
    expect(screen.queryByRole("button", { name: "H1" })).toBeNull();
    expect(getEditableElement()).toHaveAttribute("contenteditable", "false");
    expect(screen.getByDisplayValue("Session 2")).toBeDisabled();
  });

  it("does not show a visibility toggle for a page you don't own", () => {
    render(
      <NotesEditor
        page={page({})}
        isOwnPage={false}
        onUpdate={vi.fn()}
        onSetVisibility={vi.fn()}
      />,
    );
    expect(screen.queryByRole("button", { name: /private|public/i })).toBeNull();
  });

  it("debounces autosave and sends one combined update after typing stops", async () => {
    const onUpdate = vi.fn().mockResolvedValue(undefined);
    render(
      <NotesEditor
        page={page({})}
        isOwnPage={true}
        onUpdate={onUpdate}
        onSetVisibility={vi.fn()}
      />,
    );

    fireEvent.change(screen.getByDisplayValue("Session 2"), {
      target: { value: "Session 2 (renamed)" },
    });

    expect(onUpdate).not.toHaveBeenCalled();
    await vi.advanceTimersByTimeAsync(800);

    expect(onUpdate).toHaveBeenCalledTimes(1);
    expect(onUpdate).toHaveBeenCalledWith(1, {
      title: "Session 2 (renamed)",
      content: page({}).content,
    });
  });

  it("flushes a pending edit when switching to a different page before the debounce fires", async () => {
    const onUpdate = vi.fn().mockResolvedValue(undefined);
    const pageA = page({ id: 1, title: "Session 2" });
    const pageB = page({ id: 2, title: "Session 3" });

    const { rerender } = render(
      <NotesEditor
        page={pageA}
        isOwnPage={true}
        onUpdate={onUpdate}
        onSetVisibility={vi.fn()}
      />,
    );

    fireEvent.change(screen.getByDisplayValue("Session 2"), {
      target: { value: "Session 2 (renamed)" },
    });

    await vi.advanceTimersByTimeAsync(200);
    expect(onUpdate).not.toHaveBeenCalled();

    rerender(
      <NotesEditor
        page={pageB}
        isOwnPage={true}
        onUpdate={onUpdate}
        onSetVisibility={vi.fn()}
      />,
    );

    expect(onUpdate).toHaveBeenCalledWith(1, {
      title: "Session 2 (renamed)",
      content: pageA.content,
    });
  });

  it("does not fire onUpdate just from loading a different page's content", async () => {
    const onUpdate = vi.fn().mockResolvedValue(undefined);
    const pageA = page({ id: 1, content: "<p>A</p>" });
    const pageB = page({ id: 2, content: "<p>B</p>" });

    const { rerender } = render(
      <NotesEditor
        page={pageA}
        isOwnPage={true}
        onUpdate={onUpdate}
        onSetVisibility={vi.fn()}
      />,
    );

    rerender(
      <NotesEditor
        page={pageB}
        isOwnPage={true}
        onUpdate={onUpdate}
        onSetVisibility={vi.fn()}
      />,
    );

    await vi.advanceTimersByTimeAsync(800);
    expect(onUpdate).not.toHaveBeenCalled();
  });

  it("toggles a heading and a bullet list from the toolbar", () => {
    render(
      <NotesEditor
        page={page({ content: "<p>Some text</p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "H1" }));
    expect(
      screen.getByRole("heading", { name: "Some text", level: 1 }),
    ).toBeInTheDocument();

    // Clicking the same heading level again toggles it back off.
    fireEvent.click(screen.getByRole("button", { name: "H1" }));
    expect(screen.queryByRole("heading", { level: 1 })).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: /bullet list/i }));
    const list = screen.getByRole("list");
    expect(list.tagName).toBe("UL");
    expect(screen.getByText("Some text").closest("li")).not.toBeNull();
  });

  it("shows active state on the bullet-list button after toggling it on", () => {
    render(
      <NotesEditor
        page={page({ content: "<p>Some text</p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
      />,
    );

    const bulletButton = screen.getByRole("button", { name: /bullet list/i });
    fireEvent.click(bulletButton);

    expect(bulletButton).toHaveClass("bg-[#333333]");
  });

  it("toggles bold, italic, and underline from the toolbar", () => {
    render(
      <NotesEditor
        page={page({ content: "<p>Some text</p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
      />,
    );

    const boldButton = screen.getByRole("button", { name: "Bold" });
    fireEvent.click(boldButton);
    expect(boldButton).toHaveClass("bg-[#333333]");

    const italicButton = screen.getByRole("button", { name: "Italic" });
    fireEvent.click(italicButton);
    expect(italicButton).toHaveClass("bg-[#333333]");

    const underlineButton = screen.getByRole("button", { name: "Underline" });
    fireEvent.click(underlineButton);
    expect(underlineButton).toHaveClass("bg-[#333333]");
  });

  it("toggles a numbered list from the toolbar", () => {
    render(
      <NotesEditor
        page={page({ content: "<p>Some text</p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: /numbered list/i }));
    const list = screen.getByRole("list");
    expect(list.tagName).toBe("OL");
  });

  it("undoes and redoes a toolbar action", () => {
    render(
      <NotesEditor
        page={page({ content: "<p>Some text</p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "H1" }));
    expect(screen.getByRole("heading", { level: 1 })).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Undo" }));
    expect(screen.queryByRole("heading", { level: 1 })).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "Redo" }));
    expect(screen.getByRole("heading", { level: 1 })).toBeInTheDocument();
  });

  it("disables Undo when there is nothing to undo yet", () => {
    render(
      <NotesEditor
        page={page({ content: "<p>Some text</p>" })}
        isOwnPage={true}
        onUpdate={vi.fn().mockResolvedValue(undefined)}
        onSetVisibility={vi.fn()}
      />,
    );

    // Loading the page's initial content is itself an undoable history
    // entry in Tiptap (setContent's emitUpdate: false only suppresses the
    // "update" event, not history tracking), so Undo starts out enabled.
    // Consume that one entry first to get to a true "nothing to undo" state.
    fireEvent.click(screen.getByRole("button", { name: "Undo" }));

    expect(screen.getByRole("button", { name: "Undo" })).toBeDisabled();
  });

  it("sets visibility optimistically and reverts on a 409", async () => {
    vi.useRealTimers();
    const onSetVisibility = vi
      .fn()
      .mockRejectedValue(new Error("Make the parent public first."));
    render(
      <NotesEditor
        page={page({ visibility: "PRIVATE" })}
        isOwnPage={true}
        onUpdate={vi.fn()}
        onSetVisibility={onSetVisibility}
      />,
    );

    const publicSegment = screen.getByRole("button", { name: /public/i });
    fireEvent.click(publicSegment);

    await waitFor(() =>
      expect(screen.getByRole("button", { name: /public/i })).toHaveAttribute(
        "data-active",
        "true",
      ),
    );
    await screen.findByText("Make the parent public first.");
    await waitFor(() =>
      expect(screen.getByRole("button", { name: /private/i })).toHaveAttribute(
        "data-active",
        "true",
      ),
    );
    vi.useFakeTimers();
  });

  it("does not call onSetVisibility when clicking the already-active segment", () => {
    const onSetVisibility = vi.fn();
    render(
      <NotesEditor
        page={page({ visibility: "PRIVATE" })}
        isOwnPage={true}
        onUpdate={vi.fn()}
        onSetVisibility={onSetVisibility}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: /private/i }));

    expect(onSetVisibility).not.toHaveBeenCalled();
  });
});
