import { useEffect, useMemo, useRef, useState } from "react";
import { getRecipes } from "@/services/potionCraftService";
import { abortTeamUp, rollTeamUp } from "@/services/teamUpService";
import { DieType, RecipeDTO } from "@/types/PotionCraftTypes";
import {
  TeamUpParticipantRollDTO,
  TeamUpRollResponseDTO,
  TeamUpSessionDTO,
} from "@/types/TeamUpTypes";
import ModalShell from "../ModalShell";
import CloseButton from "../CloseButton";
import { toPercent } from "../progress";
import TeamUpParticipantRow from "./TeamUpParticipantRow";

type Phase = "active" | "halfway" | "closed";
type ClosedOutcome =
  | "SUCCESS"
  | "FAILED"
  | "ABORTED"
  | "ENDED"
  | "LEARNING_COMPLETE";

interface TeamUpModalProps {
  campaignId: number;
  currentUserId: number;
  isDM: boolean;
  session: TeamUpSessionDTO;
  onDismiss: () => void;
}

export default function TeamUpModal({
  campaignId,
  currentUserId,
  isDM,
  session,
  onDismiss,
}: TeamUpModalProps) {
  const [recipe, setRecipe] = useState<RecipeDTO | null>(null);
  const [recipeError, setRecipeError] = useState<string | null>(null);

  // The DM's own authoritative copy, seeded once from the initial `session`
  // prop (lazy initializer — never re-seeded on later prop changes) and
  // from then on updated only from rollTeamUp/abortTeamUp responses. Never
  // re-synced from `session` afterward — see the design doc's "Outcome
  // visibility" section for why. Non-DM viewers ignore this entirely and
  // read `session` directly on every render.
  const [dmSession, setDmSession] = useState<TeamUpSessionDTO>(() => session);

  const [phase, setPhase] = useState<Phase>("active");
  const [outcome, setOutcome] = useState<ClosedOutcome | null>(null);
  const [resultItemName, setResultItemName] = useState<string | null>(null);
  const halfwayShown = useRef(false);

  const [rollSelections, setRollSelections] = useState<
    Record<number, { die: DieType; bonus: number }>
  >({});
  const [rolling, setRolling] = useState(false);
  const [aborting, setAborting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Every viewer needs the recipe's name/dc/hours/itemResult. `userId` here
  // is an ordinary query param (see plan's Global Constraints) — safe to
  // pass the current viewer's own id regardless of whether they're the DM.
  useEffect(() => {
    let cancelled = false;
    getRecipes(String(campaignId), currentUserId)
      .then((recipes) => {
        if (cancelled) return;
        const found = recipes.find((r) => r.id === session.recipeId) ?? null;
        if (!found) {
          setRecipeError("Recipe not found.");
        } else {
          setRecipe(found);
        }
      })
      .catch((err) => {
        console.error("Failed to load Team-Up recipe:", err);
        if (!cancelled) setRecipeError("Failed to load recipe.");
      });
    return () => {
      cancelled = true;
    };
  }, [campaignId, currentUserId, session.recipeId]);

  // Keep the DM's per-participant die/bonus selections in sync with who's
  // still in the session (participants only ever shrinks after initiate,
  // in Learning mode, as players finish).
  useEffect(() => {
    if (!isDM) return;
    setRollSelections((prev) => {
      const next: Record<number, { die: DieType; bonus: number }> = {};
      for (const participant of dmSession.participants) {
        next[participant.userId] = prev[participant.userId] ?? {
          die: "D4",
          bonus: 0,
        };
      }
      return next;
    });
  }, [isDM, dmSession.participants]);

  // Non-DM: the global visibility gate in CampaignSocketContext already
  // unmounts this component the instant a Learning-mode participant is no
  // longer listed, so the only "closed" case reachable here is a
  // Brewing-mode session ending while this viewer is still listed.
  useEffect(() => {
    if (isDM) return;
    if (!session.active) {
      setPhase("closed");
      setOutcome(session.mode === "BREWING" ? "ENDED" : "LEARNING_COMPLETE");
    }
  }, [isDM, session.active, session.mode]);

  const activeSession = isDM ? dmSession : session;

  const highest = useMemo(() => {
    const rolls = activeSession.participants
      .map((p) => p.lastRoll)
      .filter((v): v is number => v !== null);
    return rolls.length > 0 ? Math.max(...rolls) : null;
  }, [activeSession.participants]);

  async function handleRoll() {
    if (!recipe) return;
    setRolling(true);
    setError(null);
    try {
      const rolls: TeamUpParticipantRollDTO[] = dmSession.participants.map(
        (p) => ({
          userId: p.userId,
          die: rollSelections[p.userId]?.die ?? "D4",
          bonus: rollSelections[p.userId]?.bonus ?? 0,
        }),
      );
      const result: TeamUpRollResponseDTO = await rollTeamUp(
        String(campaignId),
        session.id,
        currentUserId,
        { rolls },
      );

      if (result.mode === "BREWING") {
        if (result.outcome === "SUCCESS") {
          setResultItemName(result.resultItem?.name ?? recipe.itemResult.name);
          setOutcome("SUCCESS");
          setPhase("closed");
          return;
        }
        if (result.outcome === "FAILED") {
          setOutcome("FAILED");
          setPhase("closed");
          return;
        }

        const updated: TeamUpSessionDTO = {
          ...dmSession,
          investedHours: result.investedHours,
          brewingProgress: result.brewingProgress,
          participants: dmSession.participants.map((p) => {
            const r = result.results.find((rr) => rr.userId === p.userId);
            return r ? { ...p, lastRoll: r.total } : p;
          }),
        };
        setDmSession(updated);

        if (
          !halfwayShown.current &&
          result.investedHours === recipe.hours / 2
        ) {
          halfwayShown.current = true;
          setPhase("halfway");
        }
        return;
      }

      // LEARNING mode: drop finished participants, apply the rest's rolls.
      const remaining = dmSession.participants
        .filter((p) => !result.finishedUserIds.includes(p.userId))
        .map((p) => {
          const r = result.results.find((rr) => rr.userId === p.userId);
          return r ? { ...p, lastRoll: r.total } : p;
        });
      setDmSession({ ...dmSession, participants: remaining });

      if (remaining.length === 0) {
        setOutcome("LEARNING_COMPLETE");
        setPhase("closed");
      }
    } catch (err) {
      console.error("Failed to roll Team-Up:", err);
      setError("Failed to roll. Try again.");
    } finally {
      setRolling(false);
    }
  }

  async function handleAbort() {
    setAborting(true);
    setError(null);
    try {
      await abortTeamUp(String(campaignId), session.id, currentUserId);
      setOutcome("ABORTED");
      setPhase("closed");
    } catch (err) {
      console.error("Failed to abort Team-Up:", err);
      setError("Failed to abort. Try again.");
    } finally {
      setAborting(false);
    }
  }

  function handleContinue() {
    setPhase("active");
  }

  if (recipeError) {
    return (
      <ModalShell>
        <p className="text-sm text-red-500">{recipeError}</p>
        <CloseButton onClick={onDismiss} />
      </ModalShell>
    );
  }

  if (!recipe) {
    return (
      <ModalShell>
        <p className="text-sm text-gray-500">Loading Team-Up...</p>
      </ModalShell>
    );
  }

  const progressPercent =
    activeSession.brewingProgress !== null
      ? toPercent(activeSession.brewingProgress, recipe.dc)
      : 0;
  const remainingPercent =
    activeSession.investedHours !== null
      ? toPercent(recipe.hours - activeSession.investedHours, recipe.hours)
      : 0;

  return (
    <ModalShell>
      <h2 className="mb-1 text-lg tracking-wide text-[#EDEDED]">
        PotionCraft Team-Up
      </h2>
      <p className="mb-4 text-sm text-gray-500">
        {recipe.name} &middot;{" "}
        {activeSession.mode === "BREWING" ? "Brewing" : "Learning"}
      </p>

      {(phase === "active" || phase === "halfway") && (
        <>
          <div className="flex flex-col gap-2">
            {activeSession.participants.map((participant) => (
              <TeamUpParticipantRow
                key={participant.userId}
                participant={participant}
                isHighest={
                  highest !== null && participant.lastRoll === highest
                }
                editable={isDM}
                die={rollSelections[participant.userId]?.die ?? "D4"}
                bonus={rollSelections[participant.userId]?.bonus ?? 0}
                onDieChange={(die) =>
                  setRollSelections((prev) => ({
                    ...prev,
                    [participant.userId]: {
                      die,
                      bonus: prev[participant.userId]?.bonus ?? 0,
                    },
                  }))
                }
                onBonusChange={(bonus) =>
                  setRollSelections((prev) => ({
                    ...prev,
                    [participant.userId]: {
                      die: prev[participant.userId]?.die ?? "D4",
                      bonus,
                    },
                  }))
                }
              />
            ))}
          </div>

          {activeSession.mode === "BREWING" && (
            <>
              <div className="mt-4 text-xs text-gray-500">
                Brewing progress
              </div>
              <div className="mt-1 h-3 w-full border border-black bg-[#0B0B0B]">
                <div
                  className="h-full bg-indigo-600 transition-all duration-200"
                  style={{ width: `${progressPercent}%` }}
                />
              </div>
              <div className="mt-1 text-xs text-gray-500">
                {activeSession.brewingProgress} / {recipe.dc}
              </div>

              <div className="mt-3 text-xs text-gray-500">Time remaining</div>
              <div className="mt-1 h-3 w-full border border-black bg-[#0B0B0B]">
                <div
                  className="h-full bg-amber-600 transition-all duration-200"
                  style={{ width: `${remainingPercent}%` }}
                />
              </div>
              <div className="mt-1 text-xs text-gray-500">
                {activeSession.investedHours} / {recipe.hours} hours
              </div>
            </>
          )}

          {error && <p className="mt-2 text-xs text-red-500">{error}</p>}

          {isDM && phase === "active" && (
            <div className="mt-4 flex justify-end">
              <button
                onClick={handleRoll}
                disabled={rolling}
                className="border border-[#2A2A2A] bg-indigo-700 px-4 py-2 text-sm tracking-wide text-white transition hover:bg-indigo-600 disabled:cursor-not-allowed disabled:bg-[#1A1A1A] disabled:text-gray-500"
              >
                {rolling
                  ? "Rolling..."
                  : activeSession.mode === "BREWING"
                    ? "Brew 1 hour"
                    : "Learn 1 hour"}
              </button>
            </div>
          )}

          {isDM && phase === "halfway" && (
            <>
              <p className="mt-3 text-sm text-amber-400">
                Halfway there. Continue brewing, or abort and refund the
                party's ingredients?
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

      {phase === "closed" && outcome === "SUCCESS" && (
        <>
          <p className="mt-2 text-sm text-emerald-400">
            Success! The party got: {resultItemName}.
          </p>
          <CloseButton onClick={onDismiss} />
        </>
      )}

      {phase === "closed" && outcome === "FAILED" && (
        <>
          <p className="mt-2 text-sm text-red-500">
            The brew failed. The ingredients are lost.
          </p>
          <CloseButton onClick={onDismiss} />
        </>
      )}

      {phase === "closed" && outcome === "ABORTED" && (
        <>
          <p className="mt-2 text-sm text-gray-400">
            Team-Up aborted. The party's ingredients have been refunded.
          </p>
          <CloseButton onClick={onDismiss} />
        </>
      )}

      {phase === "closed" && outcome === "ENDED" && (
        <>
          <p className="mt-2 text-sm text-gray-400">
            The Team-Up has ended — check with your DM to see what happened.
          </p>
          <CloseButton onClick={onDismiss} />
        </>
      )}

      {phase === "closed" && outcome === "LEARNING_COMPLETE" && (
        <>
          <p className="mt-2 text-sm text-emerald-400">
            Everyone finished learning the recipe!
          </p>
          <CloseButton onClick={onDismiss} />
        </>
      )}
    </ModalShell>
  );
}
