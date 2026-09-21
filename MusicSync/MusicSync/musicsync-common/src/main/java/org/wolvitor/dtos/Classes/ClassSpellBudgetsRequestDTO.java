package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// Body for PUT /{campaignId}/classes/{classId}/budgets. Full-replace, not
// partial-update like UpdateClassRequestDTO: every row in the class's
// budget table is deleted and re-inserted from `rows` (see
// ClassManagementService.setBudgets), so there is no per-row "unchanged"
// semantics to preserve here -- the whole set is the caller's to define.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ClassSpellBudgetsRequestDTO {
    private List<ClassSpellBudgetRowDTO> rows;
}
