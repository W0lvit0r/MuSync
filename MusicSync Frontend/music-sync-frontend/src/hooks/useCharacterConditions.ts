import { useCallback, useEffect, useRef, useState } from "react";
import {
  applyCondition as applyConditionRequest,
  getCharacterConditions,
  getErrorMessage,
  unapplyCondition as unapplyConditionRequest,
} from "@/services/characterSheetService";
import { CharacterConditionDTO, Conditions } from "@/types/CharacterSheetTypes";

// MUSYNC-257. Owns every read and write for the Conditions window.
//
// The load-bearing rule here is that rows NEVER change until the server
// says so -- the AC requires a condition to move between sections only once
// persisted. So there is no optimistic update anywhere: a write marks its
// condition pending, and on success replaces the WHOLE row array with the
// response (both writes answer with the full projection, not just the
// changed row).
export function useCharacterConditions(
  campaignId: number,
  characterId: number,
  userId: number,
) {
  const [rows, setRows] = useState<CharacterConditionDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [pendingCondition, setPendingCondition] = useState<Conditions | null>(null);
  // A ref, not the state above: two clicks in the same tick would both read
  // the same stale state value and both fire.
  const inFlight = useRef(false);

  // `clearError` is false when this is the recovery refetch after a failed
  // write: the refetch succeeding must not erase the message explaining what
  // just got rejected.
  //
  // `isCancelled` guards the mount-effect call below so a late resolution
  // after unmount doesn't set state on a torn-down hook, matching the
  // `cancelled` pattern in the sibling useCharacterSheetData.ts. The write's
  // catch path (below) calls `load` without it, so that call -- and the
  // `finally` block's own setState calls -- are unguarded and can run after
  // unmount. That's tolerated rather than fixed: React treats a set-state on
  // an unmounted component as a silent no-op, so there is no bug, just no
  // guard.
  const load = useCallback(
    async (clearError = true, isCancelled: () => boolean = () => false) => {
      try {
        const loaded = await getCharacterConditions(campaignId, characterId, userId);
        if (isCancelled()) return;
        setRows(loaded);
        if (clearError) setError(null);
      } catch (err) {
        if (isCancelled()) return;
        console.error("Failed to load conditions:", err);
        setError(getErrorMessage(err, "Failed to load conditions."));
      }
    },
    [campaignId, characterId, userId],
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

  // Serialised deliberately. Each response is a FULL projection, so two
  // writes in flight would let a late response clobber a newer one.
  const write = useCallback(
    async (
      condition: Conditions,
      request: (
        campaignId: number,
        characterId: number,
        userId: number,
        condition: Conditions,
      ) => Promise<CharacterConditionDTO[]>,
    ) => {
      if (inFlight.current) return;
      inFlight.current = true;
      setPendingCondition(condition);
      try {
        const updated = await request(campaignId, characterId, userId, condition);
        setRows(updated);
        setError(null);
      } catch (err) {
        console.error("Failed to change condition:", err);
        setError(getErrorMessage(err, "Failed to change this condition."));
        // The server refused -- a 409 for an immune or feature-granted
        // condition, most likely, from a projection that went stale while
        // the modal was open. Refetch so the window converges on the truth
        // rather than arguing with it, keeping the error message visible.
        await load(false);
      } finally {
        inFlight.current = false;
        setPendingCondition(null);
      }
    },
    [campaignId, characterId, userId, load],
  );

  const apply = useCallback(
    (condition: Conditions) => write(condition, applyConditionRequest),
    [write],
  );

  const unapply = useCallback(
    (condition: Conditions) => write(condition, unapplyConditionRequest),
    [write],
  );

  return { rows, loading, error, pendingCondition, apply, unapply };
}
