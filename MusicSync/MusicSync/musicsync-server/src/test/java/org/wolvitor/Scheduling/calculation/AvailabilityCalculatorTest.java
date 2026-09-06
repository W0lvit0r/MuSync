package org.wolvitor.Scheduling.calculation;

import org.junit.jupiter.api.Test;
import org.wolvitor.Scheduling.entities.DayTimeOverride;
import org.wolvitor.Scheduling.entities.WeekdayRule;
import org.wolvitor.enums.AvailabilityColor;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AvailabilityCalculatorTest {

    private WeekdayRule rule(LocalTime start, LocalTime end, boolean allDay) {
        return new WeekdayRule(1L, 1L, 1L, DayOfWeek.MONDAY, start, end, allDay);
    }

    private DayTimeOverride override(LocalTime start, LocalTime end) {
        return new DayTimeOverride(1L, 1L, 1L, java.time.LocalDate.of(2026, 9, 7), start, end);
    }

    // --- computeWindow precedence ---

    @Test
    void struckOutBeatsEverything() {
        DayWindow window = AvailabilityCalculator.computeWindow(
                true, AvailabilityColor.GREEN, rule(LocalTime.of(9, 0), LocalTime.of(17, 0), false),
                override(LocalTime.of(8, 0), LocalTime.of(9, 0)));

        assertThat(window.available()).isFalse();
    }

    @Test
    void redColorIsExcludedEvenWithoutStrikeout() {
        DayWindow window = AvailabilityCalculator.computeWindow(false, AvailabilityColor.RED, null, null);

        assertThat(window.available()).isFalse();
    }

    @Test
    void unsetColorIsExcluded() {
        DayWindow window = AvailabilityCalculator.computeWindow(false, null, null, null);

        assertThat(window.available()).isFalse();
    }

    @Test
    void overrideSupersedesWeekdayRule() {
        DayWindow window = AvailabilityCalculator.computeWindow(
                false, AvailabilityColor.GREEN,
                rule(LocalTime.of(19, 30), LocalTime.of(23, 0), false),
                override(LocalTime.of(17, 0), LocalTime.of(23, 0)));

        assertThat(window.available()).isTrue();
        assertThat(window.allDay()).isFalse();
        assertThat(window.startTime()).isEqualTo(LocalTime.of(17, 0));
        assertThat(window.endTime()).isEqualTo(LocalTime.of(23, 0));
    }

    @Test
    void missingWeekdayRuleIsNonRestraining() {
        DayWindow window = AvailabilityCalculator.computeWindow(false, AvailabilityColor.YELLOW, null, null);

        assertThat(window.available()).isTrue();
        assertThat(window.allDay()).isTrue();
    }

    @Test
    void allDayFlagIsNonRestrainingEvenIfTimesArePresent() {
        DayWindow window = AvailabilityCalculator.computeWindow(
                false, AvailabilityColor.GREEN, rule(LocalTime.of(9, 0), LocalTime.of(17, 0), true), null);

        assertThat(window.available()).isTrue();
        assertThat(window.allDay()).isTrue();
    }

    @Test
    void weekdayRuleAppliesWhenNoOverride() {
        DayWindow window = AvailabilityCalculator.computeWindow(
                false, AvailabilityColor.GREEN, rule(LocalTime.of(9, 0), LocalTime.of(17, 0), false), null);

        assertThat(window.available()).isTrue();
        assertThat(window.startTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(window.endTime()).isEqualTo(LocalTime.of(17, 0));
    }

    // --- DayWindow.restrained defensive guard ---

    @Test
    void restrainedWithInvertedTimesIsExcluded() {
        DayWindow window = DayWindow.restrained(LocalTime.of(17, 0), LocalTime.of(9, 0));

        assertThat(window.available()).isFalse();
    }

    // --- combine ---

    @Test
    void combineExcludesTheDayIfAnyPlayerIsExcluded() {
        DayWindow combined = AvailabilityCalculator.combine(List.of(
                DayWindow.unrestricted(),
                DayWindow.excluded()));

        assertThat(combined.available()).isFalse();
    }

    @Test
    void combineOfAllAllDayPlayersIsAllDay() {
        DayWindow combined = AvailabilityCalculator.combine(List.of(DayWindow.unrestricted(), DayWindow.unrestricted()));

        assertThat(combined.available()).isTrue();
        assertThat(combined.allDay()).isTrue();
    }

    @Test
    void combineNarrowsToTheOverlappingWindow() {
        DayWindow combined = AvailabilityCalculator.combine(List.of(
                DayWindow.restrained(LocalTime.of(9, 0), LocalTime.of(17, 0)),
                DayWindow.restrained(LocalTime.of(12, 0), LocalTime.of(20, 0))));

        assertThat(combined.available()).isTrue();
        assertThat(combined.startTime()).isEqualTo(LocalTime.of(12, 0));
        assertThat(combined.endTime()).isEqualTo(LocalTime.of(17, 0));
    }

    @Test
    void combineIgnoresAllDayPlayersWhenNarrowing() {
        DayWindow combined = AvailabilityCalculator.combine(List.of(
                DayWindow.unrestricted(),
                DayWindow.restrained(LocalTime.of(12, 0), LocalTime.of(20, 0))));

        assertThat(combined.available()).isTrue();
        assertThat(combined.allDay()).isFalse();
        assertThat(combined.startTime()).isEqualTo(LocalTime.of(12, 0));
        assertThat(combined.endTime()).isEqualTo(LocalTime.of(20, 0));
    }

    @Test
    void combineWithNoOverlapIsExcluded() {
        DayWindow combined = AvailabilityCalculator.combine(List.of(
                DayWindow.restrained(LocalTime.of(9, 0), LocalTime.of(11, 0)),
                DayWindow.restrained(LocalTime.of(14, 0), LocalTime.of(17, 0))));

        assertThat(combined.available()).isFalse();
    }

    @Test
    void combineOfEmptyListIsExcluded() {
        DayWindow combined = AvailabilityCalculator.combine(List.of());

        assertThat(combined.available()).isFalse();
    }
}
