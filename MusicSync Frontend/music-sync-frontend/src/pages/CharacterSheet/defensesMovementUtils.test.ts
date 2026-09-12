import { describe, it, expect } from "vitest";
import { formatEnumLabel, buildMovementEntries } from "./defensesMovementUtils";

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

describe("buildMovementEntries", () => {
  it("includes only non-zero speeds", () => {
    expect(
      buildMovementEntries({
        walkingSpeed: 45,
        climbingSpeed: 0,
        swimmingSpeed: 70,
        flyingSpeed: 0,
        burrowingSpeed: 0,
      }),
    ).toEqual([
      { label: "Walking", speed: 45 },
      { label: "Swimming", speed: 70 },
    ]);
  });

  it("preserves walking/climbing/swimming/flying/burrowing order regardless of which are non-zero", () => {
    expect(
      buildMovementEntries({
        walkingSpeed: 0,
        climbingSpeed: 10,
        swimmingSpeed: 0,
        flyingSpeed: 30,
        burrowingSpeed: 5,
      }),
    ).toEqual([
      { label: "Climbing", speed: 10 },
      { label: "Flying", speed: 30 },
      { label: "Burrowing", speed: 5 },
    ]);
  });

  it("returns an empty array when every speed is zero", () => {
    expect(
      buildMovementEntries({
        walkingSpeed: 0,
        climbingSpeed: 0,
        swimmingSpeed: 0,
        flyingSpeed: 0,
        burrowingSpeed: 0,
      }),
    ).toEqual([]);
  });
});
