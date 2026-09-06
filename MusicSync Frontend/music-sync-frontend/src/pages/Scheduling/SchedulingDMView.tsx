import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useCampaignSocket } from "@/context/CampaignSocketContext";
import {
  DayColorCounts,
  useSchedulingDayColorCounts,
} from "@/hooks/useSchedulingDayColorCounts";
import { useSchedulingPossibleDates } from "@/hooks/useSchedulingPossibleDates";
import { useSchedulingStrikeouts } from "@/hooks/useSchedulingStrikeouts";
import { DayColor } from "@/types/SchedulingTypes";
import { getTwoMonthCalendar, toISODate } from "@/utils/schedulingCalendar";
import CalendarMonthGrid from "./CalendarMonthGrid";
import DMStrikeoutCalendarDay from "./DMStrikeoutCalendarDay";
import MonthSwitcher from "./MonthSwitcher";
import PlayerSelectionList from "./PlayerSelectionList";
import PossibleDatesList from "./PossibleDatesList";

interface SchedulingDMViewProps {
  campaignId: number;
  isOwner: string;
}

const CALENDAR_MONTHS = getTwoMonthCalendar();

function worstColor(counts: DayColorCounts | undefined): DayColor {
  if (!counts) return "GREEN";
  if (counts.RED > 0) return "RED";
  if (counts.YELLOW > 0) return "YELLOW";
  return "GREEN";
}

export default function SchedulingDMView({
  campaignId,
  isOwner,
}: SchedulingDMViewProps) {
  const navigate = useNavigate();
  const { loading, error, isStruckOut, toggle } =
    useSchedulingStrikeouts(campaignId);

  const [activeMonthIndex, setActiveMonthIndex] = useState(0);

  const { players, currentUserId } = useCampaignSocket();
  const availablePlayers = players.filter((p) => !p.dungeonMaster);

  // Default to considering every online player; the DM can then deselect
  // some (e.g. to plan a duo session).
  const [selectedPlayerIds, setSelectedPlayerIds] = useState<number[]>([]);
  const defaultedRef = useRef(false);
  useEffect(() => {
    if (!defaultedRef.current && availablePlayers.length > 0) {
      setSelectedPlayerIds(availablePlayers.map((p) => p.userId));
      defaultedRef.current = true;
    }
  }, [availablePlayers]);

  function togglePlayer(userId: number) {
    setSelectedPlayerIds((prev) =>
      prev.includes(userId)
        ? prev.filter((id) => id !== userId)
        : [...prev, userId],
    );
  }

  const {
    possibleDates,
    loading: possibleDatesLoading,
    error: possibleDatesError,
  } = useSchedulingPossibleDates(campaignId, currentUserId, selectedPlayerIds);

  // GREEN/YELLOW/RED tallies per day, scoped to only the currently
  // considered (selected) players.
  const { counts: dayColorCounts } = useSchedulingDayColorCounts(
    campaignId,
    selectedPlayerIds,
  );
  const hasConsideredPlayers = selectedPlayerIds.length > 0;

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Scheduling</h1>
          <p className="mt-0.5 text-sm text-gray-500">
            Campaign #{campaignId} &middot; DM view
          </p>
        </div>
        <button
          onClick={() => navigate(`/homepage/${campaignId}/${isOwner}`)}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Back
        </button>
      </div>

      {loading ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-gray-600">Loading...</p>
        </div>
      ) : error ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-red-500">{error}</p>
        </div>
      ) : (
        <div className="grid grid-cols-[1fr_280px] gap-6 p-8">
          <div>
            <p className="mb-3 text-sm tracking-wide text-gray-400">
              Click a day to strike it out — struck-out days are hidden
              from players and excluded from possible-session search. Days
              are tinted by the considered players' worst pick for that
              date.
            </p>
            <div className="mx-auto w-full max-w-lg">
              <MonthSwitcher
                months={CALENDAR_MONTHS}
                activeIndex={activeMonthIndex}
                onChange={setActiveMonthIndex}
              />
              <CalendarMonthGrid
                month={CALENDAR_MONTHS[activeMonthIndex]}
                renderDay={(date) => {
                  const iso = toISODate(date);
                  return (
                    <DMStrikeoutCalendarDay
                      date={date}
                      struckOut={isStruckOut(iso)}
                      onToggle={() => toggle(iso)}
                      counts={dayColorCounts[iso]}
                      worst={
                        hasConsideredPlayers
                          ? worstColor(dayColorCounts[iso])
                          : null
                      }
                    />
                  );
                }}
              />
            </div>
          </div>

          <PlayerSelectionList
            players={availablePlayers}
            selectedIds={selectedPlayerIds}
            onToggle={togglePlayer}
          />

          <PossibleDatesList
            possibleDates={possibleDates}
            loading={possibleDatesLoading}
            error={possibleDatesError}
          />
        </div>
      )}
    </div>
  );
}
