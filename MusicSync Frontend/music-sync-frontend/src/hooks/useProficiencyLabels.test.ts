import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor } from "@testing-library/react";

vi.mock("@/services/characterSheetService", () => ({
  getProficiencyLabels: vi.fn(),
}));

const labels = {
  armorProficiencies: { LIGHT_ARMOR: "Light Armor" },
  weaponProficiencies: {},
  toolProficiencies: {},
  languages: {},
};

// The hook caches its request at module level, so load a fresh copy per test.
async function load() {
  vi.resetModules();
  const service = await import("@/services/characterSheetService");
  const { useProficiencyLabels } = await import("./useProficiencyLabels");
  return { service, useProficiencyLabels };
}

describe("useProficiencyLabels", () => {
  beforeEach(() => vi.clearAllMocks());

  it("returns the labels with failed false on success", async () => {
    const { service, useProficiencyLabels } = await load();
    vi.mocked(service.getProficiencyLabels).mockResolvedValue(labels);
    const { result } = renderHook(() => useProficiencyLabels());
    expect(result.current).toEqual({ labels: null, failed: false });
    await waitFor(() => expect(result.current.labels).toEqual(labels));
    expect(result.current.failed).toBe(false);
  });

  it("reports failed when the request rejects, and retries on the next mount", async () => {
    const { service, useProficiencyLabels } = await load();
    vi.mocked(service.getProficiencyLabels).mockRejectedValueOnce(new Error("boom"));
    const first = renderHook(() => useProficiencyLabels());
    await waitFor(() => expect(first.result.current.failed).toBe(true));
    expect(first.result.current.labels).toBeNull();
    first.unmount();

    vi.mocked(service.getProficiencyLabels).mockResolvedValue(labels);
    const second = renderHook(() => useProficiencyLabels());
    await waitFor(() => expect(second.result.current.labels).toEqual(labels));
    expect(second.result.current.failed).toBe(false);
    expect(service.getProficiencyLabels).toHaveBeenCalledTimes(2);
  });
});
