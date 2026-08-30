import { useEffect, useRef, useState } from "react";
import { abortBrew, rollBrew, startBrew } from "@/services/potionCraftService";
import {
  BrewStartResponseDTO,
  CatalogItemDTO,
  DieType,
  RecipeDTO,
} from "@/types/PotionCraftTypes";
import DieBonusSelector from "./DieBonusSelector";
import ModalShell from "./ModalShell";
import CloseButton from "./CloseButton";
import { toPercent } from "./progress";

type Phase =
  | "starting"
  | "start-failed"
  | "brewing"
  | "halfway"
  | "aborted"
  | "success"
  | "failed";

interface BrewingModalProps {
  campaignId: number;
  userId: number;
  recipe: RecipeDTO;
  initialDie: DieType;
  initialBonus: number;
  onClose: () => void;
}

export default function BrewingModal({
  campaignId,
  userId,
  recipe,
  initialDie,
  initialBonus,
  onClose,
}: BrewingModalProps) {
  const [die, setDie] = useState<DieType>(initialDie);
  const [bonus, setBonus] = useState(initialBonus);
  const [session, setSession] = useState<BrewStartResponseDTO | null>(null);
  const [phase, setPhase] = useState<Phase>("starting");
  const [rolling, setRolling] = useState(false);
  const [aborting, setAborting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [resultItem, setResultItem] = useState<CatalogItemDTO | null>(null);
  const [halfwayShown, setHalfwayShown] = useState(false);

  // `startBrew` is a non-idempotent server call (it deducts ingredients and
  // creates a row) and React's dev-mode Strict Mode intentionally mounts
  // every effect twice (mount -> cleanup -> mount again) to surface missing
  // cleanup. Without a guard, that fires two start requests per modal open:
  // the backend accepts the first and 409s the second, and whichever
  // request's response this effect instance ends up discarding leaves a
  // session orphaned server-side — with nothing left holding its id to ever
  // roll or abort it, permanently 409-ing every future attempt to brew this
  // recipe. `startedRef` makes the real network call fire exactly once per
  // modal-open (it survives Strict Mode's synthetic remount since refs are
  // shared across the double-invoke, unlike a plain effect-local variable);
  // `mountedRef` tracks whether *this* still-live mount should trust a late
  // response, reset back to true on the surviving re-run so the one real
  // request's result is applied normally instead of treated as stale.
  const startedRef = useRef(false);
  const mountedRef = useRef(false);

  useEffect(() => {
    mountedRef.current = true;

    async function start() {
      setError(null);
      try {
        const result = await startBrew(String(campaignId), recipe.id, userId);
        if (!mountedRef.current) {
          // The modal was closed for real before this resolved (not just
          // Strict Mode's synthetic remount, which resets mountedRef back
          // to true before any response can arrive) — abort the session
          // this call just created so it doesn't linger.
          abortBrew(String(campaignId), result.sessionId, userId).catch((err) =>
            console.error("Failed to clean up orphaned brew session:", err),
          );
          return;
        }
        setSession(result);
        setPhase("brewing");
      } catch (err) {
        console.error("Failed to start brew:", err);
        if (mountedRef.current) {
          setError("Failed to start brewing.");
          setPhase("start-failed");
        }
      }
    }

    if (!startedRef.current) {
      startedRef.current = true;
      start();
    }

    return () => {
      mountedRef.current = false;
    };
  }, [campaignId, recipe.id, userId]);

  async function handleBrew() {
    if (!session) return;
    setRolling(true);
    setError(null);
    try {
      const result = await rollBrew(
        String(campaignId),
        session.sessionId,
        userId,
        { die, bonus },
      );
      const updatedSession = {
        ...session,
        brewingProgress: result.brewingProgress,
        investedHours: result.investedHours,
      };
      setSession(updatedSession);

      if (result.outcome === "SUCCESS") {
        setResultItem(result.resultItem);
        setPhase("success");
      } else if (result.outcome === "FAILED") {
        setPhase("failed");
      } else if (
        !halfwayShown &&
        result.investedHours === updatedSession.hours / 2
      ) {
        setHalfwayShown(true);
        setPhase("halfway");
      }
    } catch (err) {
      console.error("Failed to roll brew:", err);
      setError("Failed to roll. Try again.");
    } finally {
      setRolling(false);
    }
  }

  async function handleAbort() {
    if (!session) return;
    setAborting(true);
    setError(null);
    try {
      await abortBrew(String(campaignId), session.sessionId, userId);
      setPhase("aborted");
    } catch (err) {
      console.error("Failed to abort brew:", err);
      setError("Failed to abort. Try again.");
    } finally {
      setAborting(false);
    }
  }

  function handleContinue() {
    setPhase("brewing");
  }

  const progressPercent = session
    ? toPercent(session.brewingProgress, session.dc)
    : 0;
  const remainingPercent = session
    ? toPercent(session.hours - session.investedHours, session.hours)
    : 0;

  return (
    <ModalShell>
      <h2 className="mb-1 text-lg tracking-wide text-[#EDEDED]">Brewing</h2>
      <p className="mb-4 text-sm text-gray-500">{recipe.name}</p>

      {phase === "starting" && (
        <p className="text-sm text-gray-500">Starting brew...</p>
      )}

      {phase === "start-failed" && (
        <>
          <p className="text-sm text-red-500">
            {error ?? "Failed to start brewing."}
          </p>
          <CloseButton onClick={onClose} />
        </>
      )}

      {(phase === "brewing" || phase === "halfway") && session && (
        <>
          <DieBonusSelector
            die={die}
            bonus={bonus}
            onDieChange={setDie}
            onBonusChange={setBonus}
          />

          <div className="mt-4 text-xs text-gray-500">Brewing progress</div>
          <div className="mt-1 h-3 w-full border border-black bg-[#0B0B0B]">
            <div
              className="h-full bg-indigo-600 transition-all duration-200"
              style={{ width: `${progressPercent}%` }}
            />
          </div>
          <div className="mt-1 text-xs text-gray-500">
            {session.brewingProgress} / {session.dc}
          </div>

          <div className="mt-3 text-xs text-gray-500">Time remaining</div>
          <div className="mt-1 h-3 w-full border border-black bg-[#0B0B0B]">
            <div
              className="h-full bg-amber-600 transition-all duration-200"
              style={{ width: `${remainingPercent}%` }}
            />
          </div>
          <div className="mt-1 text-xs text-gray-500">
            {session.investedHours} / {session.hours} hours
          </div>

          {error && <p className="mt-2 text-xs text-red-500">{error}</p>}

          {phase === "brewing" && (
            <div className="mt-4 flex justify-end">
              <button
                onClick={handleBrew}
                disabled={rolling}
                className="border border-[#2A2A2A] bg-indigo-700 px-4 py-2 text-sm tracking-wide text-white transition hover:bg-indigo-600 disabled:cursor-not-allowed disabled:bg-[#1A1A1A] disabled:text-gray-500"
              >
                {rolling ? "Rolling..." : "Brew 1 hour"}
              </button>
            </div>
          )}

          {phase === "halfway" && (
            <>
              <p className="mt-3 text-sm text-amber-400">
                Halfway there. Continue brewing, or abort and get your
                ingredients back?
              </p>
              <div className="mt-3 flex justify-end gap-3">
                <button
                  onClick={handleAbort}
                  disabled={aborting}
                  className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A] disabled:cursor-not-allowed"
                >
                  {aborting ? "Aborting..." : "Abort"}
                </button>
                <button
                  onClick={handleContinue}
                  disabled={aborting}
                  className="border border-[#2A2A2A] bg-indigo-700 px-4 py-2 text-sm tracking-wide text-white transition hover:bg-indigo-600 disabled:cursor-not-allowed"
                >
                  Continue
                </button>
              </div>
            </>
          )}
        </>
      )}

      {phase === "aborted" && session && (
        <>
          <div className="mt-4 text-xs text-gray-500">Brewing progress</div>
          <div className="mt-1 h-3 w-full border border-black bg-[#0B0B0B]">
            <div
              className="h-full bg-indigo-600 transition-all duration-200"
              style={{ width: "0%" }}
            />
          </div>
          <div className="mt-1 text-xs text-gray-500">0 / {session.dc}</div>

          <div className="mt-3 text-xs text-gray-500">Time remaining</div>
          <div className="mt-1 h-3 w-full border border-black bg-[#0B0B0B]">
            <div
              className="h-full bg-amber-600 transition-all duration-200"
              style={{ width: "100%" }}
            />
          </div>
          <div className="mt-1 text-xs text-gray-500">
            0 / {session.hours} hours
          </div>

          <p className="mt-3 text-sm text-gray-400">
            Brew aborted. Your ingredients have been refunded.
          </p>
          <CloseButton onClick={onClose} />
        </>
      )}

      {phase === "success" && (
        <>
          <p className="mt-2 text-sm text-emerald-400">
            Success! You got: {resultItem?.name ?? "the result item"}.
          </p>
          <CloseButton onClick={onClose} />
        </>
      )}

      {phase === "failed" && (
        <>
          <p className="mt-2 text-sm text-red-500">
            The brew failed. The ingredients are lost.
          </p>
          <CloseButton onClick={onClose} />
        </>
      )}
    </ModalShell>
  );
}
