package org.wolvitor.dtos.Scheduling;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

// startTime/endTime are null when allDay is true (every considered player
// is non-restraining that day).
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PossibleSessionWindowDTO {
    private LocalDate date;
    private LocalTime startTime;
    private LocalTime endTime;
    private boolean allDay;
}
