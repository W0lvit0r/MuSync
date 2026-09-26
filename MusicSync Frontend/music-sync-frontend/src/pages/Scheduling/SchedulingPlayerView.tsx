import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { useCampaignSocket } from "@/context/CampaignSocketContext";
import { useSchedulingDayColorCounts } from "@/hooks/useSchedulingDayColorCounts";
import { useSchedulingPlayerData } from "@/hooks/useSchedulingPlayerData";
import { useSchedulingStrikeouts } from "@/hooks/useSchedulingStrikeouts";
import { getTwoMonthCalendar, toISODate } from "@/utils/schedulingCalendar";
import CalendarMonthGrid from "./CalendarMonthGrid";
import MonthSwitcher from "./MonthSwitcher";
import PlayerCalendarDay from "./PlayerCalendarDay";
import WeekdayRulesPanel from "./WeekdayRulesPanel";

interface SchedulingPlayerViewProps {
  campaignId: number;
  isOwner: string;
}

const CALENDAR_MONTHS = getTwoMonthCalendar();

export default function SchedulingPlayerView({
  campaignId,
  isOwner,
}: SchedulingPlayerViewProps) {
  const navigate = useNavigate();
  const {
    userId,
    loading,
    error,
    dayColors,
    getDayColor,
    selectDayColor,
    weekdayRules,
    updateWeekdayRule,
    getDayOverride,
    updateDayOverride,
    saving,
    saveError,
    saveSuccess,
    save,
  } = useSchedulingPlayerData(campaignId);
  const { isStruckOut } = useSchedulingStrikeouts(campaignId);

  const [activeMonthIndex, setActiveMonthIndex] = useState(0);

  // Aggregate GREEN/YELLOW/RED tallies across every player (including
  // yourself, via your own live in-progress edits rather than a re-fetch)
  // for the per-day count buttons.
  const { players } = useCampaignSocket();
  const availablePlayers = players.filter((p) => !p.dungeonMaster);
  const { counts } = useSchedulingDayColorCounts(
    campaignId,
    availablePlayers.map((p) => p.userId),
    userId !== null ? { userId, dayColors } : undefined,
  );

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Scheduling</h1>
          <p className="mt-0.5 text-sm text-gray-500">Campaign #{campaignId}</p>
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
        <>
          <div className="flex flex-1 flex-col items-center gap-6 p-8">
            <div className="w-full max-w-6xl">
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
                    <PlayerCalendarDay
                      date={date}
                      color={getDayColor(iso)}
                      onSelectColor={(color) => selectDayColor(iso, color)}
                      override={getDayOverride(iso)}
                      onOverrideChange={(patch) =>
                        updateDayOverride(iso, patch)
                      }
                      struckOut={isStruckOut(iso)}
                      counts={counts[iso]}
                    />
                  );
                }}
              />
            </div>

            <div className="w-full max-w-6xl">
              <WeekdayRulesPanel
                rules={weekdayRules}
                onChange={updateWeekdayRule}
              />
            </div>
          </div>

          <div className="flex items-center justify-end gap-4 border-t border-[#1E1E1E] px-8 py-5">
            {saveError && <p className="text-sm text-red-500">{saveError}</p>}
            {saveSuccess && !saveError && (
              <p className="text-sm text-green-500">Saved.</p>
            )}
            <button
              onClick={save}
              disabled={saving}
              className="border border-[#2A2A2A] bg-[#151515] px-6 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
            >
              {saving ? "Saving..." : "Save"}
            </button>
          </div>
        </>
      )}
    </div>
  );
}
