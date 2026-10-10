package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.startup.SeedFeatureParts.ScalingRow;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedAction;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedActionDamage;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedModification;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedPassive;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedSpellGrant;
import org.wolvitor.Classes.startup.SeedFeatureParts.Uses;
import org.wolvitor.Classes.startup.SeedSubclassFile.Entry;
import org.wolvitor.Classes.startup.SeedSubclassFile.PickCount;
import org.wolvitor.Classes.startup.SeedSubclassFile.SeedFeature;
import org.wolvitor.Classes.startup.SeedSubclassFile.SeedOption;
import org.wolvitor.Classes.startup.SeedSubclassFile.Selection;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellAccessType;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

// Validates musicsync-server/src/main/resources/seed/srd-subclasses.json (E5),
// built by curation/subclasses/build-seed.mjs. Plain JUnit + strict Jackson,
// like the other seed-file tests. Re-checks what the subclass API would
// enforce but a direct-write seeder bypasses: parents are global classes,
// feature levels never below the Subclass Selection level (subclasses D6),
// pick counts, uses, actions, passives; plus the third casters' progression
// and budget rows (seeding spec D5) and that every granted spell is seeded.
class SrdSubclassSeedFileTest {

    // SubclassSelectionSeeder's levels (subclasses spec D14).
    private static final Map<String, Integer> SELECTION_LEVEL = Map.ofEntries(
            Map.entry("cleric", 1), Map.entry("sorcerer", 1), Map.entry("warlock", 1), Map.entry("druid", 2),
            Map.entry("wizard", 2), Map.entry("barbarian", 3), Map.entry("bard", 3), Map.entry("fighter", 3),
            Map.entry("monk", 3), Map.entry("paladin", 3), Map.entry("ranger", 3), Map.entry("rogue", 3),
            Map.entry("artificer", 3));

    private static SeedSubclassFile file;

