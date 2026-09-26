import { PossibleDateDTO } from "@/types/SchedulingTypes";
import { isOpenEndTime } from "@/utils/schedulingTime";

interface PossibleDatesListProps {
  possibleDates: PossibleDateDTO[];
  loading: boolean;
  error: string | null;
}

function formatWindow(entry: PossibleDateDTO): string {
  if (entry.allDay) return "Any time works";
  const end = isOpenEndTime(entry.endTime) ? "Open End" : entry.endTime?.slice(0, 5);
  return `${entry.startTime?.slice(0, 5)} – ${end}`;
}

// Readable list of the considered players' overlapping availability
// windows, with a friendly empty state when no common window exists
// (MUSYNC-72). Re-renders whenever the parent's player selection (and
// therefore the possible-dates query) changes.
export default function PossibleDatesList({
  possibleDates,
  loading,
  error,
}: PossibleDatesListProps) {
  return (
    <div className="w-full border border-[#1E1E1E] bg-[#111111] p-4">
      <p className="mb-2 text-sm tracking-wide text-gray-400">
        Possible session dates
      </p>
      {loading ? (
        <p className="text-xs text-gray-600">Loading...</p>
      ) : error ? (
        <p className="text-xs text-red-500">{error}</p>
      ) : possibleDates.length === 0 ? (
        <p className="text-xs text-gray-600">
          No common window for the selected players.
        </p>
      ) : (
        possibleDates.map((entry) => (
          <div
            key={entry.date}
            className="flex items-center justify-between border-b border-[#1E1E1E] py-1.5 text-sm last:border-b-0"
          >
            <span className="text-[#EDEDED]">{entry.date}</span>
            <span className="text-xs text-gray-500">{formatWindow(entry)}</span>
          </div>
        ))
      )}
    </div>
  );
}
