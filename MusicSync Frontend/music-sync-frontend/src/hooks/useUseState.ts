import { useCallback, useEffect, useRef, useState } from "react";
import { getErrorMessage, postRest, putUseState } from "@/services/characterSheetService";
import { GrantedSpell } from "@/types/CharacterSheetTypes";
import { CharacterActionDTO } from "@/types/InventoryTypes";
import { RegainAt, RestType } from "@/types/ClassesTypes";

// E2 sheet-parity Task 8. Owns every spendable use-counter on the Battle
// View -- today only Feature counters (rows with sourceType FEATURE and a
// featureId), but the key scheme below is deliberately shaped so Task 9 can
// feed spellbook-granted spell-effect counters through this SAME hook
// without a rework: `feature:${featureId}:${characterFeatId ?? ""}` and
// `spellEffect:${spellEffectId}:${characterFeatId ?? ""}` share one
// namespace and never collide on the same numeric id. Every public method
// below (spend/refund/rest) is written against the generic key, not against
// "feature" specifically -- only the internal seed/body-building knows the
// two kinds apart.

export function featureCounterKey(featureId: number, characterFeatId?: number | null): string {
  return `feature:${featureId}:${characterFeatId ?? ""}`;
}

export function spellEffectCounterKey(spellEffectId: number, characterFeatId?: number | null): string {
  return `spellEffect:${spellEffectId}:${characterFeatId ?? ""}`;
}

// B3a P4: a picked spell's counter is owned by its pick, in key spaces of
// their own (a pick 5 and an effect 5 never share a counter).
export function pickCounterKey(characterPickId: number): string {
  return `pick:${characterPickId}`;
}

export function featPickCounterKey(characterFeatPickId: number): string {
  return `featPick:${characterFeatPickId}`;
}

// The counter key of a granted row: its spell effect, else its pick, else
// its feat pick (the wire always names exactly one of them).
export function grantedCounterKey(row: GrantedSpell): string {
  if (row.spellEffectId != null) return spellEffectCounterKey(row.spellEffectId, row.characterFeatId);
  if (row.characterPickId != null) return pickCounterKey(row.characterPickId);
  return featPickCounterKey(row.characterFeatPickId as number);
}

// The three granted-row key spaces, as opposed to "feature:".
function isGrantedKey(key: string): boolean {
  return key.startsWith("spellEffect:") || key.startsWith("pick:") || key.startsWith("featPick:");
}

interface CounterEntry {
  kind: "feature" | "spellEffect" | "pick" | "featPick";
  id: number;
  characterFeatId: number | null;
  used: number;
  regainAt: RegainAt | null;
}

export interface UseUseStateResult {
  // undefined = this key was never seeded (not a tracked counter) -- distinct
  // from 0, a real "nothing spent yet".
  usedFor: (key: string) => number | undefined;
  spend: (key: string, cost: number) => Promise<void>;
  refund: (key: string, cost: number) => Promise<void>;
  // Resolves true iff the rest actually ran (POST succeeded); false when it
  // was dropped (another write already in flight) or the POST failed. A
  // caller that reloads off a successful rest should check this rather than
  // reloading unconditionally -- see the review-round-2 fix note on `rest`.
  rest: (restType: RestType) => Promise<boolean>;
  // The key currently mid-write; null when idle. Mirrors useSpellbook's
  // pendingSpellId, for a caller that wants to disable a button while its
  // own write is in flight.
  pendingKey: string | null;
  // True while ANY write is in flight -- a spend/refund (pendingKey set) or
  // a rest (through its whole POST + onRestCompleted chain, review-round-2
  // fix -- see rest's comment). Since the hook only ever runs one write at
  // a time (the shared inFlight guard below), this is also "is it safe to
  // start a new write right now" from the UI's point of view: every
  // spend/refund/rest button should disable while this is true.
  busy: boolean;
  error: string | null;
}

// Seeds one entry per (featureId, characterFeatId) FEATURE row. A Feature
// that grants several actions repeats identically across all of them (same
// featureUsed/featureRegainAt on every row -- battleViewUtils' own
// groupFeatureRowsByFeatureId relies on the same fact), so the last row
// simply overwrites with an identical value; nothing is lost either way.
function seedFeatureCounters(rows: CharacterActionDTO[]): Map<string, CounterEntry> {
  const seeded = new Map<string, CounterEntry>();
  for (const row of rows) {
    if (row.sourceType !== "FEATURE" || row.featureId === null) continue;
    const characterFeatId = row.characterFeatId ?? null;
    const key = featureCounterKey(row.featureId, characterFeatId);
    seeded.set(key, {
      kind: "feature",
      id: row.featureId,
      characterFeatId,
      used: row.featureUsed ?? 0,
      regainAt: row.featureRegainAt,
    });
  }
  return seeded;
}

