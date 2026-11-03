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
// feat seed-file test. Version 2: Acolyte (SRD) and the 12 authored PHB 2014
// backgrounds the owner approved (curation/backgrounds/review-phb-12.md).
class SrdBackgroundSeedFileTest {

    private static final List<String> GAMING_SETS =
            List.of("DICE_SET", "DRAGONCHESS_SET", "PLAYING_CARD_SET", "THREE_DRAGON_ANTE_SET");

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

    private static Entry entry(String sourceKey) {
        return file.entries().stream().filter(e -> e.sourceKey().equals(sourceKey)).findFirst().orElseThrow();
    }

    private static Part part(Entry e, String name) {
        return e.parts().stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow();
    }

    // The fixed tools of a background's "Tool Proficiencies" part.
    private static List<String> grantedTools(Entry e) {
        return part(e, "Tool Proficiencies").passives().stream().flatMap(p -> p.proficiencies().stream())
                .peek(g -> assertThat(g.category()).isEqualTo(ProficiencyCategory.TOOL))
                .map(g -> g.value()).toList();
    }

    private static List<String> equipmentItems(Entry e) {
        return e.equipment().stream().flatMap(q -> q.items().stream()).toList();
    }

    @Test
    void acolyteAndTheTwelvePhbBackgroundsAreSeeded() {
        assertThat(file.version()).isEqualTo(2);
        assertThat(file.entries()).extracting(Entry::sourceKey).containsExactly("acolyte", "charlatan", "criminal",
                "entertainer", "folk-hero", "guild-artisan", "hermit", "noble", "outlander", "sage", "sailor",
                "soldier", "urchin");
        assertThat(file.entries().subList(1, 13)).allSatisfy(e -> assertThat(e.srd()).as(e.sourceKey()).isFalse());
        assertThat(acolyte().name()).isEqualTo("Acolyte");
        assertThat(acolyte().srd()).isTrue();
        assertThat(acolyte().description()).startsWith("You have spent your life in the service of a temple");
        // The snapshot lost this dash; the build's correction restores it.
        assertThat(acolyte().description()).contains("You are not necessarily a cleric—performing sacred rites "
                + "is not the same thing as channeling divine power.");
        // J17: American spelling since version 2.
        assertThat(acolyte().curationNote()).contains("normalized", "not modeled").doesNotContain("normalised", "modelled");
    }

    // J1: the book's vehicle proficiencies are granted.
    @Test
    void vehiclesAreGranted() {
        assertThat(grantedTools(entry("folk-hero"))).containsExactly("VEHICLES_LAND");
        assertThat(grantedTools(entry("soldier"))).containsExactly("VEHICLES_LAND");
        assertThat(grantedTools(entry("sailor"))).containsExactly("NAVIGATORS_TOOLS", "VEHICLES_WATER");
        assertThat(file.entries()).allSatisfy(e -> assertThat(e.curationNote()).as(e.sourceKey())
                .doesNotContainIgnoringCase("vehicles"));
    }

    // J2: every gaming-set choice offers all four sets.
    @Test
    void gamingSetChoicesOfferAllFourSets() {
        for (String key : List.of("criminal", "noble", "soldier")) {
            Part choice = part(entry(key), "Gaming Set");
            assertThat(choice.kind()).as(key).isEqualTo(FeatureKind.CHOICE);
            assertThat(choice.selection().proficiencyCategory()).as(key).isEqualTo(ProficiencyCategory.TOOL);
            assertThat(choice.selection().picks()).as(key).isEqualTo(1);
            assertThat(choice.selection().allowedValues()).as(key).containsExactlyElementsOf(GAMING_SETS);
            assertThat(choice.curationNote()).as(key).isNull();
        }
    }

    @Test
    void pinnedBackgrounds() {
        Entry hermit = entry("hermit");
        assertThat(hermit.gold()).isEqualTo(5);
        assertThat(equipmentItems(hermit)).doesNotContain("Pouch")
                .containsExactly("Case, Map or Scroll", "Blanket", "Clothes, Common", "Herbalism Kit");
        assertThat(grantedTools(hermit)).containsExactly("HERBALISM_KIT");

        Entry noble = entry("noble");
        assertThat(noble.gold()).isEqualTo(25);
        assertThat(equipmentItems(noble)).containsExactly("Clothes, Fine", "Signet Ring", "Scroll of Pedigree", "Pouch");

        Entry soldier = entry("soldier");
        assertThat(soldier.gold()).isEqualTo(10);
        assertThat(soldier.parts()).extracting(Part::name).containsExactly("Skill Proficiencies",
                "Tool Proficiencies", "Gaming Set", "Military Rank");
        assertThat(soldier.equipment()).extracting(q -> q.items().toString())
                .contains("[Dice Set, Playing Card Set]");

        Entry sage = entry("sage");
        assertThat(sage.parts()).extracting(Part::name).containsExactly("Skill Proficiencies", "Languages", "Researcher");
        assertThat(part(sage, "Languages").selection().picks()).isEqualTo(2);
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

    // The book gives these no price or weight.
    @Test
    void gearItemsAreOnlyTheMissingOnes() {
        assertThat(file.gearItems()).extracting(GearItem::name).containsExactly(
                "Prayer Book", "Prayer Wheel", "Incense", "Vestments", "Bottles of Colored Liquid (10)",
                "Dice Set, Weighted", "Playing Card Set, Marked", "Favor of an Admirer", "Letter of Introduction",
                "Scroll of Pedigree", "Trophy", "Small Knife", "Letter from a Dead Colleague", "Lucky Charm",
                "Insignia of Rank", "City Map", "Pet Mouse", "Token from Parents");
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
