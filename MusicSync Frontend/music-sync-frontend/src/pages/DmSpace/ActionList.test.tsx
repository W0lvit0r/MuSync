import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import ActionList from "./ActionList";
import { makeAction } from "@/test/itemFixtures";

describe("ActionList", () => {
  it("shows the empty text", () => {
    render(<ActionList actions={[]} emptyText="Nothing here." onEdit={vi.fn()} onDelete={vi.fn()} />);
    expect(screen.getByText("Nothing here.")).toBeInTheDocument();
  });

  it("nests sub-actions and shows orphans at the top level", () => {
    render(
      <ActionList
        actions={[
          makeAction({ id: 1, description: "Parent" }),
          makeAction({ id: 2, description: "Child", parentActionId: 1 }),
          makeAction({ id: 3, description: "Orphan", parentActionId: 99 }),
        ]}
        onEdit={vi.fn()}
        onDelete={vi.fn()}
      />,
    );
    expect(screen.getByText("ACTION — Child").closest("div.pl-6")).not.toBeNull();
    expect(screen.getByText("ACTION — Orphan").closest("div.pl-6")).toBeNull();
  });

  it("calls onEdit / onDelete with the action", () => {
    const onEdit = vi.fn();
    const onDelete = vi.fn();
    const action = makeAction({ id: 1, description: "Rage" });
    render(<ActionList actions={[action]} onEdit={onEdit} onDelete={onDelete} />);
    fireEvent.click(screen.getByLabelText("Edit action Rage"));
    fireEvent.click(screen.getByLabelText("Delete action Rage"));
    expect(onEdit).toHaveBeenCalledWith(action);
    expect(onDelete).toHaveBeenCalledWith(action);
  });

  it("locks rows that have a read-only hint", () => {
    render(
      <ActionList
        actions={[makeAction({ id: 1, description: "Sword", isAttack: true, weaponAttack: true })]}
        onEdit={vi.fn()}
        onDelete={vi.fn()}
        readOnlyHint={(a) => (a.weaponAttack ? "Generated." : null)}
      />,
    );
    expect(screen.queryByLabelText("Edit action Sword")).not.toBeInTheDocument();
    expect(screen.queryByLabelText("Delete action Sword")).not.toBeInTheDocument();
    expect(screen.getByLabelText("Sword is read-only")).toBeInTheDocument();
    expect(screen.getByText("Generated.")).toBeInTheDocument();
  });
});
