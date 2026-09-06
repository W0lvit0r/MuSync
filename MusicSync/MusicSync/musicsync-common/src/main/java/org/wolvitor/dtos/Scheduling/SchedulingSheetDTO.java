package org.wolvitor.dtos.Scheduling;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// Response shape for both GET and POST /scheduling-sheet. All three lists
// are sparse - they only contain entries that have actually been saved.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SchedulingSheetDTO {
    private List<DayColorDTO> dayColors;
    private List<WeekdayRuleDTO> weekdayRules;
    private List<DayOverrideDTO> dayOverrides;
}
