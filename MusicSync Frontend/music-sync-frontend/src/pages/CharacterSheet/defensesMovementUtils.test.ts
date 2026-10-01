import { describe, it, expect } from "vitest";
import { formatEnumLabel, orderSenses, orderSpeeds } from "./defensesMovementUtils";
import { SenseEntryDTO, SpeedEntryDTO } from "@/types/CharacterSheetTypes";

describe("formatEnumLabel", () => {
  it("title-cases a single-word SCREAMING_SNAKE value", () => {
    expect(formatEnumLabel("IMMUNITY")).toBe("Immunity");
  });

  it("splits a multi-word SCREAMING_SNAKE value on underscores", () => {
    expect(formatEnumLabel("MAGICAL_SLEEP")).toBe("Magical Sleep");
  });

  it("handles a three-word value", () => {
    expect(formatEnumLabel("ONE_TWO_THREE")).toBe("One Two Three");
  });
});

describe("orderSpeeds", () => {
  function speed(type: SpeedEntryDTO["type"], value: number): SpeedEntryDTO {
    return { type, value, modifications: [] };
  }

  // speeds[] is sparse and the backend doesn't promise an order, but the panel
  // has always listed movement walking/climbing/swimming/flying/burrowing.
  it("puts a shuffled list back into walking/climbing/swimming/flying/burrowing order", () => {
    expect(
      orderSpeeds([
        speed("BURROWING", 5),
        speed("SWIMMING", 70),
        speed("WALKING", 45),
        speed("FLYING", 30),
        speed("CLIMBING", 10),
      ]).map((entry) => entry.type),
    ).toEqual(["WALKING", "CLIMBING", "SWIMMING", "FLYING", "BURROWING"]);
  });

  it("keeps that order across a sparse list without inventing absent types", () => {
    expect(
      orderSpeeds([speed("FLYING", 30), speed("WALKING", 45)]),
    ).toEqual([speed("WALKING", 45), speed("FLYING", 30)]);
  });

  it("returns an empty list unchanged, which is a normal sparse response", () => {
    expect(orderSpeeds([])).toEqual([]);
  });
});

describe("orderSenses", () => {
  const sense = (type: SenseEntryDTO["type"], value: number): SenseEntryDTO => ({ type, value, modifications: [] });

  it("orders darkvision, blindsight, tremorsense, truesight", () => {
    expect(
      orderSenses([sense("TRUESIGHT", 1), sense("TREMORSENSE", 2), sense("BLINDSIGHT", 3), sense("DARKVISION", 4)]).map((e) => e.type),
    ).toEqual(["DARKVISION", "BLINDSIGHT", "TREMORSENSE", "TRUESIGHT"]);
  });

  it("returns an empty list unchanged", () => {
    expect(orderSenses([])).toEqual([]);
  });
});