    @BeforeAll
    static void load() throws IOException {
        ObjectMapper mapper = new ObjectMapper()
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);
        try (InputStream in = SrdSubclassSeedFileTest.class.getResourceAsStream("/seed/srd-subclasses.json")) {
            assertThat(in).as("seed/srd-subclasses.json must exist on the classpath").isNotNull();
            file = mapper.readValue(in, SeedSubclassFile.class);
        }
    }

    private static Stream<SeedFeature> features() {
        return file.entries().stream().flatMap(e -> e.features().stream());
    }

    @Test
    void versionIsAtLeastOne() {
        assertThat(file.version()).isGreaterThanOrEqualTo(1);
    }

    // Character creation B3b: the build that added the spell list class of the
    // two third casters (B3a was version 5).
    @Test
    void fileVersionIs6() {
        assertThat(file.version()).isEqualTo(6);
    }

    // Character creation B3b: the third casters cast from the wizard list.
    @Test
    void eldritchKnightNamesTheWizardList() {
        for (String key : List.of("eldritch-knight", "arcane-trickster")) {
            Entry e = file.entries().stream().filter(x -> key.equals(x.sourceKey())).findFirst().orElseThrow();
            assertThat(e.spellListClass()).as(key).isEqualTo("wizard");
        }
    }

    // Character creation B3b: a subclass names a spell list only if it casts,
    // and the list is a seeded global class.
    @Test
    void onlyCastingSubclassesNameAList() {
        Set<String> classKeys = SELECTION_LEVEL.keySet();
        for (Entry e : file.entries()) {
            if (e.spellListClass() == null) continue;
            assertThat(e.casterProgression()).as(e.sourceKey()).isNotNull().isNotEqualTo(CasterProgression.NONE);
            assertThat(classKeys).as(e.sourceKey()).contains(e.spellListClass());
        }
        assertThat(file.entries().stream().filter(e -> e.spellListClass() != null)).hasSize(2);
    }

    // Character creation B3a, on every Selection.
    @Test
    void selectionsFollowTheSpellChoiceRules() {
        features().filter(f -> f.selection() != null).forEach(f -> {
            Selection s = f.selection();
            SeedSelectionChecks.checkSpellChoice(f.sourceKey(), s.type(), s.ritualOnly(), s.attackRollOnly(),
                    s.spellAccess(), s.spellUses(), s.spellRegainAt());
            if (s.type() != SelectionType.SPELLS) assertThat(s.spellClass()).as(f.sourceKey()).isNull();
        });
    }

    // Character creation B3a, pinned from the plan's table: both subclass
    // spell choices are a druid cantrip, always available (the build stores
    // ALWAYS as null).
    @Test
    void spellChoiceSettingsMatchThePlan() {
        List<SeedFeature> spellChoices = features()
                .filter(f -> f.selection() != null && f.selection().type() == SelectionType.SPELLS).toList();
        assertThat(spellChoices).extracting(SeedFeature::sourceKey).containsExactlyInAnyOrder(
                "nature-domain.acolyte-of-nature-cantrip", "circle-of-the-land.bonus-cantrip");
        for (SeedFeature f : spellChoices) {
            Selection s = f.selection();
            assertThat(s.spellLevel()).as(f.sourceKey()).isZero();
            assertThat(s.spellClass()).as(f.sourceKey()).isEqualTo("druid");
            assertThat(s.ritualOnly()).as(f.sourceKey()).isFalse();
            assertThat(s.attackRollOnly()).as(f.sourceKey()).isFalse();
            assertThat(s.spellAccess()).as(f.sourceKey()).isNull();
            assertThat(s.spellUses()).as(f.sourceKey()).isNull();
            assertThat(s.spellRegainAt()).as(f.sourceKey()).isNull();
            SeedSelectionChecks.assertNoStaleSpellChoiceNote(f.sourceKey(), f.curationNote());
            assertThat(f.curationNote()).as(f.sourceKey()).doesNotContain("class-filtered", "no class filter");
        }
    }

    // Character creation B2, on every Selection.
    @Test
    void selectionsFollowTheProficiencyChoiceRules() {
        features().filter(f -> f.selection() != null).forEach(f -> {
            Selection s = f.selection();
            SeedSelectionChecks.check(f.sourceKey(), s.type(), s.proficiencyCategory(), s.allowedValues(),
                    s.allowedSkills(), s.proficiencyLevel(), s.classScope(), s.requiresProficiency(),
                    s.pickCounts().stream().map(PickCount::picks).toList(), false);
        });
    }

    private static Selection selection(String key) {
        return features().filter(f -> key.equals(f.sourceKey())).findFirst()
                .orElseThrow(() -> new AssertionError("no feature " + key)).selection();
    }

    // Character creation B1, pinned from the plan.
    @Test
    void subclassAllowedLists() {
        assertThat(selection("nature-domain.acolyte-of-nature-skill").allowedSkills())
                .containsExactly("Animal Handling", "Nature", "Survival");
        assertThat(selection("nature-domain.acolyte-of-nature-skill").proficiencyLevel()).isNull();

        Selection studentOfWar = selection("battle-master.student-of-war");
        assertThat(studentOfWar.proficiencyCategory()).isEqualTo(ProficiencyCategory.TOOL);
        assertThat(studentOfWar.allowedValues()).containsExactly("ALCHEMISTS_SUPPLIES", "BREWERS_SUPPLIES",
                "CALLIGRAPHERS_SUPPLIES", "CARPENTERS_TOOLS", "CARTOGRAPHERS_TOOLS", "COBBLERS_TOOLS", "COOKS_UTENSILS",
                "GLASSBLOWERS_TOOLS", "JEWELERS_TOOLS", "LEATHERWORKERS_TOOLS", "MASONS_TOOLS", "PAINTERS_SUPPLIES",
                "POTTERS_TOOLS", "SMITHS_TOOLS", "TINKERS_TOOLS", "WEAVERS_TOOLS", "WOODCARVERS_TOOLS");

        // Blessings of Knowledge grants its two skills WITH expertise, so it
        // does not require an existing proficiency.
        Selection blessings = selection("knowledge-domain.blessings-of-knowledge-skills");
        assertThat(blessings.proficiencyLevel()).isEqualTo(ProficencyLevel.EXPERTISE);
        assertThat(blessings.requiresProficiency()).isFalse();
        assertThat(blessings.allowedSkills()).containsExactly("Arcana", "History", "Nature", "Religion");
        assertThat(blessings.pickCounts()).containsExactly(new PickCount(1, 2));

        for (String key : List.of("college-of-lore.bonus-proficiencies",
                "knowledge-domain.blessings-of-knowledge-languages")) {
            assertThat(selection(key).type()).as(key).isEqualTo(SelectionType.PROFICIENCY);
            assertThat(selection(key).allowedValues()).as(key).isEmpty();
            assertThat(selection(key).allowedSkills()).as(key).isEmpty();
            assertThat(selection(key).proficiencyLevel()).as(key).isNull();
        }
    }

    // Seeding spec inventory: 40 PHB + 4 Artificer subclasses, 12 of them SRD.
    @Test
    void hasTheFortyFourSubclasses() {
        assertThat(file.entries()).hasSize(44);
        assertThat(file.entries().stream().filter(Entry::srd)).hasSize(12);
        for (Entry e : file.entries()) {
            assertThat(SELECTION_LEVEL).as("%s: parent is a global class", e.sourceKey()).containsKey(e.parentClass());
            assertThat(e.name()).as(e.sourceKey()).isNotBlank().hasSizeLessThanOrEqualTo(120);
            assertThat(e.features()).as(e.sourceKey()).isNotEmpty();
        }
        // Derived-sheet-values A9: only the two third casters carry a
        // spellcasting ability, and it is INT.
        assertThat(file.entries().stream().filter(e -> e.spellcastingAbility() != null))
                .extracting(Entry::sourceKey).containsExactlyInAnyOrder("eldritch-knight", "arcane-trickster");
        assertThat(file.entries().stream().filter(e -> e.spellcastingAbility() != null))
                .allSatisfy(e -> assertThat(e.spellcastingAbility()).isEqualTo(Ability.INT));
        // Subclasses D10: names unique within a class's set.
        Set<String> seen = new HashSet<>();
        for (Entry e : file.entries()) {
            assertThat(seen.add(e.parentClass() + "|" + e.name().trim().toLowerCase(Locale.ROOT)))
                    .as("duplicate name %s", e.name()).isTrue();
        }
    }

    @Test
    void sourceKeysAreUniqueAndFitTheColumn() {
        List<String> keys = new ArrayList<>();
        file.entries().forEach(e -> {
            keys.add(e.sourceKey());
            e.features().forEach(f -> {
                keys.add(f.sourceKey());
                f.options().forEach(o -> keys.add(o.sourceKey()));
            });
        });
        Set<String> seen = new HashSet<>();
        for (String key : keys) {
            assertThat(key).isNotBlank().hasSizeLessThanOrEqualTo(64);
            assertThat(seen.add(key.toLowerCase(Locale.ROOT))).as("duplicate source key %s", key).isTrue();
        }
    }

    // Subclasses D6: a subclass feature can't come before its class picks the subclass.
    @Test
    void featureLevelsStartAtTheSubclassSelectionLevel() {
        for (Entry e : file.entries()) {
            int minimum = SELECTION_LEVEL.get(e.parentClass());
            for (SeedFeature f : e.features()) {
                assertThat(f.level()).as(f.sourceKey()).isBetween(minimum, 20);
            }
        }
    }

    // Seeding spec D5: the third casters, and only they, carry a progression
    // and a budget row for every class level from 3 to 20.
    @Test
    void onlyTheThirdCastersCarrySpellcastingData() {
        for (Entry e : file.entries()) {
            boolean third = e.sourceKey().equals("eldritch-knight") || e.sourceKey().equals("arcane-trickster");
            if (third) {
                assertThat(e.casterProgression()).as(e.sourceKey()).isEqualTo(CasterProgression.THIRD);
                assertThat(e.budgets()).as(e.sourceKey()).extracting(SeedSubclassFile.Budget::level)
                        .containsExactlyElementsOf(java.util.stream.IntStream.rangeClosed(3, 20).boxed().toList());
                e.budgets().forEach(b -> {
                    assertThat(b.cantripsKnown()).isNotNull().isPositive();
                    assertThat(b.spellsKnown()).isNotNull().isPositive();
                });
            } else {
                assertThat(e.casterProgression()).as(e.sourceKey()).isNull();
                assertThat(e.budgets()).as(e.sourceKey()).isEmpty();
            }
        }
    }

    @Test
    void featuresFollowTheFeatureTreeRules() {
        features().forEach(f -> {
            String w = f.sourceKey();
            assertThat(f.name()).as(w).isNotBlank().hasSizeLessThanOrEqualTo(120);
            assertThat(f.description()).as(w).isNotBlank();
            assertThat(f.kind()).as(w).isIn(FeatureKind.GRANTED, FeatureKind.CHOICE);
            if (f.kind() == FeatureKind.CHOICE) {
                assertThat(f.uses()).as(w).isNull();
                assertThat(f.actions()).as(w).isEmpty();
                assertThat(f.passives()).as(w).isEmpty();
                Selection s = f.selection();
                assertThat(s).as(w).isNotNull();
                List<PickCount> rows = s.pickCounts();
                assertThat(rows).as(w).isNotEmpty();
                assertThat(rows.get(0).level()).as("%s: first pick-count row at the feature's level", w).isEqualTo(f.level());
                for (int i = 1; i < rows.size(); i++) {
                    assertThat(rows.get(i).level()).as(w).isGreaterThan(rows.get(i - 1).level());
                    assertThat(rows.get(i).picks()).as(w).isGreaterThanOrEqualTo(rows.get(i - 1).picks());
                }
                assertThat(s.proficiencyCategory() != null).as(w).isEqualTo(s.type() == SelectionType.PROFICIENCY);
                if (s.type() == SelectionType.OPTIONS) {
                    assertThat(f.options()).as(w).isNotEmpty();
                    for (SeedOption o : f.options()) {
                        assertThat(o.sourceKey()).as(w).startsWith(w + ".");
                        assertThat(o.description()).as(o.sourceKey()).isNotBlank();
                        checkUses(o.sourceKey(), o.uses());
                        checkActions(o.sourceKey(), o.actions(), o.uses() != null);
                        checkPassives(o.sourceKey(), o.passives());
                    }
                } else {
                    assertThat(f.options()).as(w).isEmpty();
                }
            } else {
                assertThat(f.selection()).as(w).isNull();
                assertThat(f.options()).as(w).isEmpty();
                checkUses(w, f.uses());
                checkActions(w, f.actions(), f.uses() != null);
                checkPassives(w, f.passives());
            }
        });
    }

    // Spec D15: spells resolve by name against the global spells at seed time.
    @Test
    void everyGrantedSpellIsInTheSpellSeed() throws IOException {
        Set<String> spellNames;
        try (InputStream in = SrdSubclassSeedFileTest.class.getResourceAsStream("/seed/srd-spells.json")) {
            spellNames = new ObjectMapper().readTree(in).get("spells").findValuesAsText("name").stream()
                    .map(n -> n.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        }
        features().flatMap(f -> Stream.concat(f.passives().stream(), f.options().stream().flatMap(o -> o.passives().stream())))
                .flatMap(p -> p.spells().stream())
                .forEach(s -> assertThat(spellNames).as("spell '%s'", s.spellName())
                        .contains(s.spellName().toLowerCase(Locale.ROOT)));
    }

    private static void checkUses(String w, Uses u) {
        if (u == null) return;
        assertThat(u.regainAt()).as(w).isNotNull();
        switch (u.source()) {
            case FLAT -> assertThat(u.flat()).as(w).isNotNull().isGreaterThanOrEqualTo(1);
            case ABILITY_MODIFIER -> assertThat(u.ability()).as(w).isNotNull();
            case PER_LEVEL -> assertThat(u.perLevelMultiplier()).as(w).isNotNull().isGreaterThanOrEqualTo(1);
        }
        int previous = 0;
        for (SeedFeatureParts.UseRow r : u.rows()) {
            assertThat(r.level()).as(w).isBetween(1, 20).isGreaterThan(previous);
            if (r.maxUses() != null) assertThat(r.maxUses()).as(w).isGreaterThanOrEqualTo(1);
            previous = r.level();
        }
    }

    private static void checkActions(String w, List<SeedAction> actions, boolean hasUses) {
        for (SeedAction a : actions) {
            String aw = w + " / " + a.name();
            assertThat(a.name()).as(aw).isNotBlank().hasSizeLessThanOrEqualTo(120);
            assertThat(a.description()).as(aw).isNotBlank();
            assertThat(a.actionType()).as(aw).isNotNull();
            assertThat(a.useCost()).as(aw).isGreaterThanOrEqualTo(1);
            if (a.useCost() > 1) assertThat(hasUses).as("%s: useCost > 1 needs uses", aw).isTrue();
            if (a.attack()) {
                assertThat(a.mainAbility()).as(aw).isNotNull();
                assertThat(a.range()).as(aw).isNotNull().isGreaterThanOrEqualTo(0);
                assertThat(a.durationAmount()).as(aw).isNotNull().isGreaterThanOrEqualTo(1);
                assertThat(a.durationUnit()).as(aw).isNotNull();
                assertThat(a.damages()).as(aw).hasSizeLessThanOrEqualTo(2);
                for (SeedActionDamage d : a.damages()) {
                    assertThat(d.die()).as(aw).isNotNull();
                    assertThat(d.damageType()).as(aw).isNotNull();
                    assertThat(d.amount()).as(aw).isGreaterThanOrEqualTo(0);
                    int previous = 1;
                    for (ScalingRow r : d.scalingRows()) {
                        assertThat(r.level()).as(aw).isBetween(2, 20).isGreaterThan(previous);
                        assertThat(r.amount() != null || r.die() != null || r.flatDamage() != null)
                                .as("%s: a scaling row sets something", aw).isTrue();
                        previous = r.level();
                    }
                }
            } else {
                assertThat(a.damages()).as(aw).isEmpty();
                assertThat(a.mainAbility()).as(aw).isNull();
                assertThat(a.range()).as(aw).isNull();
                assertThat(a.durationAmount()).as(aw).isNull();
            }
        }
    }

    private static void checkPassives(String w, List<SeedPassive> passives) {
        for (SeedPassive p : passives) {
            String pw = w + " / " + p.name();
            assertThat(p.name()).as(pw).isNotBlank();
            assertThat(p.description()).as(pw).isNotBlank();
            SeedProficiencyChecks.check(pw, p.proficiencies(), false);
            for (SeedModification m : p.modifications()) {
                long targets = Stream.of(m.adjustableValue(), m.skill(), m.savingThrowAbility(), m.speedType(), m.senseType())
                        .filter(Objects::nonNull).count();
                assertThat(targets).as("%s: exactly one modification target", pw).isEqualTo(1);
                Object target = switch (m.targetType()) {
                    case ADJUSTABLE_VALUE -> m.adjustableValue();
                    case SKILL -> m.skill();
                    case SAVING_THROW -> m.savingThrowAbility();
                    case SPEED -> m.speedType();
                    case SENSE -> m.senseType();
                };
                assertThat(target).as("%s: target matches targetType", pw).isNotNull();
                assertThat(m.type()).as(pw).isNotNull();
                assertThat(m.label()).as(pw).isNotBlank();
                switch (m.valueSource()) {
                    case FLAT -> assertThat(m.flatValue()).as(pw).isNotNull();
                    case ABILITY_MODIFIER -> assertThat(m.sourceAbility()).as(pw).isNotNull();
                    default -> {
                        assertThat(m.flatValue()).as(pw).isNull();
                        assertThat(m.sourceAbility()).as(pw).isNull();
                    }
                }
            }
            p.conditions().forEach(c -> {
                assertThat(c.condition()).as(pw).isNotNull();
                assertThat(c.mode()).as(pw).isNotNull();
            });
            for (SeedSpellGrant s : p.spells()) {
                assertThat(s.spellName()).as(pw).isNotBlank();
                if (s.accessType() == SpellAccessType.LIMITED) {
                    assertThat(s.maxUses()).as(pw).isNotNull().isGreaterThanOrEqualTo(1);
                    assertThat(s.regainAt()).as(pw).isNotNull();
                } else {
                    assertThat(s.maxUses()).as(pw).isNull();
                    assertThat(s.regainAt()).as(pw).isNull();
                }
            }
        }
    }
}
