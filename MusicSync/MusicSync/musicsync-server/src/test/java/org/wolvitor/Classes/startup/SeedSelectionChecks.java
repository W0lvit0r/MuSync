package org.wolvitor.Classes.startup;

import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellChoiceAccess;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

// Character creation B2: the shape rules for the PROFICIENCY choice
// properties of a seeded Selection (allowed list, grant level, class scope,
// Expertise precondition), shared by the class, species and subclass
// Srd*SeedFileTests, and (B3a) for its SPELLS choice settings, shared by all
// four. The files have their own Selection record, so the
// caller passes the components. A typo in an allowed value would otherwise
// only surface as an option nobody can pick; an unknown skill name fails the
// whole seed apply.
final class SeedSelectionChecks {

    // The names SkillDefinitionSeeder writes; the seed writer resolves
    // allowedSkills against them.
    static final Set<String> PHB_SKILLS = Set.of("Acrobatics", "Animal Handling", "Arcana", "Athletics", "Deception",
            "History", "Insight", "Intimidation", "Investigation", "Medicine", "Nature", "Perception", "Performance",
            "Persuasion", "Religion", "Sleight of Hand", "Stealth", "Survival");

    private SeedSelectionChecks() {
    }

    // `picks` = the picks of every pick-count row; `classFile` = the only
    // file whose Selections may carry a class scope.
    static void check(String w, SelectionType type, ProficiencyCategory category, List<String> allowedValues,
                      List<String> allowedSkills, ProficencyLevel level, ClassScope scope,
                      boolean requiresProficiency, List<Integer> picks, boolean classFile) {
        assertThat(allowedValues).as("%s: allowedValues is required", w).isNotNull().doesNotHaveDuplicates();
        assertThat(allowedSkills).as("%s: allowedSkills is required", w).isNotNull().doesNotHaveDuplicates();
        if (!classFile) assertThat(scope).as("%s: classScope outside the class file", w).isNull();
        if (requiresProficiency) {
            assertThat(level).as("%s: requiresProficiency only with EXPERTISE", w).isEqualTo(ProficencyLevel.EXPERTISE);
        }
        if (type != SelectionType.PROFICIENCY) {
            assertThat(allowedValues).as(w).isEmpty();
            assertThat(allowedSkills).as(w).isEmpty();
            assertThat(level).as(w).isNull();
            assertThat(scope).as(w).isNull();
            assertThat(requiresProficiency).as(w).isFalse();
            return;
        }
        if (category == ProficiencyCategory.SKILL) {
            assertThat(allowedValues).as("%s: a SKILL choice lists skills, not values", w).isEmpty();
            assertThat(PHB_SKILLS).as("%s: allowedSkills are PHB skills", w).containsAll(allowedSkills);
            assertThat(level).as(w).isIn(null, ProficencyLevel.FULL, ProficencyLevel.EXPERTISE);
        } else {
            assertThat(allowedSkills).as("%s: only a SKILL choice lists skills", w).isEmpty();
            assertThat(level).as("%s: only a SKILL choice has a grant level", w).isNull();
            assertThat(requiresProficiency).as(w).isFalse();
            assertThat(constants(category)).as("%s: allowedValues are %s constants", w, category).containsAll(allowedValues);
        }
        int size = allowedValues.size() + allowedSkills.size();
        if (size > 0) {
            picks.forEach(p -> assertThat(p).as("%s: picks within the allowed list", w).isLessThanOrEqualTo(size));
        }
    }

    // Character creation B3a: the SPELLS choice settings of a seeded
    // Selection, shared by all four Srd*SeedFileTests. Only a SPELLS choice
    // may restrict its picks or set an availability; only LIMITED has uses
    // and a rest type (P5: short or long rest).
    static void checkSpellChoice(String w, SelectionType type, boolean ritualOnly, boolean attackRollOnly,
                                 SpellChoiceAccess access, Integer uses, RegainAt regainAt) {
        if (type != SelectionType.SPELLS) {
            assertThat(ritualOnly).as("%s: ritualOnly only on a SPELLS choice", w).isFalse();
            assertThat(attackRollOnly).as("%s: attackRollOnly only on a SPELLS choice", w).isFalse();
            assertThat(access).as("%s: spellAccess only on a SPELLS choice", w).isNull();
        }
        if (access == SpellChoiceAccess.LIMITED) {
            assertThat(uses).as("%s: LIMITED needs uses", w).isNotNull().isGreaterThanOrEqualTo(1);
            assertThat(regainAt).as("%s: LIMITED regains at a rest", w).isIn(RegainAt.SHORT_REST, RegainAt.LONG_REST);
        } else {
            assertThat(uses).as("%s: uses only with LIMITED", w).isNull();
            assertThat(regainAt).as("%s: regain only with LIMITED", w).isNull();
        }
    }

    // The phrases the pre-B3a notes used for a restriction or use the model
    // could not hold; no note of a seeded spell choice may still say so.
    static void assertNoStaleSpellChoiceNote(String w, String note) {
        if (note == null) return;
        assertThat(note).as("%s: curation note", w).doesNotContain("can't be held", "can't be attached",
                "cannot be enforced", "can't restrict");
    }

    private static Set<String> constants(ProficiencyCategory category) {
        Class<? extends Enum<?>> type = switch (category) {
            case ARMOR -> ArmorProficiency.class;
            case WEAPON -> WeaponProficiency.class;
            case TOOL -> ToolProficiency.class;
            case LANGUAGE -> Language.class;
            case SKILL -> throw new IllegalArgumentException("SKILL has no value enum");
        };
        return Arrays.stream(type.getEnumConstants()).map(Enum::name).collect(Collectors.toSet());
    }
}
