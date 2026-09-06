package org.wolvitor.dtos.Scheduling;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.DayOfWeek;
import java.time.LocalTime;

// startTime/endTime are null (and ignored on upsert) when allDay is true.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class WeekdayRuleDTO {
    private DayOfWeek dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;
    private boolean allDay;
}
