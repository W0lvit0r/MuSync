import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import FeatureFormModal from "./FeatureFormModal";
import { FeatureDTO } from "@/types/ClassesTypes";

describe("FeatureFormModal", () => {
  it("labels the level field with levelLabel", () => {
    render(<FeatureFormModal levelLabel="Character level" onClose={() => {}} onSubmit={async () => {}} />);
    expect(screen.getByText("Character level")).toBeInTheDocument();
  });

  it("submits level/description with no maxUses/regainAt when Limited use is unchecked", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Unarmored Defense" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Unarmored Defense" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      kind: "GRANTED",
      level: 1,
      name: "Unarmored Defense",
      description: "Unarmored Defense",
    });
  });

  it("submits a FLAT formula and regainAt together when Limited use is checked, with no maxUses key", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Rage" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByLabelText("Limited use?"));
    expect(screen.getByLabelText("Uses source")).toHaveValue("FLAT");
    fireEvent.change(screen.getByLabelText("Max uses"), { target: { value: "2" } });
    fireEvent.change(screen.getByLabelText("Regains at"), { target: { value: "LONG_REST" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      kind: "GRANTED",
      level: 1,
      name: "Rage",
      description: "Rage",
      usesSource: "FLAT",
      usesFlat: 2,
      useRows: [],
      regainAt: "LONG_REST",
    });
    const sent = onSubmit.mock.calls[0][0];
    expect(sent).not.toHaveProperty("maxUses");
  });

  it("submits an ABILITY_MODIFIER formula with its ability and an optional bonus", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Divine Sense" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Divine Sense" } });
    fireEvent.click(screen.getByLabelText("Limited use?"));
    fireEvent.change(screen.getByLabelText("Uses source"), { target: { value: "ABILITY_MODIFIER" } });
    fireEvent.change(screen.getByLabelText("Ability"), { target: { value: "CHA" } });
    fireEvent.change(screen.getByLabelText("Bonus"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Regains at"), { target: { value: "LONG_REST" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      kind: "GRANTED",
      level: 1,
      name: "Divine Sense",
      description: "Divine Sense",
      usesSource: "ABILITY_MODIFIER",
      usesAbility: "CHA",
      usesFlat: 1,
      useRows: [],
      regainAt: "LONG_REST",
    });
  });

  it("omits usesFlat for ABILITY_MODIFIER when the bonus is left empty", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Divine Sense" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Divine Sense" } });
    fireEvent.click(screen.getByLabelText("Limited use?"));
    fireEvent.change(screen.getByLabelText("Uses source"), { target: { value: "ABILITY_MODIFIER" } });
    fireEvent.change(screen.getByLabelText("Ability"), { target: { value: "CHA" } });
    fireEvent.change(screen.getByLabelText("Regains at"), { target: { value: "LONG_REST" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      kind: "GRANTED",
      level: 1,
      name: "Divine Sense",
      description: "Divine Sense",
      usesSource: "ABILITY_MODIFIER",
      usesAbility: "CHA",
      useRows: [],
      regainAt: "LONG_REST",
    });
    const sent = onSubmit.mock.calls[0][0];
    expect(sent).not.toHaveProperty("usesFlat");
  });

  it("submits a PER_LEVEL formula with its multiplier and no usesFlat/usesAbility", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Ki" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "7" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Ki" } });
    fireEvent.click(screen.getByLabelText("Limited use?"));
    fireEvent.change(screen.getByLabelText("Uses source"), { target: { value: "PER_LEVEL" } });
    fireEvent.change(screen.getByLabelText("Multiplier"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Regains at"), { target: { value: "SHORT_REST" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      kind: "GRANTED",
      level: 7,
      name: "Ki",
      description: "Ki",
      usesSource: "PER_LEVEL",
      usesPerLevelMultiplier: 1,
      useRows: [],
      regainAt: "SHORT_REST",
    });
    const sent = onSubmit.mock.calls[0][0];
    expect(sent).not.toHaveProperty("usesFlat");
    expect(sent).not.toHaveProperty("usesAbility");
  });

  it("adds a level-override row and sends it in useRows", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Rage" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByLabelText("Limited use?"));
    fireEvent.change(screen.getByLabelText("Max uses"), { target: { value: "2" } });
    fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
    fireEvent.change(screen.getByLabelText("Use row 1 level"), { target: { value: "3" } });
    fireEvent.change(screen.getByLabelText("Use row 1 max uses"), { target: { value: "3" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith(
      expect.objectContaining({
        usesSource: "FLAT",
        usesFlat: 2,
        useRows: [{ level: 3, maxUses: 3 }],
      }),
    );
  });

  it("refuses a FLAT formula with usesFlat below 1", () => {
    const onSubmit = vi.fn();
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Rage" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByLabelText("Limited use?"));
    fireEvent.change(screen.getByLabelText("Max uses"), { target: { value: "0" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(screen.getByText("usesFlat must be a positive integer")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("refuses a PER_LEVEL formula with a multiplier below 1", () => {
    const onSubmit = vi.fn();
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Ki" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Ki" } });
    fireEvent.click(screen.getByLabelText("Limited use?"));
    fireEvent.change(screen.getByLabelText("Uses source"), { target: { value: "PER_LEVEL" } });
    fireEvent.change(screen.getByLabelText("Multiplier"), { target: { value: "0" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(screen.getByText("usesPerLevelMultiplier must be a positive integer")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("refuses an ABILITY_MODIFIER formula with no ability selected", () => {
    const onSubmit = vi.fn();
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Divine Sense" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Divine Sense" } });
    fireEvent.click(screen.getByLabelText("Limited use?"));
    fireEvent.change(screen.getByLabelText("Uses source"), { target: { value: "ABILITY_MODIFIER" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(
      screen.getByText("usesAbility is required when usesSource is ABILITY_MODIFIER"),
    ).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("refuses use rows that don't strictly increase in level", () => {
    const onSubmit = vi.fn();
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Rage" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByLabelText("Limited use?"));
    fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
    fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
    fireEvent.change(screen.getByLabelText("Use row 2 level"), { target: { value: "1" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(screen.getByText("use row levels must be strictly increasing")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("refuses a use row's maxUses below 1", () => {
    const onSubmit = vi.fn();
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Rage" } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByLabelText("Limited use?"));
    fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
    fireEvent.change(screen.getByLabelText("Use row 1 max uses"), { target: { value: "0" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(
      screen.getByText("a use row's maxUses must be at least 1, or null for unlimited"),
    ).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("pre-fills from an existing feature and shows the limited-use fields", () => {
    const feature: FeatureDTO = {
      id: 10, name: "Rage", level: 1, description: "Rage", maxUses: 2, regainAt: "LONG_REST", actions: [], passives: [], kind: "GRANTED", options: [], pickCounts: [],
    };
    render(<FeatureFormModal initial={feature} onClose={vi.fn()} onSubmit={vi.fn()} />);

    expect(screen.getByLabelText("Name")).toHaveValue("Rage");
    expect(screen.getByLabelText("Level")).toHaveValue(1);
    expect(screen.getByLabelText("Description")).toHaveValue("Rage");
    expect(screen.getByLabelText("Limited use?")).toBeChecked();
    expect(screen.getByLabelText("Uses source")).toHaveValue("FLAT");
    expect(screen.getByLabelText("Max uses")).toHaveValue(2);
  });

  it("re-submitting a legacy feature (loaded as FLAT) sends the formula shape, never maxUses", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const feature: FeatureDTO = {
      id: 10, name: "Rage", level: 1, description: "Rage", maxUses: 2, regainAt: "LONG_REST", actions: [], passives: [], kind: "GRANTED", options: [], pickCounts: [],
    };
    render(<FeatureFormModal initial={feature} onClose={vi.fn()} onSubmit={onSubmit} />);
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith(
      expect.objectContaining({ usesSource: "FLAT", usesFlat: 2, useRows: [], regainAt: "LONG_REST" }),
    );
    const sent = onSubmit.mock.calls[0][0];
    expect(sent).not.toHaveProperty("maxUses");
  });

  it("unticking Limited use on a formula feature sends clearUses and no uses fields", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const feature: FeatureDTO = {
      id: 10, name: "Bardic Inspiration", level: 1, description: "Inspire", maxUses: null, regainAt: "LONG_REST",
      usesSource: "ABILITY_MODIFIER", usesAbility: "CHA", usesFlat: null, usesPerLevelMultiplier: null,
      useRows: [{ level: 5, maxUses: 6 }],
      actions: [], passives: [], kind: "GRANTED", options: [], pickCounts: [],
    };
    render(<FeatureFormModal initial={feature} onClose={vi.fn()} onSubmit={onSubmit} />);
    fireEvent.click(screen.getByLabelText("Limited use?"));
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      kind: "GRANTED",
      level: 1,
      name: "Bardic Inspiration",
      description: "Inspire",
      clearUses: true,
    });
  });

  it("never sends clearUses for a feature that had no uses", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const feature: FeatureDTO = {
      id: 10, name: "Darkvision", level: 1, description: "See", maxUses: null, regainAt: null,
      actions: [], passives: [], kind: "GRANTED", options: [], pickCounts: [],
    };
    render(<FeatureFormModal initial={feature} onClose={vi.fn()} onSubmit={onSubmit} />);
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit.mock.calls[0][0]).not.toHaveProperty("clearUses");
  });

  it("shows the thrown error message and does not close on failure", async () => {
    const onSubmit = vi.fn().mockRejectedValue(new Error("Both-or-neither."));
    const onClose = vi.fn();
    render(<FeatureFormModal onClose={onClose} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Rage" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(await screen.findByText("Both-or-neither.")).toBeInTheDocument();
    expect(onClose).not.toHaveBeenCalled();
  });

  it("submits the name alongside the description", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "  Rage  " } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "You fly into a rage." } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      kind: "GRANTED",
      level: 1,
      name: "Rage",
      description: "You fly into a rage.",
    });
  });

  it("refuses to submit a blank name", async () => {
    const onSubmit = vi.fn();
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText("Name is required.")).toBeInTheDocument();
  });

  it("refuses to submit a name over 120 characters", async () => {
    const onSubmit = vi.fn();
    render(<FeatureFormModal onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "a".repeat(121) } });
    fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Rage" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText("Name must be at most 120 characters.")).toBeInTheDocument();
  });

  describe("kinds and pick counts", () => {
    function fillBasics(level: string) {
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Fighting Style" } });
      fireEvent.change(screen.getByLabelText("Level"), { target: { value: level } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Pick a style." } });
    }

    it("offers the allowed kinds and switches to a pick-count editor for Choice", () => {
      render(
        <FeatureFormModal allowedKinds={["GRANTED", "CHOICE"]} onClose={vi.fn()} onSubmit={vi.fn()} />,
      );
      const select = screen.getByLabelText("Kind");
      const options = Array.from(select.querySelectorAll("option")).map((o) => o.textContent);
      expect(options).toEqual(["Granted", "Choice"]);
      expect(screen.getByLabelText("Limited use?")).toBeInTheDocument();

      fireEvent.change(select, { target: { value: "CHOICE" } });

      expect(screen.getByLabelText("Pick-count row 1 level")).toHaveValue(1);
      expect(screen.getByLabelText("Pick-count row 1 picks")).toHaveValue(1);
      expect(screen.queryByLabelText("Pick-count row 2 level")).toBeNull();
      expect(screen.queryByLabelText("Limited use?")).toBeNull();
    });

    it("has no Kind picker when only one kind is allowed", () => {
      render(<FeatureFormModal onClose={vi.fn()} onSubmit={vi.fn()} />);
      expect(screen.queryByLabelText("Kind")).toBeNull();
    });

    it("submits a Choice with its pick counts and no uses", async () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      render(
        <FeatureFormModal allowedKinds={["GRANTED", "CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />,
      );
      fillBasics("3");
      // Limited use ticked while still Granted must not leak into the Choice.
      fireEvent.click(screen.getByLabelText("Limited use?"));
      fireEvent.change(screen.getByLabelText("Kind"), { target: { value: "CHOICE" } });
      fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
      fireEvent.change(screen.getByLabelText("Pick-count row 2 level"), { target: { value: "6" } });
      fireEvent.change(screen.getByLabelText("Pick-count row 2 picks"), { target: { value: "2" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(onSubmit).toHaveBeenCalledWith({
        kind: "CHOICE",
        level: 3,
        name: "Fighting Style",
        description: "Pick a style.",
        pickCounts: [
          { level: 3, picks: 1 },
          { level: 6, picks: 2 },
        ],
        // D22: a non-feat CHOICE now sends its Selection type explicitly too;
        // the backend treats an explicit OPTIONS the same as an absent one.
        selectionType: "OPTIONS",
      });
      const sent = onSubmit.mock.calls[0][0];
      expect(sent).not.toHaveProperty("maxUses");
      expect(sent).not.toHaveProperty("regainAt");
    });

    it("moves the first pick-count row along with the level", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      render(
        <FeatureFormModal allowedKinds={["GRANTED", "CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />,
      );
      fillBasics("3");
      fireEvent.change(screen.getByLabelText("Kind"), { target: { value: "CHOICE" } });
      fireEvent.change(screen.getByLabelText("Level"), { target: { value: "4" } });

      expect(screen.getByLabelText("Pick-count row 1 level")).toHaveValue(4);
      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      expect(onSubmit).toHaveBeenCalledWith(
        expect.objectContaining({ level: 4, pickCounts: [{ level: 4, picks: 1 }] }),
      );
    });

    it("refuses pick counts that go down", () => {
      const onSubmit = vi.fn();
      render(
        <FeatureFormModal allowedKinds={["GRANTED", "CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />,
      );
      fillBasics("3");
      fireEvent.change(screen.getByLabelText("Kind"), { target: { value: "CHOICE" } });
      fireEvent.change(screen.getByLabelText("Pick-count row 1 picks"), { target: { value: "2" } });
      fireEvent.click(screen.getByRole("button", { name: "+ Add row" }));
      fireEvent.change(screen.getByLabelText("Pick-count row 2 level"), { target: { value: "5" } });
      fireEvent.change(screen.getByLabelText("Pick-count row 2 picks"), { target: { value: "1" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(screen.getByText("Picks can't go down at a higher level.")).toBeInTheDocument();
      expect(onSubmit).not.toHaveBeenCalled();
    });

    it("shows an edited Choice's kind as text and sends its edited rows", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      const choice: FeatureDTO = {
        id: 20, kind: "CHOICE", name: "Fighting Style", level: 1, description: "Pick a style.",
        maxUses: null, regainAt: null, actions: [], passives: [], options: [],
        pickCounts: [{ level: 1, picks: 1 }],
      };
      render(
        <FeatureFormModal
          initial={choice}
          allowedKinds={["GRANTED", "CHOICE"]}
          onClose={vi.fn()}
          onSubmit={onSubmit}
        />,
      );
      expect(screen.queryByLabelText("Kind")).toBeNull();
      expect(screen.getByText("Choice")).toBeInTheDocument();

      fireEvent.change(screen.getByLabelText("Pick-count row 1 picks"), { target: { value: "2" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(onSubmit).toHaveBeenCalledWith(
        expect.objectContaining({ kind: "CHOICE", pickCounts: [{ level: 1, picks: 2 }] }),
      );
    });

    it("option variant has no Kind or Level and submits an OPTION", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      render(<FeatureFormModal variant="option" onClose={vi.fn()} onSubmit={onSubmit} />);
      expect(screen.getByText("New Option")).toBeInTheDocument();
      expect(screen.queryByLabelText("Kind")).toBeNull();
      expect(screen.queryByLabelText("Level")).toBeNull();

      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Archery" } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "+2 to ranged." } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(onSubmit).toHaveBeenCalledWith({
        kind: "OPTION",
        level: 1,
        name: "Archery",
        description: "+2 to ranged.",
      });
      const sent = onSubmit.mock.calls[0][0];
      expect(sent).not.toHaveProperty("maxUses");
      expect(sent).not.toHaveProperty("pickCounts");
    });

    it("option variant sends uses when limited", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      render(<FeatureFormModal variant="option" onClose={vi.fn()} onSubmit={onSubmit} />);
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Archery" } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "+2 to ranged." } });
      fireEvent.click(screen.getByLabelText("Limited use?"));
      fireEvent.change(screen.getByLabelText("Max uses"), { target: { value: "3" } });
      fireEvent.change(screen.getByLabelText("Regains at"), { target: { value: "SHORT_REST" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(onSubmit).toHaveBeenCalledWith({
        kind: "OPTION",
        level: 1,
        name: "Archery",
        description: "+2 to ranged.",
        usesSource: "FLAT",
        usesFlat: 3,
        useRows: [],
        regainAt: "SHORT_REST",
      });
      const sent = onSubmit.mock.calls[0][0];
      expect(sent).not.toHaveProperty("maxUses");
    });

    it("option variant keeps an edited option's level and titles itself Edit Option", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      const option: FeatureDTO = {
        id: 21, kind: "OPTION", name: "Archery", level: 3, description: "+2 to ranged.",
        maxUses: null, regainAt: null, actions: [], passives: [], options: [], pickCounts: [],
      };
      render(<FeatureFormModal variant="option" initial={option} onClose={vi.fn()} onSubmit={onSubmit} />);
      expect(screen.getByText("Edit Option")).toBeInTheDocument();
      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      expect(onSubmit).toHaveBeenCalledWith({
        kind: "OPTION",
        level: 3,
        name: "Archery",
        description: "+2 to ranged.",
      });
    });

    it("refuses a level below minLevel", () => {
      const onSubmit = vi.fn();
      render(<FeatureFormModal minLevel={3} onClose={vi.fn()} onSubmit={onSubmit} />);
      fillBasics("2");
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(screen.getByText("Level must be at least 3.")).toBeInTheDocument();
      expect(onSubmit).not.toHaveBeenCalled();
    });

    it("starts a new feature at minLevel, with the first pick-count row there too", () => {
      render(
        <FeatureFormModal
          minLevel={3}
          allowedKinds={["GRANTED", "CHOICE"]}
          onClose={vi.fn()}
          onSubmit={vi.fn()}
        />,
      );
      expect(screen.getByLabelText("Level")).toHaveValue(3);

      fireEvent.change(screen.getByLabelText("Kind"), { target: { value: "CHOICE" } });
      expect(screen.getByLabelText("Pick-count row 1 level")).toHaveValue(3);
    });

    it("sends no uses for a Subclass Selection even with Limited use ticked beforehand", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      render(
        <FeatureFormModal
          allowedKinds={["GRANTED", "CHOICE", "SUBCLASS_SELECTION"]}
          onClose={vi.fn()}
          onSubmit={onSubmit}
        />,
      );
      fillBasics("3");
      fireEvent.click(screen.getByLabelText("Limited use?"));
      fireEvent.change(screen.getByLabelText("Kind"), { target: { value: "SUBCLASS_SELECTION" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(onSubmit).toHaveBeenCalledWith({
        kind: "SUBCLASS_SELECTION",
        level: 3,
        name: "Fighting Style",
        description: "Pick a style.",
      });
      const sent = onSubmit.mock.calls[0][0];
      expect(sent).not.toHaveProperty("maxUses");
      expect(sent).not.toHaveProperty("regainAt");
    });

    it("a Choice outside feat mode still offers a Selection type and sends OPTIONS explicitly (D22)", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      render(<FeatureFormModal allowedKinds={["GRANTED", "CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />);

      fireEvent.change(screen.getByLabelText("Kind"), { target: { value: "CHOICE" } });
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Fighting Style" } });
      fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Pick a style." } });
      expect(screen.getByLabelText("Selection type")).toHaveValue("OPTIONS");
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      const sent = onSubmit.mock.calls[0][0];
      expect(sent).toHaveProperty("selectionType", "OPTIONS");
    });

    it("a non-feat Choice can be authored as an ABILITY Selection with its multi-row pick counts", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      render(<FeatureFormModal allowedKinds={["GRANTED", "CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />);

      fireEvent.change(screen.getByLabelText("Kind"), { target: { value: "CHOICE" } });
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Ability Score Improvement" } });
      fireEvent.change(screen.getByLabelText("Level"), { target: { value: "4" } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "+2 to one or +1 to two." } });
      fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "ABILITY" } });
      fireEvent.click(screen.getByRole("button", { name: "STR" }));
      fireEvent.click(screen.getByRole("button", { name: "CON" }));
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(onSubmit).toHaveBeenCalledWith({
        kind: "CHOICE",
        level: 4,
        name: "Ability Score Improvement",
        description: "+2 to one or +1 to two.",
        pickCounts: [{ level: 4, picks: 1 }],
        selectionType: "ABILITY",
        abilities: ["STR", "CON"],
        abilityPurpose: "SCORE_INCREASE",
        allowRepeat: false,
      });
    });

    it("a non-feat PROFICIENCY Choice carries its category and blocks the save without one", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      render(<FeatureFormModal allowedKinds={["GRANTED", "CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />);

      fireEvent.change(screen.getByLabelText("Kind"), { target: { value: "CHOICE" } });
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Tool Proficiency" } });
      fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Pick a tool." } });
      fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "PROFICIENCY" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(
        screen.getByText("a Proficiency Selection needs a proficiencyCategory"),
      ).toBeInTheDocument();
      expect(onSubmit).not.toHaveBeenCalled();

      fireEvent.change(screen.getByLabelText("Category"), { target: { value: "TOOL" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(onSubmit).toHaveBeenCalledWith(
        expect.objectContaining({ selectionType: "PROFICIENCY", proficiencyCategory: "TOOL" }),
      );
    });

    it("a non-feat SPELLS Choice offers the spell classes and sends the picked one", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      render(
        <FeatureFormModal
          allowedKinds={["GRANTED", "CHOICE"]}
          spellClasses={[{ id: 4, name: "Wizard" }]}
          onClose={vi.fn()}
          onSubmit={onSubmit}
        />,
      );

      fireEvent.change(screen.getByLabelText("Kind"), { target: { value: "CHOICE" } });
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Cantrips" } });
      fireEvent.change(screen.getByLabelText("Level"), { target: { value: "1" } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Two cantrips." } });
      fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "SPELLS" } });
      expect(screen.getByRole("option", { name: "Wizard" })).toBeInTheDocument();
      fireEvent.change(screen.getByLabelText("Spell class"), { target: { value: "4" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      const sent = onSubmit.mock.calls[0][0];
      expect(sent).toHaveProperty("selectionType", "SPELLS");
      expect(sent).toHaveProperty("spellLevel", 0);
      expect(sent).toHaveProperty("spellClassId", 4);
    });

    it("submitsAndLoadsTheSpellSettings", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      const choice: FeatureDTO = {
        id: 30, kind: "CHOICE", name: "Ritual", level: 1, description: "One ritual.",
        maxUses: null, regainAt: null, actions: [], passives: [], options: [],
        pickCounts: [{ level: 1, picks: 1 }],
        selectionType: "SPELLS", spellLevel: 1, spellClassId: 4, ritualOnly: true,
        spellAccess: "LIMITED", spellUses: 2, spellRegainAt: "SHORT_REST",
      };
      render(
        <FeatureFormModal
          initial={choice}
          spellClasses={[{ id: 4, name: "Wizard" }]}
          onClose={vi.fn()}
          onSubmit={onSubmit}
        />,
      );

      expect(screen.getByLabelText("Ritual spells only")).toBeChecked();
      expect(screen.getByLabelText("Availability")).toHaveValue("LIMITED");
      expect(screen.getByLabelText("Uses")).toHaveValue(2);
      expect(screen.getByLabelText("Regains on")).toHaveValue("SHORT_REST");

      fireEvent.change(screen.getByLabelText("Uses"), { target: { value: "3" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      expect(onSubmit).toHaveBeenLastCalledWith(
        expect.objectContaining({
          selectionType: "SPELLS", spellLevel: 1, spellClassId: 4, ritualOnly: true,
          spellAccess: "LIMITED", spellUses: 3, spellRegainAt: "SHORT_REST",
        }),
      );
    });

    it("switchingBackToAlwaysSendsNoStaleUsesOrRest", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      const choice: FeatureDTO = {
        id: 30, kind: "CHOICE", name: "Ritual", level: 1, description: "One ritual.",
        maxUses: null, regainAt: null, actions: [], passives: [], options: [],
        pickCounts: [{ level: 1, picks: 1 }],
        selectionType: "SPELLS", spellLevel: 1, spellClassId: 4, ritualOnly: true,
        spellAccess: "LIMITED", spellUses: 2, spellRegainAt: "SHORT_REST",
      };
      render(<FeatureFormModal initial={choice} onClose={vi.fn()} onSubmit={onSubmit} />);

      fireEvent.change(screen.getByLabelText("Availability"), { target: { value: "ALWAYS" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      const sent = onSubmit.mock.calls[0][0];
      expect(sent).toHaveProperty("ritualOnly", true);
      for (const key of ["spellAccess", "spellUses", "spellRegainAt"]) expect(sent).not.toHaveProperty(key);
    });

    it("submitsNoSpellSettingsForAnOldSelection", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      const choice: FeatureDTO = {
        id: 31, kind: "CHOICE", name: "Cantrips", level: 1, description: "Two.",
        maxUses: null, regainAt: null, actions: [], passives: [], options: [],
        pickCounts: [{ level: 1, picks: 2 }],
        selectionType: "SPELLS", spellLevel: 0, spellClassId: null, ritualOnly: false, attackRollOnly: false,
        spellAccess: null, spellUses: null, spellRegainAt: null,
      };
      render(<FeatureFormModal initial={choice} onClose={vi.fn()} onSubmit={onSubmit} />);
      expect(screen.getByLabelText("Availability")).toHaveValue("ALWAYS");
      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      const sent = onSubmit.mock.calls[0][0];
      for (const key of ["spellAccess", "spellUses", "spellRegainAt", "ritualOnly", "attackRollOnly"]) {
        expect(sent).not.toHaveProperty(key);
      }
    });

    it("shows the Selection type as locked text when editing an existing non-feat Choice", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      const choice: FeatureDTO = {
        id: 22, kind: "CHOICE", name: "Fighting Style", level: 1, description: "Pick a style.",
        maxUses: null, regainAt: null, actions: [], passives: [], options: [],
        pickCounts: [{ level: 1, picks: 1 }], selectionType: "OPTIONS",
      };
      render(
        <FeatureFormModal
          initial={choice}
          allowedKinds={["GRANTED", "CHOICE"]}
          onClose={vi.fn()}
          onSubmit={onSubmit}
        />,
      );

      expect(screen.queryByLabelText("Selection type")).toBeNull();
      expect(screen.getByText("Options")).toBeInTheDocument();
    });
  });
});

describe("FeatureFormModal in feat mode", () => {
  const FEAT_MODE = { classes: [] };

  it("hides the level and sends level 1 (feats D5)", () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(
      <FeatureFormModal featMode={FEAT_MODE} allowedKinds={["GRANTED", "CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />,
    );
    expect(screen.queryByLabelText("Level")).toBeNull();

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Tough" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "+2 HP per level." } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      kind: "GRANTED",
      level: 1,
      name: "Tough",
      description: "+2 HP per level.",
    });
  });

  it("calls a CHOICE a Selection with one pick count at level 1 (D8)", () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(
      <FeatureFormModal featMode={FEAT_MODE} allowedKinds={["GRANTED", "CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />,
    );
    expect(screen.getByRole("option", { name: "Selection" })).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Kind"), { target: { value: "CHOICE" } });
    expect(screen.getByText("New Selection")).toBeInTheDocument();
    expect(screen.queryByLabelText("Pick-count row 1 picks")).toBeNull();

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Spell List" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Pick a class list." } });
    fireEvent.change(screen.getByLabelText("Picks"), { target: { value: "2" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith(
      expect.objectContaining({ kind: "CHOICE", level: 1, pickCounts: [{ level: 1, picks: 2 }] }),
    );
  });

  it("creates an ability Selection with its set, purpose and repeat flag", () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal featMode={FEAT_MODE} allowedKinds={["CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Ability Score Increase" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "+2 to one or +1 to two." } });
    fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "ABILITY" } });
    fireEvent.click(screen.getByRole("button", { name: "STR" }));
    fireEvent.click(screen.getByRole("button", { name: "CON" }));
    fireEvent.click(screen.getByLabelText("Allow the same ability twice"));
    fireEvent.change(screen.getByLabelText("Picks"), { target: { value: "2" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      kind: "CHOICE",
      level: 1,
      name: "Ability Score Increase",
      description: "+2 to one or +1 to two.",
      pickCounts: [{ level: 1, picks: 2 }],
      selectionType: "ABILITY",
      abilities: ["STR", "CON"],
      abilityPurpose: "SCORE_INCREASE",
      allowRepeat: true,
    });
  });

  it("refuses more picks than allowed abilities without repeat (D8)", () => {
    const onSubmit = vi.fn();
    render(<FeatureFormModal featMode={FEAT_MODE} allowedKinds={["CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Resilient" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "One ability." } });
    fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "ABILITY" } });
    fireEvent.click(screen.getByRole("button", { name: "STR" }));
    fireEvent.change(screen.getByLabelText("Picks"), { target: { value: "2" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(
      screen.getByText("Picks can't exceed the 1 allowed ability unless the same ability may be picked twice."),
    ).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("refuses more than 2x the allowed abilities even with repeat (controller ruling 1)", () => {
    const onSubmit = vi.fn();
    render(<FeatureFormModal featMode={FEAT_MODE} allowedKinds={["CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Resilient" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "One ability." } });
    fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "ABILITY" } });
    fireEvent.click(screen.getByRole("button", { name: "STR" }));
    fireEvent.click(screen.getByRole("button", { name: "CON" }));
    fireEvent.click(screen.getByLabelText("Allow the same ability twice"));
    fireEvent.change(screen.getByLabelText("Picks"), { target: { value: "5" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(
      screen.getByText("Picks can't exceed twice the 2 allowed abilities (4) even with repeats allowed."),
    ).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("accepts exactly 2x the allowed abilities with repeat (controller ruling 1)", () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal featMode={FEAT_MODE} allowedKinds={["CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Resilient" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "One ability." } });
    fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "ABILITY" } });
    fireEvent.click(screen.getByRole("button", { name: "STR" }));
    fireEvent.click(screen.getByRole("button", { name: "CON" }));
    fireEvent.click(screen.getByLabelText("Allow the same ability twice"));
    fireEvent.change(screen.getByLabelText("Picks"), { target: { value: "4" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith(
      expect.objectContaining({ selectionType: "ABILITY", abilities: ["STR", "CON"], allowRepeat: true }),
    );
  });

  it("creates a spell Selection with a level and a class", () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(
      <FeatureFormModal
        featMode={{ classes: [{ id: 4, name: "Wizard" }] }}
        allowedKinds={["CHOICE"]}
        onClose={vi.fn()}
        onSubmit={onSubmit}
      />,
    );

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Cantrips" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Two cantrips." } });
    fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "SPELLS" } });
    fireEvent.change(screen.getByLabelText("Spell class"), { target: { value: "4" } });
    fireEvent.change(screen.getByLabelText("Picks"), { target: { value: "2" } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      kind: "CHOICE",
      level: 1,
      name: "Cantrips",
      description: "Two cantrips.",
      pickCounts: [{ level: 1, picks: 2 }],
      selectionType: "SPELLS",
      spellLevel: 0,
      spellClassId: 4,
    });
  });

  it("an edited Selection keeps its type and sends it again", () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const selection: FeatureDTO = {
      id: 20, kind: "CHOICE", name: "Spellcasting Ability", level: 1, description: "INT, WIS or CHA.",
      maxUses: null, regainAt: null, actions: [], passives: [], options: [],
      pickCounts: [{ level: 1, picks: 1 }],
      selectionType: "ABILITY", abilities: ["INT", "WIS", "CHA"], abilityPurpose: "SPELLCASTING",
      allowRepeat: false, spellLevel: null, spellClassId: null,
    };
    render(<FeatureFormModal featMode={FEAT_MODE} initial={selection} onClose={vi.fn()} onSubmit={onSubmit} />);
    expect(screen.getByText("Edit Selection")).toBeInTheDocument();
    expect(screen.queryByLabelText("Selection type")).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "WIS" }));
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith(
      expect.objectContaining({
        kind: "CHOICE", selectionType: "ABILITY", abilities: ["INT", "CHA"], abilityPurpose: "SPELLCASTING",
      }),
    );
  });

  describe("proficiency choice fields", () => {
    const SKILLS = [
      { id: 1, name: "Arcana", mainAbility: "INT" as const },
      { id: 2, name: "Stealth", mainAbility: "DEX" as const },
    ];

    it("submitsTheProficiencyChoiceFields", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      render(
        <FeatureFormModal
          allowedKinds={["CHOICE"]}
          skills={SKILLS}
          proficiencyLabels={null}
          classFeature
          onClose={vi.fn()}
          onSubmit={onSubmit}
        />,
      );
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Expertise" } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Double your bonus." } });
      fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "PROFICIENCY" } });
      fireEvent.change(screen.getByLabelText("Category"), { target: { value: "SKILL" } });
      fireEvent.click(screen.getByRole("button", { name: "Stealth" }));
      fireEvent.click(screen.getByRole("button", { name: "Arcana" }));
      fireEvent.change(screen.getByLabelText("Grants"), { target: { value: "EXPERTISE" } });
      fireEvent.click(screen.getByLabelText("Only skills the character is proficient in"));
      fireEvent.change(screen.getByLabelText("Class scope"), { target: { value: "FIRST_CLASS" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));

      expect(onSubmit).toHaveBeenCalledWith(
        expect.objectContaining({
          kind: "CHOICE",
          selectionType: "PROFICIENCY",
          proficiencyCategory: "SKILL",
          allowedSkillIds: [1, 2],
          proficiencyLevel: "EXPERTISE",
          requiresProficiency: true,
          classScope: "FIRST_CLASS",
        }),
      );
    });

    it("editLoadsThem", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      const feature: FeatureDTO = {
        id: 30, kind: "CHOICE", name: "Expertise", level: 3, description: "Double.",
        maxUses: null, regainAt: null, actions: [], passives: [], options: [],
        pickCounts: [{ level: 3, picks: 1 }],
        selectionType: "PROFICIENCY", proficiencyCategory: "SKILL", allowedSkillIds: [2],
        proficiencyLevel: "EXPERTISE", requiresProficiency: true, classScope: "MULTICLASS",
      };
      render(
        <FeatureFormModal initial={feature} skills={SKILLS} classFeature onClose={vi.fn()} onSubmit={onSubmit} />,
      );
      expect(screen.getByRole("button", { name: "Stealth" })).toHaveAttribute("aria-pressed", "true");
      expect(screen.getByRole("button", { name: "Arcana" })).toHaveAttribute("aria-pressed", "false");
      expect(screen.getByLabelText("Grants")).toHaveValue("EXPERTISE");
      expect(screen.getByLabelText("Class scope")).toHaveValue("MULTICLASS");

      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      expect(onSubmit).toHaveBeenCalledWith(
        expect.objectContaining({
          allowedSkillIds: [2], proficiencyLevel: "EXPERTISE", requiresProficiency: true, classScope: "MULTICLASS",
        }),
      );
    });

    // B2b final review: the two fields are feat-only.
    it("submitsAndLoadsTheTwoFields", () => {
      const onSubmit = vi.fn().mockResolvedValue(undefined);
      const { unmount } = render(
        <FeatureFormModal featMode={FEAT_MODE} allowedKinds={["CHOICE"]} skills={SKILLS} onClose={vi.fn()}
          onSubmit={onSubmit} />,
      );
      fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Skilled" } });
      fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Pick one." } });
      fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "PROFICIENCY" } });
      fireEvent.change(screen.getByLabelText("Category"), { target: { value: "SKILL" } });
      fireEvent.change(screen.getByLabelText("Second category"), { target: { value: "TOOL" } });
      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      const sent = onSubmit.mock.calls[0][0];
      expect(sent).toMatchObject({
        selectionType: "PROFICIENCY", proficiencyCategory: "SKILL", secondProficiencyCategory: "TOOL",
      });
      for (const key of ["allowedSkillIds", "allowedValues", "proficiencyLevel", "requiresProficiency", "classScope"]) {
        expect(sent).not.toHaveProperty(key);
      }
      unmount();

      const feature: FeatureDTO = {
        id: 31, kind: "CHOICE", name: "Resilient", level: 1, description: "x",
        maxUses: null, regainAt: null, actions: [], passives: [], options: [],
        pickCounts: [{ level: 1, picks: 1 }],
        selectionType: "ABILITY", abilities: ["STR", "CON"], abilityPurpose: "SCORE_INCREASE",
        allowRepeat: false, grantsSavingThrow: true,
      };
      const loadedSubmit = vi.fn().mockResolvedValue(undefined);
      const { unmount: unmountFeat } = render(
        <FeatureFormModal featMode={FEAT_MODE} initial={feature} onClose={vi.fn()} onSubmit={loadedSubmit} />,
      );
      expect(screen.getByLabelText("Also grants the saving throw")).toBeChecked();
      fireEvent.click(screen.getByRole("button", { name: "Save" }));
      expect(loadedSubmit).toHaveBeenCalledWith(expect.objectContaining({ grantsSavingThrow: true }));
      unmountFeat();
    });

    it("offersNeitherFieldOutsideFeatMode", () => {
      render(<FeatureFormModal allowedKinds={["CHOICE"]} skills={SKILLS} onClose={vi.fn()} onSubmit={vi.fn()} />);
      fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "PROFICIENCY" } });
      fireEvent.change(screen.getByLabelText("Category"), { target: { value: "SKILL" } });
      expect(screen.queryByLabelText("Second category")).toBeNull();
      fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "ABILITY" } });
      expect(screen.queryByLabelText("Also grants the saving throw")).toBeNull();
    });
  });
});

describe("FeatureFormModal, levelless (a background part)", () => {
  it("levellessHidesLevel: no level field, level 1 sent, no Selection wording", () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal levelless allowedKinds={["GRANTED", "CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />);
    expect(screen.queryByLabelText("Level")).toBeNull();
    expect(screen.getByRole("option", { name: "Choice" })).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Shelter" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Free healing." } });
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({ kind: "GRANTED", level: 1, name: "Shelter", description: "Free healing." });
  });

  it("a levelless CHOICE can be a PROFICIENCY / LANGUAGE choice with one Picks number", () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<FeatureFormModal levelless allowedKinds={["CHOICE"]} onClose={vi.fn()} onSubmit={onSubmit} />);
    expect(screen.queryByLabelText("Pick-count row 1 picks")).toBeNull();

    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Languages" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Two languages of your choice." } });
    fireEvent.change(screen.getByLabelText("Selection type"), { target: { value: "PROFICIENCY" } });
    fireEvent.change(screen.getByLabelText("Category"), { target: { value: "LANGUAGE" } });
    fireEvent.change(screen.getByLabelText("Picks"), { target: { value: "2" } });
    // The feat-only and class-only fields are not offered.
    expect(screen.queryByLabelText("Second category")).toBeNull();
    expect(screen.queryByLabelText("Class scope")).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith({
      kind: "CHOICE",
      level: 1,
      name: "Languages",
      description: "Two languages of your choice.",
      pickCounts: [{ level: 1, picks: 2 }],
      selectionType: "PROFICIENCY",
      proficiencyCategory: "LANGUAGE",
    });
  });

  it("opening an existing levelless PROFICIENCY choice re-sends its type and category", () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const feature: FeatureDTO = {
      id: 40, kind: "CHOICE", name: "Languages", level: 1, description: "Two.",
      maxUses: null, regainAt: null, actions: [], passives: [], options: [],
      pickCounts: [{ level: 1, picks: 2 }],
      selectionType: "PROFICIENCY", proficiencyCategory: "LANGUAGE", allowedValues: ["ELVISH", "DWARVISH"],
    };
    render(<FeatureFormModal levelless initial={feature} onClose={vi.fn()} onSubmit={onSubmit} />);
    expect(screen.getByLabelText("Picks")).toHaveValue(2);
    expect(screen.queryByLabelText("Level")).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit).toHaveBeenCalledWith(
      expect.objectContaining({
        kind: "CHOICE", level: 1, selectionType: "PROFICIENCY", proficiencyCategory: "LANGUAGE",
        allowedValues: ["ELVISH", "DWARVISH"], pickCounts: [{ level: 1, picks: 2 }],
      }),
    );
  });

  it("a levelless CHOICE offers only Options and Proficiency", () => {
    render(<FeatureFormModal levelless allowedKinds={["CHOICE"]} onClose={vi.fn()} onSubmit={vi.fn()} />);
    const select = screen.getByLabelText("Selection type") as HTMLSelectElement;
    expect(Array.from(select.options).map((o) => o.value)).toEqual(["OPTIONS", "PROFICIENCY"]);
  });
});
