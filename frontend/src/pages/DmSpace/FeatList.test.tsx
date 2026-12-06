import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import FeatList from "./FeatList";

describe("FeatList", () => {
  it("lists globals first with an SRD badge and selects a feat", () => {
    const onSelect = vi.fn();
    render(
      <FeatList
        feats={[
          { id: 3, name: "Tough (Nox)", global: false, repeatable: false },
          { id: 1, name: "Alert", global: true, repeatable: false },
        ]}
        selectedId={null}
        onSelect={onSelect}
        onCreate={() => {}}
      />,
    );

    const rows = screen.getAllByRole("button").filter((b) => b.textContent !== "+ Create Feat");
    expect(rows.map((r) => r.getAttribute("aria-label"))).toEqual(["Alert", "Tough (Nox)"]);
    expect(screen.getAllByText("SRD")).toHaveLength(1);
    fireEvent.click(screen.getByRole("button", { name: "Tough (Nox)" }));
    expect(onSelect).toHaveBeenCalledWith(3);
  });
});
