package org.wolvitor.Scheduling.calculation;

import java.time.LocalTime;

// The result of AvailabilityCalculator: whether a day is usable at all, and
// if so, whether it's restrained to a start/end window or "all day" (no
// time constraint). `startTime`/`endTime` are only meaningful when
// `available` is true and `allDay` is false.
public record DayWindow(boolean available, boolean allDay, LocalTime startTime, LocalTime endTime) {

    private static final DayWindow EXCLUDED = new DayWindow(false, false, null, null);
    private static final DayWindow UNRESTRICTED = new DayWindow(true, true, null, null);

    public static DayWindow excluded() {
        return EXCLUDED;
    }

    // Named unrestricted() rather than allDay() - the record already
    // generates an allDay() instance accessor for the boolean component.
    public static DayWindow unrestricted() {
        return UNRESTRICTED;
    }

    // Defensive: if the window turns out empty or inverted (bad data, or a
    // combine() with no overlap), it's not a usable window - excluded, not
    // a window with backwards times.
    public static DayWindow restrained(LocalTime startTime, LocalTime endTime) {
        if (startTime == null || endTime == null || !startTime.isBefore(endTime)) {
            return EXCLUDED;
        }
        return new DayWindow(true, false, startTime, endTime);
    }
}
