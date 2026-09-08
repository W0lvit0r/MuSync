import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, act } from "@testing-library/react";
import { createRef } from "react";
import SlashCommandList, { SlashCommandListRef } from "./SlashCommandList";
import { SlashCommandItem } from "./slashCommandItems";

function item(id: string, label: string): SlashCommandItem {
  return { id, label, keywords: [], run: vi.fn() };
}

describe("SlashCommandList", () => {
  it("renders each item's label", () => {
    const items = [item("a", "Heading 1"), item("b", "Bullet List")];
    render(<SlashCommandList items={items} command={vi.fn()} />);
    expect(screen.getByText("Heading 1")).toBeInTheDocument();
    expect(screen.getByText("Bullet List")).toBeInTheDocument();
  });

  it("shows a 'no matches' state for an empty items array", () => {
    render(<SlashCommandList items={[]} command={vi.fn()} />);
    expect(screen.getByText(/no matches/i)).toBeInTheDocument();
  });

  it("calls command with the clicked item", () => {
    const items = [item("a", "Heading 1"), item("b", "Bullet List")];
    const command = vi.fn();
    render(<SlashCommandList items={items} command={command} />);
    fireEvent.click(screen.getByText("Bullet List"));
    expect(command).toHaveBeenCalledWith(items[1]);
  });

  it("moves the highlighted index with ArrowDown/ArrowUp, wrapping at both ends", () => {
    const items = [item("a", "Heading 1"), item("b", "Bullet List")];
    const ref = createRef<SlashCommandListRef>();
    render(<SlashCommandList ref={ref} items={items} command={vi.fn()} />);

    expect(screen.getByText("Heading 1").closest("button")).toHaveClass(
      "bg-[#333333]",
    );

    act(() => {
      ref.current!.onKeyDown({ event: { key: "ArrowDown" } as KeyboardEvent });
    });
    expect(screen.getByText("Bullet List").closest("button")).toHaveClass(
      "bg-[#333333]",
    );

    act(() => {
      ref.current!.onKeyDown({ event: { key: "ArrowDown" } as KeyboardEvent });
    });
    expect(screen.getByText("Heading 1").closest("button")).toHaveClass(
      "bg-[#333333]",
    );

    act(() => {
      ref.current!.onKeyDown({ event: { key: "ArrowUp" } as KeyboardEvent });
    });
    expect(screen.getByText("Bullet List").closest("button")).toHaveClass(
      "bg-[#333333]",
    );
  });

  it("calls command with the highlighted item on Enter", () => {
    const items = [item("a", "Heading 1"), item("b", "Bullet List")];
    const command = vi.fn();
    const ref = createRef<SlashCommandListRef>();
    render(<SlashCommandList ref={ref} items={items} command={command} />);

    act(() => {
      ref.current!.onKeyDown({ event: { key: "ArrowDown" } as KeyboardEvent });
    });
    act(() => {
      ref.current!.onKeyDown({ event: { key: "Enter" } as KeyboardEvent });
    });

    expect(command).toHaveBeenCalledWith(items[1]);
  });

  it("resets the highlighted index to 0 when the items list changes", () => {
    const itemsA = [item("a", "Heading 1"), item("b", "Bullet List")];
    const itemsB = [item("c", "Numbered List")];
    const ref = createRef<SlashCommandListRef>();
    const { rerender } = render(
      <SlashCommandList ref={ref} items={itemsA} command={vi.fn()} />,
    );

    act(() => {
      ref.current!.onKeyDown({ event: { key: "ArrowDown" } as KeyboardEvent });
    });
    expect(screen.getByText("Bullet List").closest("button")).toHaveClass(
      "bg-[#333333]",
    );

    rerender(<SlashCommandList ref={ref} items={itemsB} command={vi.fn()} />);
    expect(screen.getByText("Numbered List").closest("button")).toHaveClass(
      "bg-[#333333]",
    );
  });

  it("returns false for keys it doesn't handle", () => {
    const items = [item("a", "Heading 1")];
    const ref = createRef<SlashCommandListRef>();
    render(<SlashCommandList ref={ref} items={items} command={vi.fn()} />);

    let handled: boolean = true;
    act(() => {
      handled = ref.current!.onKeyDown({ event: { key: "a" } as KeyboardEvent });
    });
    expect(handled).toBe(false);
  });
});
