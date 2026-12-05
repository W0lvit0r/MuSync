import { describe, expect, it } from "vitest";
import { isTokenUsable } from "./authToken";

function token(payload: object): string {
  const encode = (value: object) =>
    btoa(JSON.stringify(value))
      .replace(/=+$/, "")
      .replace(/\+/g, "-")
      .replace(/\//g, "_");
  return `${encode({ alg: "HS256", typ: "JWT" })}.${encode(payload)}.signature`;
}

const NOW = 1_800_000_000_000;

describe("isTokenUsable", () => {
  it("accepts an unexpired token with a numeric user id", () => {
    expect(isTokenUsable(token({ sub: "4", exp: NOW / 1000 + 60 }), NOW)).toBe(
      true,
    );
  });

  it("rejects an expired token", () => {
    expect(isTokenUsable(token({ sub: "4", exp: NOW / 1000 - 1 }), NOW)).toBe(
      false,
    );
  });

  it("rejects a token from before user ids were in the subject", () => {
    expect(
      isTokenUsable(
        token({ sub: "MusicSync User", exp: NOW / 1000 + 60 }),
        NOW,
      ),
    ).toBe(false);
  });

  it("rejects missing or malformed tokens", () => {
    expect(isTokenUsable(undefined, NOW)).toBe(false);
    expect(isTokenUsable("", NOW)).toBe(false);
    expect(isTokenUsable("not-a-jwt", NOW)).toBe(false);
    expect(isTokenUsable("a.%%%.c", NOW)).toBe(false);
  });
});
