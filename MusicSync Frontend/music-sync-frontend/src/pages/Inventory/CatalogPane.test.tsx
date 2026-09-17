import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, within } from "@testing-library/react";
import CatalogPane from "./CatalogPane";
import { makeItem, makeWeaponItem } from "@/test/itemFixtures";

const torch = makeItem({ id: 1, name: "Torch", campaignId: null });
const sword = makeWeaponItem({ id: 2 });

describe("CatalogPane", () => {
  it("lists items sorted by name with source badges", () => {
    render(
      <CatalogPane catalog={[torch, sword]} loading={false} error={null} selectedItemId={null} onSelect={vi.fn()} detail={null} />,
    );
    const rows = within(screen.getByRole("list", { name: "Item catalog" })).getAllByRole("button");
    expect(rows[0]).toHaveTextContent("Ember Longsword");
    expect(rows[0]).toHaveTextContent("Campaign");
    expect(rows[1]).toHaveTextContent("Torch");
    expect(rows[1]).toHaveTextContent("Global");
    expect(screen.getByText("Select an item to see its details.")).toBeInTheDocument();
  });

  it("selects items and renders the detail slot", () => {
    const onSelect = vi.fn();
    render(
      <CatalogPane catalog={[torch]} loading={false} error={null} selectedItemId={1} onSelect={onSelect} detail={<p>detail here</p>} />,
    );
    fireEvent.click(screen.getByRole("button", { name: /Torch/ }));
    expect(onSelect).toHaveBeenCalledWith(1);
    expect(screen.getByRole("button", { name: /Torch/ })).toHaveAttribute("aria-current", "true");
    expect(screen.getByText("detail here")).toBeInTheDocument();
  });

  it("shows loading, error and empty states", () => {
    const { rerender } = render(
      <CatalogPane catalog={[]} loading error={null} selectedItemId={null} onSelect={vi.fn()} detail={null} />,
    );
    expect(screen.getByText("Loading catalog...")).toBeInTheDocument();
    rerender(<CatalogPane catalog={[]} loading={false} error="Failed." selectedItemId={null} onSelect={vi.fn()} detail={null} />);
    expect(screen.getByText("Failed.")).toBeInTheDocument();
    rerender(<CatalogPane catalog={[]} loading={false} error={null} selectedItemId={null} onSelect={vi.fn()} detail={null} />);
    expect(screen.getByText("No items match.")).toBeInTheDocument();
  });
});
