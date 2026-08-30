import { useEffect, useState } from "react";
import { rollBrew, startBrew } from "@/services/potionCraftService";
import {
  BrewOutcome,
  BrewStartResponseDTO,
  CatalogItemDTO,
  DieType,
  RecipeDTO,
} from "@/types/PotionCraftTypes";
import DieBonusSelector from "./DieBonusSelector";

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
  const [starting, setStarting] = useState(true);
  const [rolling, setRolling] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [outcome, setOutcome] = useState<BrewOutcome | null>(null);
  const [resultItem, setResultItem] = useState<CatalogItemDTO | null>(null);

  useEffect(() => {
    let cancelled = false;

    async function start() {
      setStarting(true);
      setError(null);
      try {
        const result = await startBrew(String(campaignId), recipe.id, userId);
        if (!cancelled) setSession(result);
      } catch (err) {
        console.error("Failed to start brew:", err);
        if (!cancelled) setError("Failed to start brewing.");
      } finally {
        if (!cancelled) setStarting(false);
      }
    }

    start();

    return () => {
      cancelled = true;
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
      setSession({
        ...session,
        brewingProgress: result.brewingProgress,
        investedHours: result.investedHours,
      });
      setOutcome(result.outcome);
      if (result.outcome === "SUCCESS") {
        setResultItem(result.resultItem);
      }
    } catch (err) {
      console.error("Failed to roll brew:", err);
      setError("Failed to roll. Try again.");
    } finally {
      setRolling(false);
    }
  }

  const phase = starting
    ? "starting"
    : !session
      ? "start-failed"
      : outcome === "SUCCESS"
        ? "success"
        : outcome === "FAILED"
          ? "failed"
          : "brewing";

  const progressPercent =
    session && session.dc > 0
      ? Math.min(100, Math.round((session.brewingProgress / session.dc) * 100))
      : 0;
  const remainingPercent = session
    ? Math.max(
        0,
        Math.round((1 - session.investedHours / session.hours) * 100),
      )
    : 0;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80">
      <div className="w-[420px] border border-black bg-[#151515] p-6 shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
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
            <div className="mt-4 flex justify-end">
              <button
                onClick={onClose}
                className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
              >
                Close
              </button>
            </div>
          </>
        )}

        {phase === "brewing" && session && (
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

            <div className="mt-4 flex justify-end">
              <button
                onClick={handleBrew}
                disabled={rolling}
                className="border border-[#2A2A2A] bg-indigo-700 px-4 py-2 text-sm tracking-wide text-white transition hover:bg-indigo-600 disabled:cursor-not-allowed disabled:bg-[#1A1A1A] disabled:text-gray-500"
              >
                {rolling ? "Rolling..." : "Brew 1 hour"}
              </button>
            </div>
          </>
        )}

        {phase === "success" && (
          <>
            <p className="mt-2 text-sm text-emerald-400">
              Success! You got: {resultItem?.name ?? "the result item"}.
            </p>
            <div className="mt-4 flex justify-end">
              <button
                onClick={onClose}
                className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
              >
                Close
              </button>
            </div>
          </>
        )}

        {phase === "failed" && (
          <>
            <p className="mt-2 text-sm text-red-500">
              The brew failed. The ingredients are lost.
            </p>
            <div className="mt-4 flex justify-end">
              <button
                onClick={onClose}
                className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
              >
                Close
              </button>
            </div>
          </>
        )}
      </div>
    </div>
  );
}
