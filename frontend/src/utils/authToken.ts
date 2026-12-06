/**
 * Client-side sanity check of a stored JWT. It does not verify the signature
 * (only the server can); it just spots tokens that can't work any more, so the
 * app shows the login instead of failing every request with 401:
 * - expired tokens
 * - tokens from before the user id moved into the subject ("MusicSync User")
 */
export function isTokenUsable(
  jwt: string | null | undefined,
  now = Date.now(),
): boolean {
  if (!jwt) return false;
  const parts = jwt.split(".");
  if (parts.length !== 3) return false;
  try {
    const base64 = parts[1].replace(/-/g, "+").replace(/_/g, "/");
    const padded = base64 + "=".repeat((4 - (base64.length % 4)) % 4);
    const payload = JSON.parse(atob(padded)) as {
      sub?: unknown;
      exp?: unknown;
    };
    if (typeof payload.sub !== "string" || !/^\d+$/.test(payload.sub))
      return false;
    if (typeof payload.exp === "number" && payload.exp * 1000 <= now)
      return false;
    return true;
  } catch {
    return false;
  }
}
