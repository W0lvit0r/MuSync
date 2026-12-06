package org.wolvitor.dtos.Scheduling;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.AvailabilityColor;

import java.time.LocalDate;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class DayColorDTO {
    private LocalDate date;
    private AvailabilityColor color;
}