// Task 9: a LIMITED spellbook.granted row is this hook's second counter
// source, alongside Feature action rows -- keyed by spellEffectCounterKey so
// the two kinds share one namespace but never collide (see the module
// comment above). Only LIMITED rows carry a real `used`/`regainAt` (the
// other access types -- PERMANENT/ALWAYS_PREPARED/EXPANDED_LIST -- always
// carry null for both, per Spellbook.granted's own contract), so every other
// accessType is skipped here: they have nothing to track a use-counter
// against.
function seedGrantedCounters(rows: GrantedSpell[]): Map<string, CounterEntry> {
  const seeded = new Map<string, CounterEntry>();
  for (const row of rows) {
    if (row.accessType !== "LIMITED") continue;
    const characterFeatId = row.characterFeatId ?? null;
    const key = grantedCounterKey(row);
    const owner =
      row.spellEffectId != null
        ? { kind: "spellEffect" as const, id: row.spellEffectId }
        : row.characterPickId != null
          ? { kind: "pick" as const, id: row.characterPickId }
          : { kind: "featPick" as const, id: row.characterFeatPickId as number };
    seeded.set(key, {
      ...owner,
      characterFeatId,
      used: row.used ?? 0,
      regainAt: row.regainAt,
    });
  }
  return seeded;
}

// Both sources merged into the one map this hook actually keeps -- a Feature
// counter and a granted-spell counter never collide (different key
// prefixes), so there's nothing to reconcile between them beyond a plain
// merge.
function seedCounters(rows: CharacterActionDTO[], grantedRows: GrantedSpell[]): Map<string, CounterEntry> {
  const seeded = seedFeatureCounters(rows);
  for (const [key, entry] of seedGrantedCounters(grantedRows)) {
    seeded.set(key, entry);
  }
  return seeded;
}

// Stable empty default for `initialGrantedRows` -- a fresh `[]` literal as a
// parameter default is re-evaluated on every call where the argument is
// omitted, which would give the reseed effect below (keyed on this array's
// reference) a new reference on every render and reseed forever. Exported
// so a caller building its own fallback (BattleView, ahead of its spellbook
// loading) can reuse the exact same stable reference instead of writing a
// fresh `[]` of its own.
export const EMPTY_GRANTED_ROWS: GrantedSpell[] = [];

// Mirrors the backend exactly (task brief's REST SEMANTICS): SHORT_REST
// clears SHORT_REST-only counters; LONG_REST clears SHORT_REST AND
// LONG_REST; DAWN clears DAWN only. A null/NEVER regainAt is never cleared
// by any rest.
function clearsOn(regainAt: RegainAt | null, restType: RestType): boolean {
  switch (restType) {
    case "SHORT_REST":
      return regainAt === "SHORT_REST";
    case "LONG_REST":
      return regainAt === "SHORT_REST" || regainAt === "LONG_REST";
    case "DAWN":
      return regainAt === "DAWN";
  }
}

// A pick-owned counter names exactly its pick (the server rejects several
// owners); characterFeatId is ignored there, so it is not sent.
function bodyFor(entry: CounterEntry, used: number) {
  switch (entry.kind) {
    case "feature":
      return { featureId: entry.id, characterFeatId: entry.characterFeatId, used };
    case "spellEffect":
      return { spellEffectId: entry.id, characterFeatId: entry.characterFeatId, used };
    case "pick":
      return { characterPickId: entry.id, used };
    case "featPick":
      return { characterFeatPickId: entry.id, used };
  }
}

