import { useCallback, useEffect, useRef, useState } from "react";
import { getErrorMessage, postRest, putUseState } from "@/services/characterSheetService";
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

interface CounterEntry {
  kind: "feature" | "spellEffect";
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
  rest: (restType: RestType) => Promise<void>;
  // The key currently mid-write; null when idle. Mirrors useSpellbook's
  // pendingSpellId, for a caller that wants to disable a button while its
  // own write is in flight.
  pendingKey: string | null;
  error: string | null;
}

// Seeds one entry per (featureId, characterFeatId) FEATURE row. A Feature
// that grants several actions repeats identically across all of them (same
// featureUsed/featureRegainAt on every row -- battleViewUtils' own
// groupFeatureRowsByFeatureId relies on the same fact), so the last row
// simply overwrites with an identical value; nothing is lost either way.
function seedCounters(rows: CharacterActionDTO[]): Map<string, CounterEntry> {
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

function bodyFor(entry: CounterEntry, used: number) {
  return entry.kind === "feature"
    ? { featureId: entry.id, characterFeatId: entry.characterFeatId, used }
    : { spellEffectId: entry.id, characterFeatId: entry.characterFeatId, used };
}

// Deliberately NOT re-fetching the character's actions after every
// spend/refund (unlike useSpellbook's silent reconcile after every write) --
// a use-state PUT answers with the same `used` value being sent, there is
// nothing server-side to reconcile against for a single counter. `rest` is
// different: it clears potentially many counters and the caller
// (BattleView) re-fetches actions afterward on its own, matching the task
// brief.
export function useUseState(
  campaignId: number,
  characterId: number,
  userId: number,
  initialRows: CharacterActionDTO[],
  // Task 9 wires this to the spellbook hook's reload -- a rest clears spell
  // effects' uses too, which live in the spellbook payload, not here.
  onRestCompleted?: (restType: RestType) => void,
): UseUseStateResult {
  const [countersState, setCountersState] = useState<Map<string, CounterEntry>>(() =>
    seedCounters(initialRows),
  );
  const [pendingKey, setPendingKey] = useState<string | null>(null);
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
  // here instead of by this hook itself.
  useEffect(() => {
    setCounters(seedCounters(initialRows));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [initialRows]);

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

      const snapshot = countersRef.current;
      const optimistic = new Map(snapshot);
      optimistic.set(key, { ...entry, used: nextUsed });
      setCounters(optimistic);

      try {
        await putUseState(campaignId, characterId, userId, bodyFor(entry, nextUsed));
        setError(null);
      } catch (err) {
        console.error("Failed to update use counter:", err);
        setCounters(snapshot);
        setError(getErrorMessage(err, "Failed to update this counter."));
      } finally {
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
  // negative.
  const refund = useCallback(
    (key: string, cost: number) => {
      const entry = countersRef.current.get(key);
      if (!entry) return Promise.resolve();
      return writeUsed(key, Math.max(0, entry.used - cost));
    },
    [writeUsed],
  );

  const rest = useCallback(
    async (restType: RestType) => {
      if (inFlight.current) return;
      inFlight.current = true;

      const snapshot = countersRef.current;
      const cleared = new Map(snapshot);
      for (const [key, entry] of cleared) {
        if (clearsOn(entry.regainAt, restType)) {
          cleared.set(key, { ...entry, used: 0 });
        }
      }
      setCounters(cleared);

      try {
        await postRest(campaignId, characterId, userId, restType);
        setError(null);
        onRestCompleted?.(restType);
      } catch (err) {
        console.error("Failed to rest:", err);
        setCounters(snapshot);
        setError(getErrorMessage(err, "Failed to rest."));
      } finally {
        inFlight.current = false;
      }
    },
    [campaignId, characterId, userId, onRestCompleted, setCounters],
  );

  return { usedFor, spend, refund, rest, pendingKey, error };
}
