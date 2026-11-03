package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.startup.SeedBackgroundFile.Entry;
import org.wolvitor.Classes.startup.SeedBackgroundFile.Equipment;
import org.wolvitor.Classes.startup.SeedBackgroundFile.GearItem;
import org.wolvitor.Classes.startup.SeedBackgroundFile.Part;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedPassive;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

// Validates seed/srd-backgrounds.json (Part C1), built by
// curation/backgrounds/build-seed.mjs. Plain JUnit + strict Jackson, like the
// feat seed-file test. Only Acolyte is seeded here (C9: the other twelve wait
// for the owner's approval).
class SrdBackgroundSeedFileTest {

    private static SeedBackgroundFile file;
    private static String gearSql;
    private static String weaponSql;

    @BeforeAll
    static void load() throws IOException {
        ObjectMapper mapper = new ObjectMapper()
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);
        try (InputStream in = SrdBackgroundSeedFileTest.class.getResourceAsStream("/seed/srd-backgrounds.json")) {
            assertThat(in).as("seed/srd-backgrounds.json must exist on the classpath").isNotNull();
            file = mapper.readValue(in, SeedBackgroundFile.class);
        }
        try (InputStream in = SrdBackgroundSeedFileTest.class
                .getResourceAsStream("/db/migration/V9__seed_adventuring_gear.sql")) {
            assertThat(in).isNotNull();
            gearSql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (InputStream in = SrdBackgroundSeedFileTest.class
                .getResourceAsStream("/db/migration/V8__seed_mundane_weapons_and_armor.sql")) {
            assertThat(in).isNotNull();
            weaponSql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    // A catalogue name as the migrations' SQL literals spell it ("Thieves'' Tools").
    private static String sqlLiteral(String name) {
        return "'" + name.replace("'", "''") + "'";
    }

    private static Entry acolyte() {
        return file.entries().get(0);
    }

    @Test
    void onlyAcolyteIsSeeded() {
        assertThat(file.version()).isEqualTo(1);
        assertThat(file.entries()).extracting(Entry::sourceKey).containsExactly("acolyte");
        assertThat(acolyte().name()).isEqualTo("Acolyte");
        assertThat(acolyte().srd()).isTrue();
        assertThat(acolyte().description()).startsWith("You have spent your life in the service of a temple");
        // The snapshot lost this dash; the build's correction restores it.
        assertThat(acolyte().description()).contains("You are not necessarily a cleric—performing sacred rites "
                + "is not the same thing as channeling divine power.");
    }

    @Test
    void acolyteMatchesTheSrd() {
        Entry e = acolyte();
        assertThat(e.gold()).isEqualTo(15);

        assertThat(e.parts()).extracting(Part::name)
                .containsExactly("Skill Proficiencies", "Languages", "Shelter of the Faithful");

        Part skills = e.parts().get(0);
        assertThat(skills.kind()).isEqualTo(FeatureKind.GRANTED);
        assertThat(skills.selection()).isNull();
        assertThat(skills.passives()).singleElement().satisfies((SeedPassive p) ->
                assertThat(p.proficiencies()).extracting(g -> g.category() + " " + g.skill() + " " + g.level())
                        .containsExactlyInAnyOrder("SKILL Insight FULL", "SKILL Religion FULL"));
        assertThat(skills.passives().get(0).proficiencies()).allSatisfy(g -> {
            assertThat(g.category()).isEqualTo(ProficiencyCategory.SKILL);
            assertThat(g.level()).isEqualTo(ProficencyLevel.FULL);
        });

        Part languages = e.parts().get(1);
        assertThat(languages.kind()).isEqualTo(FeatureKind.CHOICE);
        assertThat(languages.selection().type()).isEqualTo(SelectionType.PROFICIENCY);
        assertThat(languages.selection().proficiencyCategory()).isEqualTo(ProficiencyCategory.LANGUAGE);
        assertThat(languages.selection().picks()).isEqualTo(2);
        assertThat(languages.selection().allowedValues()).isEmpty();
        assertThat(languages.passives()).isEmpty();

        Part shelter = e.parts().get(2);
        assertThat(shelter.kind()).isEqualTo(FeatureKind.GRANTED);
        assertThat(shelter.description()).startsWith("As an acolyte, you command the respect of those who share "
                + "your faith").contains("free healing and care at a temple");

        assertThat(e.equipment()).extracting(q -> q.quantity() + " " + q.items() + " " + q.label()).containsExactly(
                "1 [Holy Symbol] null",
                "1 [Prayer Book, Prayer Wheel] a prayer book or prayer wheel",
                "5 [Incense] null",
                "1 [Vestments] null",
                "1 [Clothes, Common] null",
                "1 [Pouch] null");
    }

    // The book gives these four no price or weight.
    @Test
    void gearItemsAreOnlyTheMissingOnes() {
        assertThat(file.gearItems()).extracting(GearItem::name)
                .containsExactly("Prayer Book", "Prayer Wheel", "Incense", "Vestments");
        for (GearItem g : file.gearItems()) {
            assertThat(gearSql).as("%s must not already be in V9", g.name()).doesNotContain(sqlLiteral(g.name()));
            assertThat(weaponSql).as("%s must not already be in V8", g.name()).doesNotContain(sqlLiteral(g.name()));
            assertThat(g.weight()).as(g.name()).isNull();
            assertThat(g.value()).as(g.name()).isNull();
        }
    }

    // Every equipment name is a gear item of this file, in V9 (gear, tools)
    // or in V8 (weapons, e.g. a belaying pin as a Club).
    @Test
    void equipmentNamesAreKnownItems() {
        Set<String> gear = new HashSet<>();
        file.gearItems().forEach(g -> gear.add(g.name()));
        for (Entry e : file.entries()) {
            for (Equipment q : e.equipment()) {
                assertThat(q.quantity()).isGreaterThanOrEqualTo(1);
                assertThat(q.items()).isNotEmpty();
                if (q.items().size() > 1) assertThat(q.label()).isNotBlank();
                for (String item : q.items()) {
                    assertThat(gear.contains(item) || gearSql.contains(sqlLiteral(item))
                            || weaponSql.contains(sqlLiteral(item)))
                            .as("%s names '%s', which is neither a gear item nor in V9/V8", e.sourceKey(), item).isTrue();
                }
            }
        }
    }

    @Test
    void sourceKeysAndNamesAreUnique() {
        Set<String> keys = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (Entry e : file.entries()) {
            assertThat(e.name()).isNotBlank().hasSizeLessThanOrEqualTo(120);
            assertThat(e.description()).isNotBlank();
            assertThat(e.gold()).isGreaterThanOrEqualTo(0);
            assertThat(names.add(e.name().trim().toLowerCase(Locale.ROOT))).isTrue();
            assertThat(keys.add(e.sourceKey())).isTrue();
            for (Part p : e.parts()) {
                assertThat(p.sourceKey()).startsWith(e.sourceKey() + ".").hasSizeLessThanOrEqualTo(64);
                assertThat(keys.add(p.sourceKey())).as("duplicate %s", p.sourceKey()).isTrue();
                assertThat(p.name()).isNotBlank().hasSizeLessThanOrEqualTo(120);
                assertThat(p.description()).isNotBlank();
                if (p.kind() == FeatureKind.CHOICE) {
                    assertThat(p.selection()).isNotNull();
                    assertThat(p.selection().picks()).isGreaterThanOrEqualTo(1);
                    assertThat(p.passives()).isEmpty();
                    // A background's choice is Options or Proficiency (BackgroundService);
                    // the seed holds Proficiency only.
                    assertThat(p.selection().type()).as(p.sourceKey()).isEqualTo(SelectionType.PROFICIENCY);
                    SeedSelectionChecks.check(p.sourceKey(), p.selection().type(),
                            p.selection().proficiencyCategory(), p.selection().allowedValues(), List.of(), null,
                            null, false, List.of(p.selection().picks()), false);
                } else {
                    assertThat(p.kind()).isEqualTo(FeatureKind.GRANTED);
                    assertThat(p.selection()).isNull();
                }
                SeedProficiencyChecks.check(p.sourceKey(), p.passives().stream()
                        .flatMap(x -> x.proficiencies().stream()).toList(), false);
            }
        }
        List<String> gearNames = file.gearItems().stream().map(GearItem::name).toList();
        assertThat(gearNames).doesNotHaveDuplicates();
    }
}