// Deliberately NOT re-fetching the character's actions after every
// spend/refund (unlike useSpellbook's silent reconcile after every write) --
// a use-state PUT answers with the same `used` value being sent, there is
// nothing server-side to reconcile against for a single counter. `rest` is
// different: it clears potentially many counters and the caller
// (BattleView) re-fetches actions afterward, awaited through
// onRestCompleted -- see `rest`'s own comment.
export function useUseState(
  campaignId: number,
  characterId: number,
  userId: number,
  initialRows: CharacterActionDTO[],
  // Review round 2: awaited by `rest` before it releases `busy` -- BattleView
  // wires this to reload BOTH the actions list and (Task 9's seam) the
  // spellbook, so a rest reads as fully settled, not just "the POST landed",
  // to every caller watching `busy`.
  onRestCompleted?: (restType: RestType) => void | Promise<void>,
  // Task 9: LIMITED spellbook.granted rows, seeded into this SAME instance
  // (see seedGrantedCounters) rather than a second useUseState -- appended
  // after onRestCompleted, not inserted earlier, so every existing call site
  // (and every existing test calling this hook positionally) keeps
  // compiling unchanged. Defaults to the stable EMPTY_GRANTED_ROWS, never an
  // inline `[]` (see that constant's own comment for why).
  initialGrantedRows: GrantedSpell[] = EMPTY_GRANTED_ROWS,
): UseUseStateResult {
  const [countersState, setCountersState] = useState<Map<string, CounterEntry>>(() =>
    seedCounters(initialRows, initialGrantedRows),
  );
  const [pendingKey, setPendingKey] = useState<string | null>(null);
  const [resting, setResting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Same reasoning as useSpellbook's spellbookRef: a functional setState
  // updater doesn't run synchronously, so a snapshot read from inside an
  // async catch block would race React's own scheduling. This ref always
  // mirrors the latest map synchronously.
  const countersRef = useRef(countersState);
  const setCounters = useCallback((value: Map<string, CounterEntry>) => {
    countersRef.current = value;
    setCountersState(value);
  }, []);

  // Review round 2 (Important 1): keys with a write in flight right now --
  // an optimistic spend/refund not yet confirmed, or a key rest just
  // cleared optimistically and hasn't heard back on yet. The reseed effect
  // below (triggered by a fresh `initialRows`) must not stomp any of these:
  // a GET that was dispatched BEFORE this write and resolves AFTER it would
  // otherwise reseed the pre-write value straight over the optimistic one,
  // silently losing the write once its own request lands server-side (the
  // "spend-loss" bug this guards against). A key is removed from this set
  // the moment its write settles either way (success or rollback), at which
  // point the CURRENT local value is trusted to match the server again, and
  // a later reseed is safe to apply normally.
  const dirtyKeys = useRef<Set<string>>(new Set());

  // BattleView's `initialRows` is useCharacterActions' own `actions` state,
  // which starts as `[]` and only becomes real data once its fetch resolves
  // -- so the lazy useState above alone would permanently seed off an empty
  // list. Reseed whenever the ARRAY REFERENCE changes (a fresh fetch always
  // produces a new array; the same array across re-renders does not
  // re-trigger this). This doubles as the "reconcile" step after a rest:
  // BattleView re-fetches actions once rest() resolves, and the freshly
  // fetched rows' featureUsed values (now cleared server-side) become the
  // new seed -- the same server-is-authoritative principle useSpellbook
  // applies via its own post-write reload, just triggered by the caller
  // here instead of by this hook itself. MERGES rather than replaces
  // wholesale: any key in `dirtyKeys` keeps its current (in-flight) local
  // value instead of being overwritten by this seed.
  //
  // C2 fix: SPLIT into two effects, one per source, each touching only its
  // own key prefix (feature:* / spellEffect:*). The original single effect
  // was keyed on [initialRows, initialGrantedRows] together, so EITHER
  // source changing rebuilt BOTH kinds of counters from THEIR OWN initial
  // values -- and useSpellbook hands BattleView a fresh `granted` array
  // reference after every prepare/unprepare (Task 9's reload), independent
  // of whether `actions` changed at all. By the time that reload lands, a
  // settled feature spend's key is long gone from `dirtyKeys` (the write
  // finished) and `initialRows` is the same stale array it always was --
  // so the combined effect reseeded the feature key straight back to its
  // pre-spend value off that stale array, and the next Use re-sent the same
  // absolute `used` the server already had, silently losing the spend. Each
  // half below only rebuilds its own prefix and leaves the other bucket
  // (and its dirty entries) in `countersRef.current` untouched.
  useEffect(() => {
    const freshSeed = seedFeatureCounters(initialRows);
    const merged = new Map(countersRef.current);
    for (const [key, entry] of freshSeed) {
      if (!dirtyKeys.current.has(key)) merged.set(key, entry);
    }
    // A feature key that no longer appears in the fresh rows (e.g. the
    // Feature was removed) is dropped, same as the old whole-map replace --
    // unless a write against it is still in flight.
    for (const key of merged.keys()) {
      if (key.startsWith("feature:") && !freshSeed.has(key) && !dirtyKeys.current.has(key)) {
        merged.delete(key);
      }
    }
    setCounters(merged);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [initialRows]);

  useEffect(() => {
    const freshSeed = seedGrantedCounters(initialGrantedRows);
    const merged = new Map(countersRef.current);
    for (const [key, entry] of freshSeed) {
      if (!dirtyKeys.current.has(key)) merged.set(key, entry);
    }
    for (const key of merged.keys()) {
      if (isGrantedKey(key) && !freshSeed.has(key) && !dirtyKeys.current.has(key)) {
        merged.delete(key);
      }
    }
    setCounters(merged);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [initialGrantedRows]);

  // A single in-flight guard for the whole hook, same choice as
  // useSpellbook: a concurrent click is IGNORED (dropped), not queued.
  const inFlight = useRef(false);

  const usedFor = useCallback(
    (key: string) => countersRef.current.get(key)?.used,
    [],
  );

  const writeUsed = useCallback(
    async (key: string, nextUsed: number) => {
      if (inFlight.current) return;
      const entry = countersRef.current.get(key);
      if (!entry) return;

      inFlight.current = true;
      setPendingKey(key);
      dirtyKeys.current.add(key);

      const optimistic = new Map(countersRef.current);
      optimistic.set(key, { ...entry, used: nextUsed });
      setCounters(optimistic);

      try {
        await putUseState(campaignId, characterId, userId, bodyFor(entry, nextUsed));
        setError(null);
      } catch (err) {
        console.error("Failed to update use counter:", err);
        // Per-key rollback onto whatever the CURRENT map is, not the
        // whole-map snapshot from write-start: another key may have been
        // legitimately reseeded (e.g. a background refetch) while this
        // write was in flight, and restoring the old snapshot wholesale
        // would silently discard that too.
        const reverted = new Map(countersRef.current);
        reverted.set(key, entry);
        setCounters(reverted);
        setError(getErrorMessage(err, "Failed to update this counter."));
      } finally {
        dirtyKeys.current.delete(key);
        inFlight.current = false;
        setPendingKey(null);
      }
    },
    [campaignId, characterId, userId, setCounters],
  );

  // Spending never goes negative on the SERVER side either, but the UI's own
  // job (the Use button's disabled state) is what actually prevents an
  // over-spend -- this hook just sends whatever running total it's asked
  // for. `cost` is always positive (ActionDTO.useCost), so `used` can only
  // grow here.
  const spend = useCallback(
    (key: string, cost: number) => {
      const entry = countersRef.current.get(key);
      if (!entry) return Promise.resolve();
      return writeUsed(key, entry.used + cost);
    },
    [writeUsed],
  );

  // Floored at zero: refunding more than is spent clamps rather than going
  // negative. Review round 2 (Minor A): a refund that wouldn't actually
  // change anything (already at zero) skips the write entirely -- no
  // pointless PUT, no upsert row for a no-op.
  const refund = useCallback(
    (key: string, cost: number) => {
      const entry = countersRef.current.get(key);
      if (!entry) return Promise.resolve();
      const nextUsed = Math.max(0, entry.used - cost);
      if (nextUsed === entry.used) return Promise.resolve();
      return writeUsed(key, nextUsed);
    },
    [writeUsed],
  );

  // Review round 2 (Important 1): returns whether the rest actually ran, so
  // a caller (BattleView) only reloads off a rest that really happened --
  // the old code reloaded unconditionally, so a rest dropped by the
  // in-flight guard (another write already running) still triggered a GET
  // that could race that OTHER write's own PUT and reseed a stale value
  // over it. `busy` (and the shared `inFlight` guard) stay set for the
  // ENTIRE call, including `await onRestCompleted?.(...)` -- not just the
  // POST -- so a caller that wires onRestCompleted to reload actions keeps
  // every write blocked until that reload has actually landed, closing the
  // "spend during the post-rest reload window" race at the guard level too
  // (the dirtyKeys merge above is the second, independent layer of defense
  // for it).
  const rest = useCallback(
    async (restType: RestType): Promise<boolean> => {
      if (inFlight.current) return false;
      inFlight.current = true;
      setResting(true);

      const preRestValues = new Map<string, CounterEntry>();
      const cleared = new Map(countersRef.current);
      for (const [key, entry] of cleared) {
        if (clearsOn(entry.regainAt, restType)) {
          preRestValues.set(key, entry);
          cleared.set(key, { ...entry, used: 0 });
          dirtyKeys.current.add(key);
        }
      }
      setCounters(cleared);

      try {
        await postRest(campaignId, characterId, userId, restType);
        setError(null);
        await onRestCompleted?.(restType);
        return true;
      } catch (err) {
        console.error("Failed to rest:", err);
        // Per-key rollback, same reasoning as writeUsed's: only the keys
        // THIS rest touched, onto the current map.
        const reverted = new Map(countersRef.current);
        for (const [key, entry] of preRestValues) reverted.set(key, entry);
        setCounters(reverted);
        setError(getErrorMessage(err, "Failed to rest."));
        return false;
      } finally {
        for (const key of preRestValues.keys()) dirtyKeys.current.delete(key);
        inFlight.current = false;
        setResting(false);
      }
    },
    [campaignId, characterId, userId, onRestCompleted, setCounters],
  );

  return { usedFor, spend, refund, rest, pendingKey, busy: pendingKey !== null || resting, error };
}
