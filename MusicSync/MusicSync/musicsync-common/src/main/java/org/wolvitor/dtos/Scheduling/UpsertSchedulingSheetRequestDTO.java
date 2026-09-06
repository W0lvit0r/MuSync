package org.wolvitor.dtos.Scheduling;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// Each of the 3 lists is independently optional: a null list leaves that
// category untouched, an empty list is a no-op for it too (this endpoint
// only ever upserts - or, for dayOverrides, clears a single entry back to
// "use the weekday rule" - it never bulk-deletes a category).
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class UpsertSchedulingSheetRequestDTO {
    private List<DayColorDTO> dayColors;
    private List<WeekdayRuleDTO> weekdayRules;
    private List<DayOverrideDTO> dayOverrides;
}
