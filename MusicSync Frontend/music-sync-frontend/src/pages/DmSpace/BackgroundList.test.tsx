import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import BackgroundList from "./BackgroundList";

describe("BackgroundList", () => {
  it("lists globals first with an SRD badge and selects a background", () => {
    const onSelect = vi.fn();
    render(
      <BackgroundList
        backgrounds={[
          { id: 3, name: "Soldier (Nox)", global: false },
          { id: 1, name: "Acolyte", global: true },
        ]}
        selectedId={null}
        onSelect={onSelect}
        onCreate={() => {}}
      />,
    );

    const rows = screen.getAllByRole("button").filter((b) => b.textContent !== "+ Create Background");
    expect(rows.map((r) => r.getAttribute("aria-label"))).toEqual(["Acolyte", "Soldier (Nox)"]);
    expect(screen.getAllByText("SRD")).toHaveLength(1);
    fireEvent.click(screen.getByRole("button", { name: "Soldier (Nox)" }));
    expect(onSelect).toHaveBeenCalledWith(3);
  });
});
