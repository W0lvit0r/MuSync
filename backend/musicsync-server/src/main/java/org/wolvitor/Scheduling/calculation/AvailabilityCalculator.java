package org.wolvitor.Scheduling.calculation;

import org.wolvitor.Scheduling.entities.DayTimeOverride;
import org.wolvitor.Scheduling.entities.WeekdayRule;
import org.wolvitor.enums.AvailabilityColor;

import java.time.LocalTime;
import java.util.List;

// Shared, dependency-free calculation used by both the Player-View sheet
// and the DM-View possible-dates endpoint (MUSYNC-59). Kept as plain
// static methods over plain inputs so it's testable without mocks or a
// Spring context.
public final class AvailabilityCalculator {

    private AvailabilityCalculator() {
    }

    // Precedence for one player on one day:
    //   1. DM strike-out on that date -> excluded, regardless of anything else.
    //   2. The player's own color is RED, or was never set -> excluded
    //      (an unset day carries no availability information, so it can't
    //      be counted as available; flagged in the FE contract).
    //   3. A day-specific override for that date, if present -> use it.
    //   4. Otherwise the weekday rule for that date's weekday. Missing
    //      rule or an explicit All-Day flag -> non-restraining (allDay).
    public static DayWindow computeWindow(
            boolean struckOut,
            AvailabilityColor color,
            WeekdayRule weekdayRule,
            DayTimeOverride override) {
        if (struckOut) {
            return DayWindow.excluded();
        }
        if (color == null || color == AvailabilityColor.RED) {
            return DayWindow.excluded();
        }
        if (override != null) {
            return DayWindow.restrained(override.getStartTime(), override.getEndTime());
        }
        if (weekdayRule == null || weekdayRule.isAllDay()) {
            return DayWindow.unrestricted();
        }
        return DayWindow.restrained(weekdayRule.getStartTime(), weekdayRule.getEndTime());
    }

    // Combines several players' windows for the same day into the single
    // feasible session window all of them share (MUSYNC-70). Excluded if
    // any considered player is excluded that day, or if the restrained
    // players' windows don't overlap. All-day players don't restrict the
    // result - only players with an actual start/end do.
    public static DayWindow combine(List<DayWindow> playerWindows) {
        if (playerWindows.isEmpty()) {
            return DayWindow.excluded();
        }
        LocalTime latestStart = null;
        LocalTime earliestEnd = null;
        for (DayWindow window : playerWindows) {
            if (!window.available()) {
                return DayWindow.excluded();
            }
            if (window.allDay()) {
                continue;
            }
            if (latestStart == null || window.startTime().isAfter(latestStart)) {
                latestStart = window.startTime();
            }
            if (earliestEnd == null || window.endTime().isBefore(earliestEnd)) {
                earliestEnd = window.endTime();
            }
        }
        if (latestStart == null) {
            // every considered player is all-day
            return DayWindow.unrestricted();
        }
        return DayWindow.restrained(latestStart, earliestEnd);
    }
}
