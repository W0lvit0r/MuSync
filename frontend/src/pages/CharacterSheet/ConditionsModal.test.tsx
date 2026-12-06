import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import ConditionsModal from "./ConditionsModal";
import * as characterSheetService from "@/services/characterSheetService";
import { buildCharacterDTO } from "@/test/characterSheetFixtures";
import { CharacterConditionDTO, Conditions } from "@/types/CharacterSheetTypes";

vi.mock("@/services/characterSheetService", () => ({
  getCharacterConditions: vi.fn(),
  applyCondition: vi.fn(),
  unapplyCondition: vi.fn(),
  getConditionDefinitions: vi.fn(),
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

const definitions = [
  { condition: "BLINDED" as Conditions, label: "Blinded", description: "Can't see anything." },
  { condition: "PRONE" as Conditions, label: "Prone", description: "On the ground." },
  { condition: "CHARMED" as Conditions, label: "Charmed", description: "Beguiled." },
  { condition: "FRIGHTENED" as Conditions, label: "Frightened", description: "Afraid." },
];

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(characterSheetService.getConditionDefinitions).mockResolvedValue(definitions);
  vi.mocked(characterSheetService.getCharacterConditions).mockResolvedValue([
    row("PRONE", { applied: true, source: "MANUAL" }),
    row("BLINDED"),
    row("CHARMED", { immune: true, immuneSource: "DEFENSE" }),
  ]);
});

function renderModal(character = buildCharacterDTO({ strain: 3, tenacity: 10 })) {
  return render(
    <ConditionsModal campaignId={7} userId={5} character={character} onClose={vi.fn()} />,
  );
}

function sectionConditions(section: "applied" | "unapplied"): string[] {
  return within(screen.getByTestId(`conditions-section-${section}`))
    .queryAllByTestId(/^condition-row-/)
    .map((el) => el.getAttribute("data-testid")!.replace("condition-row-", ""));
}

describe("ConditionsModal", () => {
  it("shows Strain and Tenacity as two read-only rows", async () => {
    // Tenacity is deliberately NOT 10 here: the spec pins Strain's
    // denominator to character.tenacity (not a literal 10), and with
    // tenacity: 10 a hardcoded "/10" would be indistinguishable from the
    // real field and this test would pass against either implementation.
    renderModal(buildCharacterDTO({ strain: 3, tenacity: 7 }));

    const header = await screen.findByTestId("conditions-section-header");
    expect(within(header).getByText(/Strain/)).toBeInTheDocument();
    expect(within(header).getByText("3/7")).toBeInTheDocument();
    expect(within(header).getByText(/Tenacity/)).toBeInTheDocument();
    expect(within(header).getByText("7/7")).toBeInTheDocument();
    // Read-only: not a disabled control, no control at all.
    expect(within(header).queryByRole("button")).not.toBeInTheDocument();
  });

  it("buckets applied and unapplied conditions, each alphabetical", async () => {
    renderModal();

    await waitFor(() => expect(sectionConditions("applied")).toEqual(["PRONE"]));
    expect(sectionConditions("unapplied")).toEqual(["BLINDED", "CHARMED"]);
  });

  it("shows None for an empty section", async () => {
    vi.mocked(characterSheetService.getCharacterConditions).mockResolvedValue([row("BLINDED")]);
    renderModal();

    const applied = await screen.findByTestId("conditions-section-applied");
    expect(within(applied).getByText("None")).toBeInTheDocument();
  });

  it("reveals a description when the name is clicked, and hides it again", async () => {
    const user = userEvent.setup();
    renderModal();
    await screen.findByTestId("condition-row-BLINDED");

    await user.click(screen.getByRole("button", { name: "Blinded" }));
    expect(await screen.findByText("Can't see anything.")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Blinded" }));
    await waitFor(() =>
      expect(screen.queryByText("Can't see anything.")).not.toBeInTheDocument(),
    );
  });

  it("applies a condition and moves it to the applied section", async () => {
    const user = userEvent.setup();
    vi.mocked(characterSheetService.applyCondition).mockResolvedValue([
      row("PRONE", { applied: true, source: "MANUAL" }),
      row("BLINDED", { applied: true, source: "MANUAL" }),
      row("CHARMED", { immune: true, immuneSource: "DEFENSE" }),
    ]);
    renderModal();
    const blinded = await screen.findByTestId("condition-row-BLINDED");

    await user.click(within(blinded).getByRole("button", { name: "Apply" }));

    await waitFor(() => expect(sectionConditions("applied")).toEqual(["BLINDED", "PRONE"]));
    expect(characterSheetService.applyCondition).toHaveBeenCalledWith(7, 1, 5, "BLINDED");
  });

  it("does not move the row before the write resolves", async () => {
    const user = userEvent.setup();
    let resolveWrite: (rows: CharacterConditionDTO[]) => void = () => {};
    vi.mocked(characterSheetService.applyCondition).mockReturnValue(
      new Promise((resolve) => {
        resolveWrite = resolve;
      }),
    );
    renderModal();
    const blinded = await screen.findByTestId("condition-row-BLINDED");

    await user.click(within(blinded).getByRole("button", { name: "Apply" }));

    // Still unapplied while the request is in flight.
    expect(sectionConditions("unapplied")).toContain("BLINDED");
    expect(sectionConditions("applied")).not.toContain("BLINDED");
    // Both controls on the pending row disable -- not just apply/unapply.
    expect(within(blinded).getByRole("button", { name: "Apply" })).toBeDisabled();
    expect(within(blinded).getByRole("button", { name: "Blinded" })).toBeDisabled();

    resolveWrite([
      row("PRONE", { applied: true, source: "MANUAL" }),
      row("BLINDED", { applied: true, source: "MANUAL" }),
      row("CHARMED", { immune: true, immuneSource: "DEFENSE" }),
    ]);
    await waitFor(() => expect(sectionConditions("applied")).toContain("BLINDED"));
  });

  it("leaves the row in place and shows an error when the write fails", async () => {
    const user = userEvent.setup();
    vi.mocked(characterSheetService.applyCondition).mockRejectedValue(new Error("409"));
    renderModal();
    const blinded = await screen.findByTestId("condition-row-BLINDED");

    await user.click(within(blinded).getByRole("button", { name: "Apply" }));

    await waitFor(() =>
      expect(screen.getByText(/Failed to change this condition/)).toBeInTheDocument(),
    );
    expect(sectionConditions("unapplied")).toContain("BLINDED");
  });

  it("disables apply for an immune condition and explains which source", async () => {
    renderModal();
    const charmed = await screen.findByTestId("condition-row-CHARMED");

    expect(within(charmed).getByRole("button", { name: "Apply" })).toBeDisabled();
    expect(within(charmed).getByText("Immune — from this character's defenses")).toBeInTheDocument();
  });

  it("keeps Unapply live with no immunity caption for a manually applied condition the character is now immune to", async () => {
    // { applied: true, source: MANUAL, immune: true }: immunity blocks
    // applying, never removing, so the control must stay live -- and the
    // caption must NOT claim "Immune" under a control the player can in
    // fact still use.
    vi.mocked(characterSheetService.getCharacterConditions).mockResolvedValue([
      row("FRIGHTENED", {
        applied: true,
        source: "MANUAL",
        immune: true,
        immuneSource: "DEFENSE",
      }),
    ]);
    renderModal();
    const frightened = await screen.findByTestId("condition-row-FRIGHTENED");

    expect(within(frightened).getByRole("button", { name: "Unapply" })).toBeEnabled();
    expect(within(frightened).queryByText(/Immune/)).not.toBeInTheDocument();
  });

  it("suppresses both sections instead of showing None when conditions fail to load", async () => {
    vi.mocked(characterSheetService.getCharacterConditions).mockRejectedValue(new Error("boom"));
    renderModal();

    await screen.findByText(/Failed to load conditions/);
    expect(screen.queryByText("None")).not.toBeInTheDocument();
    expect(screen.queryByTestId("conditions-section-applied")).not.toBeInTheDocument();
    expect(screen.queryByTestId("conditions-section-unapplied")).not.toBeInTheDocument();
  });

  it("wires aria-expanded on the name button and aria-describedby on a disabled control's reason", async () => {
    const user = userEvent.setup();
    renderModal();
    const charmed = await screen.findByTestId("condition-row-CHARMED");
    const nameButton = within(charmed).getByRole("button", { name: "Charmed" });
    const applyButton = within(charmed).getByRole("button", { name: "Apply" });

    expect(nameButton).toHaveAttribute("aria-expanded", "false");
    const describedBy = applyButton.getAttribute("aria-describedby");
    expect(describedBy).toBeTruthy();
    expect(document.getElementById(describedBy!)).toHaveTextContent(
      "Immune — from this character's defenses",
    );

    await user.click(nameButton);
    expect(nameButton).toHaveAttribute("aria-expanded", "true");
  });

  it("disables unapply for a feature-granted condition and names the feature", async () => {
    vi.mocked(characterSheetService.getCharacterConditions).mockResolvedValue([
      row("FRIGHTENED", {
        applied: true,
        source: "FEATURE",
        sourceFeatureId: 40,
        sourceFeatureName: "Rage",
        sourceClassName: "Barbarian",
      }),
    ]);
    renderModal();
    const frightened = await screen.findByTestId("condition-row-FRIGHTENED");

    expect(within(frightened).getByRole("button", { name: "Unapply" })).toBeDisabled();
    expect(within(frightened).getByText("Granted by Rage (Barbarian)")).toBeInTheDocument();
  });

  it("renders the list with fallback labels when descriptions fail to load", async () => {
    vi.mocked(characterSheetService.getConditionDefinitions).mockRejectedValue(new Error("boom"));
    renderModal();

    expect(await screen.findByRole("button", { name: "Blinded" })).toBeInTheDocument();
    expect(screen.queryByText(/Failed to load/)).not.toBeInTheDocument();
  });

  it("shows an error when the conditions themselves fail to load", async () => {
    vi.mocked(characterSheetService.getCharacterConditions).mockRejectedValue(new Error("boom"));
    renderModal();

    expect(await screen.findByText(/Failed to load conditions/)).toBeInTheDocument();
  });
});
