package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;

import java.util.ArrayList;
import java.util.List;

// One subclass, on its own (GET .../subclasses/{id}) or inside a
// SubclassGroupDTO. campaignId is null for a global (read-only) subclass.
// inherited is true when this subclass reached the response through a
// homebrew class's D9 inheritance from the global class it replaces --
// never true when the subclass is listed under its own parent class.
@Getter
@Setter
@NoArgsConstructor
public class SubclassDTO {
    private Long id;
    private Long classId;
    private String className;
    private Long campaignId;
    private String name;
    private boolean inherited;
    private List<FeatureDTO> features;

    // Seeding spec D5 (model-extensions Task 8): null when this subclass
    // defers to its class's progression -- see CasterProgressionResolver.
    // Hand-written 7-arg constructor rather than @AllArgsConstructor, same
    // pattern as OptionRequestDTO (model-extensions Task 4): this field is
    // set via its setter so the existing 7-arg callers don't break.
    private CasterProgression casterProgression;

    // Derived sheet values: the ability this subclass casts with. null on
    // the rename PUT = unchanged; cleared together with casterProgression.
    private Ability spellcastingAbility;

    // P1: the class whose spell list a casting subclass uses; null = its
    // parent class's. On the PUT, null = unchanged; cleared with casterProgression.
    private Long spellListClassId;

    // Task 9 (Subclasses D5): this subclass's own spell-budget rows, empty
    // by default. Set via its setter, same pattern as casterProgression --
    // most callers never touch it, only getSubclass and the new
    // setBudgets route.
    private List<ClassSpellBudgetRowDTO> budgets = new ArrayList<>();

    public SubclassDTO(Long id, Long classId, String className, Long campaignId, String name, boolean inherited,
                        List<FeatureDTO> features) {
        this.id = id;
        this.classId = classId;
        this.className = className;
        this.campaignId = campaignId;
        this.name = name;
        this.inherited = inherited;
        this.features = features;
    }
}
