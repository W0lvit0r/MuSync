package org.wolvitor.dtos.Scheduling;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

// On upsert, sending both startTime and endTime as null clears any
// existing override for that date (reverting to the weekday rule).
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class DayOverrideDTO {
    private LocalDate date;
    private LocalTime startTime;
    private LocalTime endTime;
}
