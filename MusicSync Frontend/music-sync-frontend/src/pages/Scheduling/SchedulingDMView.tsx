import { useNavigate } from "react-router-dom";
import { useSchedulingStrikeouts } from "@/hooks/useSchedulingStrikeouts";
import { getTwoMonthCalendar, toISODate } from "@/utils/schedulingCalendar";
import CalendarMonthGrid from "./CalendarMonthGrid";
import DMStrikeoutCalendarDay from "./DMStrikeoutCalendarDay";

interface SchedulingDMViewProps {
  campaignId: number;
  isOwner: string;
}

const CALENDAR_MONTHS = getTwoMonthCalendar();

export default function SchedulingDMView({
  campaignId,
  isOwner,
}: SchedulingDMViewProps) {
  const navigate = useNavigate();
  const { loading, error, isStruckOut, toggle } =
    useSchedulingStrikeouts(campaignId);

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
        <div className="flex flex-1 gap-6 p-8">
          <div className="flex-1">
            <p className="mb-3 text-sm tracking-wide text-gray-400">
              Click a day to strike it out — struck-out days are hidden
              from players and excluded from possible-session search.
            </p>
            <div className="grid grid-cols-2 gap-4">
              {CALENDAR_MONTHS.map((month) => (
                <CalendarMonthGrid
                  key={month.label}
                  month={month}
                  renderDay={(date) => {
                    const iso = toISODate(date);
                    return (
                      <DMStrikeoutCalendarDay
                        date={date}
                        struckOut={isStruckOut(iso)}
                        onToggle={() => toggle(iso)}
                      />
                    );
                  }}
                />
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
