import { useCallback, useEffect, useRef, useState } from "react";
import {
  getSpellbook,
  prepareSpell as prepareSpellRequest,
  unprepareSpell as unprepareSpellRequest,
  getErrorMessage,
} from "@/services/characterSheetService";
import { Spellbook, SpellbookEntry } from "@/types/CharacterSheetTypes";

export interface UseSpellbookResult {
  spellbook: Spellbook | null;
  loading: boolean;
  error: string | null;
  // The spell currently mid-write (prepare/unprepare); null when idle. Only
  // one write is ever in flight -- see the `inFlight` ref below.
  pendingSpellId: number | null;
  prepareSpell: (spellId: number, classId: number) => Promise<void>;
  unprepareSpell: (spellId: number, classId: number | null) => Promise<void>;
  reload: () => Promise<void>;
}

function matchesEntry(
  entry: SpellbookEntry,
  spellId: number,
  classId: number | null,
): boolean {
  return entry.spell.id === spellId && entry.classId === classId;
}

// Amendment A1 / rulings R3: `available` holds every selectable entry,
// prepared ones included, and never loses one. Preparing flips the matching
// `available` entry's `prepared` flag and adds a copy to `prepared`;
// unpreparing is the reverse. Entries are matched by (spell.id, classId),
// never spell.id alone -- one spell can be held through two classes as two
// separate entries. The owning class's preparedCantrips/preparedSpells count
// is adjusted too, but only when that class is actually in `classes`.
function applyOptimisticPrepared(
  spellbook: Spellbook,
  spellId: number,
  classId: number | null,
  prepared: boolean,
): Spellbook {
  const matched = spellbook.available.find((entry) =>
    matchesEntry(entry, spellId, classId),
  );
  if (!matched) return spellbook;

  const available = spellbook.available.map((entry) =>
    matchesEntry(entry, spellId, classId) ? { ...entry, prepared } : entry,
  );

  const prepared_ = prepared
    ? [...spellbook.prepared, { ...matched, prepared: true }]
    : spellbook.prepared.filter((entry) => !matchesEntry(entry, spellId, classId));

  const isCantrip = matched.spell.level === 0;
  const delta = prepared ? 1 : -1;
  const classes = spellbook.classes.map((cls) => {
    if (cls.classId !== classId) return cls;
    return isCantrip
      ? { ...cls, preparedCantrips: cls.preparedCantrips + delta }
      : { ...cls, preparedSpells: cls.preparedSpells + delta };
  });

  return { ...spellbook, available, prepared: prepared_, classes };
}

// spells-e4 Task 1. Owns the single spellbook read and both prepare/
// unprepare writes for the character sheet's Spells modal.
//
// Deliberate divergence from useCharacterConditions: writes here are
// OPTIMISTIC with rollback (see the plan's Global Constraints) rather than
// waiting for the server, because a list of dozens of spells that freezes on
// every click reads as broken. The optimistic move happens synchronously;
// on success the spellbook is silently re-fetched (no `loading` flicker) so
// the server stays authoritative -- the optimistic update alone can't
// express a legacy class-less prepared row whose spell is also list-backed,
// or a change-trail update from a DM edit (rulings R3). On failure, the
// pre-write snapshot is restored and `error` is set.
export function useSpellbook(
  campaignId: number,
  characterId: number,
  userId: number,
): UseSpellbookResult {
  const [spellbook, setSpellbookState] = useState<Spellbook | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [pendingSpellId, setPendingSpellId] = useState<number | null>(null);
  // A ref, not the state above: two clicks in the same tick would both read
  // the same stale state and both fire. Stays set until the post-write
  // reconcile re-fetch finishes, not just until the write itself returns --
  // otherwise a second click could race the reload.
  const inFlight = useRef(false);

  // React doesn't run a `setState` functional updater synchronously, so
  // reading "the current spellbook" via `setSpellbook((current) => ...)`
  // from inside an async function is a race: by the time the write's catch
  // block runs, the updater that captured the pre-write snapshot may not
  // have executed yet. This ref mirrors state synchronously on every write,
  // so `write` below can read the exact pre-optimistic-update value to roll
  // back to, independent of React's scheduling.
  const spellbookRef = useRef<Spellbook | null>(null);
  const setSpellbook = useCallback((value: Spellbook | null) => {
    spellbookRef.current = value;
    setSpellbookState(value);
  }, []);

  const load = useCallback(
    async (clearError = true, isCancelled: () => boolean = () => false) => {
      try {
        const loaded = await getSpellbook(campaignId, characterId, userId);
        if (isCancelled()) return;
        setSpellbook(loaded);
        if (clearError) setError(null);
      } catch (err) {
        if (isCancelled()) return;
        console.error("Failed to load spellbook:", err);
        setError(getErrorMessage(err, "Failed to load spellbook."));
      }
    },
    [campaignId, characterId, userId, setSpellbook],
  );

  useEffect(() => {
    let cancelled = false;

    async function init() {
      setLoading(true);
      await load(true, () => cancelled);
      if (!cancelled) setLoading(false);
    }

    init();
    return () => {
      cancelled = true;
    };
  }, [load]);

  const write = useCallback(
    async (
      spellId: number,
      classId: number | null,
      nextPrepared: boolean,
      request: () => Promise<void>,
    ) => {
      if (inFlight.current) return;
      inFlight.current = true;
      setPendingSpellId(spellId);

      const snapshot = spellbookRef.current;
      if (snapshot) {
        setSpellbook(applyOptimisticPrepared(snapshot, spellId, classId, nextPrepared));
      }

      try {
        await request();
        // Silent reconcile: no loading spinner, no flicker. The optimistic
        // update is the immediate feedback; this re-fetch makes the server
        // authoritative (rulings R3).
        await load(true);
      } catch (err) {
        console.error("Failed to change prepared spell:", err);
        setSpellbook(snapshot);
        setError(getErrorMessage(err, "Failed to change this spell."));
      } finally {
        inFlight.current = false;
        setPendingSpellId(null);
      }
    },
    [load, setSpellbook],
  );

  const prepareSpell = useCallback(
    (spellId: number, classId: number) =>
      write(spellId, classId, true, () =>
        prepareSpellRequest(campaignId, characterId, spellId, userId, classId),
      ),
    [write, campaignId, characterId, userId],
  );

  const unprepareSpell = useCallback(
    (spellId: number, classId: number | null) =>
      write(spellId, classId, false, () =>
        unprepareSpellRequest(campaignId, characterId, spellId, userId, classId),
      ),
    [write, campaignId, characterId, userId],
  );

  const reload = useCallback(() => load(true), [load]);

  return {
    spellbook,
    loading,
    error,
    pendingSpellId,
    prepareSpell,
    unprepareSpell,
    reload,
  };
}
