import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useCharacterConditions } from "./useCharacterConditions";
import * as characterSheetService from "@/services/characterSheetService";
import { CharacterConditionDTO, Conditions } from "@/types/CharacterSheetTypes";

vi.mock("@/services/characterSheetService", () => ({
  getCharacterConditions: vi.fn(),
  applyCondition: vi.fn(),
  unapplyCondition: vi.fn(),
  getErrorMessage: vi.fn((_err: unknown, fallback: string) => fallback),
}));

function row(
  condition: Conditions,
  overrides: Partial<CharacterConditionDTO> = {},
): CharacterConditionDTO {
  return {
    condition,
    applied: false,
    source: null,
    sourceFeatureId: null,
    sourceFeatureName: null,
    sourceClassName: null,
    immune: false,
    immuneSource: null,
    ...overrides,
  };
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(characterSheetService.getCharacterConditions).mockResolvedValue([row("PRONE")]);
});

describe("useCharacterConditions", () => {
  it("loads the projection on mount", async () => {
    const { result } = renderHook(() => useCharacterConditions(7, 1, 5));

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(characterSheetService.getCharacterConditions).toHaveBeenCalledWith(7, 1, 5);
    expect(result.current.rows).toHaveLength(1);
    expect(result.current.error).toBeNull();
  });

  it("surfaces an error when the projection fails to load", async () => {
    vi.mocked(characterSheetService.getCharacterConditions).mockRejectedValue(new Error("boom"));

    const { result } = renderHook(() => useCharacterConditions(7, 1, 5));

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.error).not.toBeNull();
  });

  it("replaces the whole row array with the write's response", async () => {
    const after = [row("PRONE", { applied: true, source: "MANUAL" })];
    vi.mocked(characterSheetService.applyCondition).mockResolvedValue(after);
    const { result } = renderHook(() => useCharacterConditions(7, 1, 5));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => {
      await result.current.apply("PRONE");
    });

    expect(characterSheetService.applyCondition).toHaveBeenCalledWith(7, 1, 5, "PRONE");
    expect(result.current.rows).toEqual(after);
    expect(result.current.pendingCondition).toBeNull();
  });

  it("does not change rows until the write resolves", async () => {
    let resolveWrite: (rows: CharacterConditionDTO[]) => void = () => {};
    vi.mocked(characterSheetService.applyCondition).mockReturnValue(
      new Promise((resolve) => {
        resolveWrite = resolve;
      }),
    );
    const { result } = renderHook(() => useCharacterConditions(7, 1, 5));
    await waitFor(() => expect(result.current.loading).toBe(false));
    const before = result.current.rows;

    act(() => {
      void result.current.apply("PRONE");
    });

    // Mid-flight: the row is marked pending but has NOT moved.
    await waitFor(() => expect(result.current.pendingCondition).toBe("PRONE"));
    expect(result.current.rows).toEqual(before);

    await act(async () => {
      resolveWrite([row("PRONE", { applied: true, source: "MANUAL" })]);
    });
    expect(result.current.rows[0].applied).toBe(true);
  });

  it("leaves rows untouched and surfaces an error when a write fails", async () => {
    vi.mocked(characterSheetService.applyCondition).mockRejectedValue(new Error("409"));
    const { result } = renderHook(() => useCharacterConditions(7, 1, 5));
    await waitFor(() => expect(result.current.loading).toBe(false));
    const before = result.current.rows;

    await act(async () => {
      await result.current.apply("PRONE");
    });

    expect(result.current.rows).toEqual(before);
    expect(result.current.error).not.toBeNull();
    expect(result.current.pendingCondition).toBeNull();
  });

  it("refetches after a rejected write so the modal converges on the truth", async () => {
    vi.mocked(characterSheetService.applyCondition).mockRejectedValue(new Error("409"));
    const { result } = renderHook(() => useCharacterConditions(7, 1, 5));
    await waitFor(() => expect(result.current.loading).toBe(false));
    vi.mocked(characterSheetService.getCharacterConditions).mockClear();

    await act(async () => {
      await result.current.apply("PRONE");
    });

    expect(characterSheetService.getCharacterConditions).toHaveBeenCalledTimes(1);
  });

  it("unapply calls the unapply service", async () => {
    vi.mocked(characterSheetService.unapplyCondition).mockResolvedValue([row("PRONE")]);
    const { result } = renderHook(() => useCharacterConditions(7, 1, 5));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => {
      await result.current.unapply("PRONE");
    });

    expect(characterSheetService.unapplyCondition).toHaveBeenCalledWith(7, 1, 5, "PRONE");
  });

  it("ignores a second write while one is in flight", async () => {
    let resolveWrite: (rows: CharacterConditionDTO[]) => void = () => {};
    vi.mocked(characterSheetService.applyCondition).mockReturnValue(
      new Promise((resolve) => {
        resolveWrite = resolve;
      }),
    );
    const { result } = renderHook(() => useCharacterConditions(7, 1, 5));
    await waitFor(() => expect(result.current.loading).toBe(false));

    act(() => {
      void result.current.apply("PRONE");
      void result.current.apply("BLINDED");
    });

    await waitFor(() => expect(result.current.pendingCondition).toBe("PRONE"));
    expect(characterSheetService.applyCondition).toHaveBeenCalledTimes(1);

    // Let the first write settle. If the second call had been queued rather
    // than dropped, it would replay now and applyCondition would be called
    // a second time, with "BLINDED".
    await act(async () => {
      resolveWrite([row("PRONE", { applied: true, source: "MANUAL" })]);
    });

    expect(characterSheetService.applyCondition).toHaveBeenCalledTimes(1);
    expect(characterSheetService.applyCondition).toHaveBeenCalledWith(7, 1, 5, "PRONE");
  });
});
