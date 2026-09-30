package org.wolvitor.Classes.startup;

import org.wolvitor.Classes.startup.SeedFeatureParts.SeedProficiency;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

// Derived-sheet-values D10: the shape rules for a seeded passive's
// `proficiencies`, shared by the four Srd*SeedFileTests. A grant's value is a
// constant of its category's enum (a typo would otherwise only surface as a
// grant the sheet can't render); SKILL grants name a skill and a level
// instead; firstClassOnly is meaningful only on class-owned features.
final class SeedProficiencyChecks {

    private SeedProficiencyChecks() {
    }

    static void check(String w, List<SeedProficiency> grants, boolean firstClassOnlyAllowed) {
        assertThat(grants).as("%s: proficiencies is required", w).isNotNull();
        for (SeedProficiency g : grants) {
            String gw = w + " / " + g.category() + " " + (g.value() != null ? g.value() : g.skill());
            assertThat(g.category()).as(gw).isNotNull();
            if (!firstClassOnlyAllowed) assertThat(g.firstClassOnly()).as("%s: firstClassOnly outside a class", gw).isFalse();
            switch (g.category()) {
                case SKILL -> {
                    assertThat(g.value()).as(gw).isNull();
                    assertThat(g.skill()).as(gw).isNotBlank();
                    assertThat(g.level()).as(gw).isIn(ProficencyLevel.FULL, ProficencyLevel.EXPERTISE);
                }
                case ARMOR -> checkValue(gw, g, ArmorProficiency.class);
                case WEAPON -> checkValue(gw, g, WeaponProficiency.class);
                case TOOL -> checkValue(gw, g, ToolProficiency.class);
                case LANGUAGE -> checkValue(gw, g, Language.class);
            }
        }
    }

    private static <E extends Enum<E>> void checkValue(String gw, SeedProficiency g, Class<E> type) {
        Set<String> names = Arrays.stream(type.getEnumConstants()).map(Enum::name).collect(Collectors.toSet());
        assertThat(g.skill()).as(gw).isNull();
        assertThat(g.level()).as(gw).isNull();
        assertThat(names).as("%s: a %s constant", gw, type.getSimpleName()).contains(g.value());
    }
}
