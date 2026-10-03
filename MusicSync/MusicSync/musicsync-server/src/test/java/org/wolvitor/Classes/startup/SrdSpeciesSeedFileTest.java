package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.startup.SeedSpeciesFile.Entry;
import org.wolvitor.Classes.startup.SeedSpeciesFile.PickCount;
import org.wolvitor.Classes.startup.SeedFeatureParts.ScalingRow;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedAction;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedActionDamage;
import org.wolvitor.Classes.startup.SeedSpeciesFile.SeedFeature;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedModification;
import org.wolvitor.Classes.startup.SeedSpeciesFile.SeedOption;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedPassive;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedSpellGrant;
import org.wolvitor.Classes.startup.SeedSpeciesFile.Selection;
import org.wolvitor.Classes.startup.SeedFeatureParts.Uses;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

// Validates musicsync-server/src/main/resources/seed/srd-species.json (E3),
// built by curation/species/build-seed.mjs. Plain JUnit + Jackson, no Spring
// context, like SrdSpellSeedFileTest. Strict deserialization proves every
// enum parses and no primitive is missing. The rest re-checks what the
// service layer would enforce through the API (FeatureTreeOperations,
// ActionPassiveRules, SpeciesService), since the seeder writes entities
// directly and bypasses those rules.
class SrdSpeciesSeedFileTest {

    private static SeedSpeciesFile file;

    @BeforeAll
    static void load() throws IOException {
        ObjectMapper mapper = new ObjectMapper()
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);
        try (InputStream in = SrdSpeciesSeedFileTest.class.getResourceAsStream("/seed/srd-species.json")) {
            assertThat(in).as("seed/srd-species.json must exist on the classpath").isNotNull();
            file = mapper.readValue(in, SeedSpeciesFile.class);
        }
    }

    private static List<Entry> parents() {
        Set<String> parentKeys = file.entries().stream().map(Entry::parentSourceKey)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        return file.entries().stream().filter(e -> parentKeys.contains(e.sourceKey())).toList();
    }

    private static List<Entry> leaves() {
        List<Entry> parents = parents();
        return file.entries().stream().filter(e -> !parents.contains(e)).toList();
    }

    private static Stream<SeedFeature> features() {
        return file.entries().stream().flatMap(e -> e.features().stream());
    }

    @Test
    void versionIsAtLeastOne() {
        assertThat(file.version()).isGreaterThanOrEqualTo(1);
    }

    // Character creation B3a: the build that added the spell choice settings
    // and the spell class of the High Elf's cantrip.
    @Test
    void fileVersionIs6() {
        assertThat(file.version()).isEqualTo(6);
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

    // Character creation B3a, pinned from the plan's table: the one species
    // spell choice is a wizard cantrip, always available (the build stores
    // ALWAYS as null).
    @Test
    void spellChoiceSettingsMatchThePlan() {
        assertThat(features().filter(f -> f.selection() != null && f.selection().type() == SelectionType.SPELLS))
                .extracting(SeedFeature::sourceKey).containsExactly("high-elf.cantrip");
        SeedFeature f = feature("high-elf.cantrip");
        Selection s = f.selection();
        assertThat(s.spellLevel()).isZero();
        assertThat(s.spellClass()).isEqualTo("wizard");
        assertThat(s.ritualOnly()).isFalse();
        assertThat(s.attackRollOnly()).isFalse();
        assertThat(s.spellAccess()).isNull();
        assertThat(s.spellUses()).isNull();
        assertThat(s.spellRegainAt()).isNull();
        SeedSelectionChecks.assertNoStaleSpellChoiceNote(f.sourceKey(), f.curationNote());
    }

    private static final Set<AdjustableValue> SCORE_SLOTS = Set.of(AdjustableValue.STRENGTH, AdjustableValue.DEXTERITY,
            AdjustableValue.CONSTITUTION, AdjustableValue.INTELLIGENCE, AdjustableValue.WISDOM, AdjustableValue.CHARISMA);

    // Character creation B2a, pinned from the plan's table (2014 PHB): slot
    // and flat value, in file order.
    private static final Map<String, List<String>> FIXED_INCREASES = Map.ofEntries(
            Map.entry("dragonborn", List.of("STRENGTH 2", "CHARISMA 1")),
            Map.entry("half-elf", List.of("CHARISMA 2")),
            Map.entry("half-orc", List.of("STRENGTH 2", "CONSTITUTION 1")),
            Map.entry("high-elf", List.of("DEXTERITY 2", "INTELLIGENCE 1")),
            Map.entry("hill-dwarf", List.of("CONSTITUTION 2", "WISDOM 1")),
            Map.entry("human", List.of("STRENGTH 1", "DEXTERITY 1", "CONSTITUTION 1", "INTELLIGENCE 1", "WISDOM 1",
                    "CHARISMA 1")),
            Map.entry("lightfoot", List.of("DEXTERITY 2", "CHARISMA 1")),
            Map.entry("rock-gnome", List.of("INTELLIGENCE 2", "CONSTITUTION 1")),
            Map.entry("tiefling", List.of("CHARISMA 2", "INTELLIGENCE 1")),
            Map.entry("mountain-dwarf", List.of("CONSTITUTION 2", "STRENGTH 2")),
            Map.entry("wood-elf", List.of("DEXTERITY 2", "WISDOM 1")),
            Map.entry("drow", List.of("DEXTERITY 2", "CHARISMA 1")),
            Map.entry("stout-halfling", List.of("DEXTERITY 2", "CONSTITUTION 1")),
            Map.entry("forest-gnome", List.of("INTELLIGENCE 2", "DEXTERITY 1")));

    private static SeedFeature feature(String key) {
        return features().filter(f -> key.equals(f.sourceKey())).findFirst()
                .orElseThrow(() -> new AssertionError("no feature " + key));
    }

    @Test
    void fixedIncreasesMatchThePhb() {
        FIXED_INCREASES.forEach((species, expected) -> {
            String key = species + ".ability-score-increase";
            SeedFeature f = feature(key);
            assertThat(f.kind()).as(key).isEqualTo(FeatureKind.GRANTED);
            List<SeedModification> modifications = f.passives().stream().flatMap(p -> p.modifications().stream()).toList();
            assertThat(modifications).as(key).allSatisfy(m -> {
                assertThat(m.targetType()).as(key).isEqualTo(ModificationTargetType.ADJUSTABLE_VALUE);
                assertThat(m.type()).as(key).isEqualTo(ModificationType.BONUS);
                assertThat(m.valueSource()).as(key).isEqualTo(ValueSource.FLAT);
                assertThat(m.label()).as(key).isEqualTo("Ability Score Increase");
            });
            assertThat(modifications.stream().map(m -> m.adjustableValue() + " " + m.flatValue())).as(key)
                    .containsExactlyElementsOf(expected);
        });
    }

    // The two free +1 of the Half-Elf: any two different scores but Charisma.
    @Test
    void halfElfHasTheChoice() {
        SeedFeature f = feature("half-elf.ability-score-choice");
        assertThat(f.kind()).isEqualTo(FeatureKind.CHOICE);
        assertThat(f.level()).isEqualTo(1);
        Selection s = f.selection();
        assertThat(s.type()).isEqualTo(SelectionType.ABILITY);
        assertThat(s.abilityPurpose()).isEqualTo(AbilityPurpose.SCORE_INCREASE);
        assertThat(s.abilities()).containsExactly(Ability.STR, Ability.DEX, Ability.CON, Ability.INT, Ability.WIS);
        assertThat(s.allowRepeat()).isFalse();
        assertThat(s.pickCounts()).containsExactly(new PickCount(1, 2));
        assertThat(s.allowedValues()).isEmpty();
        assertThat(s.allowedSkills()).isEmpty();
        assertThat(s.proficiencyLevel()).isNull();
        assertThat(s.classScope()).isNull();
        assertThat(s.requiresProficiency()).isFalse();
    }

    @Test
    void variantHumanChoiceIsUnchanged() {
        SeedFeature f = feature("variant-human.ability-score-increase");
        assertThat(f.kind()).isEqualTo(FeatureKind.CHOICE);
        Selection s = f.selection();
        assertThat(s.type()).isEqualTo(SelectionType.ABILITY);
        assertThat(s.abilityPurpose()).isEqualTo(AbilityPurpose.SCORE_INCREASE);
        assertThat(s.abilities()).containsExactly(Ability.values());
        assertThat(s.allowRepeat()).isFalse();
        assertThat(s.pickCounts()).containsExactly(new PickCount(1, 2));
        assertThat(f.passives()).isEmpty();
    }

    // Only the 14 fixed increases touch a score: nothing else may reach the
    // derived scores (and their cap of 20) by accident.
    @Test
    void noOtherScoreModifications() {
        Set<String> allowed = FIXED_INCREASES.keySet().stream().map(k -> k + ".ability-score-increase")
                .collect(Collectors.toSet());
        features().forEach(f -> {
            Stream<SeedPassive> passives = Stream.concat(f.passives().stream(),
                    f.options().stream().flatMap(o -> o.passives().stream()));
            boolean touchesAScore = passives.flatMap(p -> p.modifications().stream())
                    .anyMatch(m -> m.adjustableValue() != null && SCORE_SLOTS.contains(m.adjustableValue()));
            if (!allowed.contains(f.sourceKey())) assertThat(touchesAScore).as(f.sourceKey()).isFalse();
        });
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

    // Character creation B1, pinned from the plan: the dwarves choose among
    // three artisan's tools; every other species PROFICIENCY choice is open.
    @Test
    void speciesAllowedLists() {
        for (String key : List.of("hill-dwarf.tool-proficiency", "mountain-dwarf.tool-proficiency")) {
            assertThat(selection(key).proficiencyCategory()).as(key).isEqualTo(ProficiencyCategory.TOOL);
            assertThat(selection(key).allowedValues()).as(key)
                    .containsExactly("SMITHS_TOOLS", "BREWERS_SUPPLIES", "MASONS_TOOLS");
        }
        for (String key : List.of("half-elf.skill-versatility", "variant-human.skills", "half-elf.languages",
                "high-elf.extra-language", "human.languages", "variant-human.languages")) {
            assertThat(selection(key).type()).as(key).isEqualTo(SelectionType.PROFICIENCY);
            assertThat(selection(key).allowedValues()).as(key).isEmpty();
            assertThat(selection(key).allowedSkills()).as(key).isEmpty();
        }
        assertThat(features().filter(f -> f.selection() != null))
                .allSatisfy(f -> assertThat(f.selection().proficiencyLevel()).as(f.sourceKey()).isNull());
    }

    // Umbrella spec inventory: 4 parents + 15 leaves (9 SRD, 6 authored).
    @Test
    void hasFourParentsAndFifteenLeaves() {
        assertThat(parents()).extracting(Entry::sourceKey)
                .containsExactlyInAnyOrder("dwarf", "elf", "gnome", "halfling");
        assertThat(leaves()).hasSize(15);
        assertThat(leaves().stream().filter(e -> !e.srd())).extracting(Entry::sourceKey)
                .containsExactlyInAnyOrder("mountain-dwarf", "wood-elf", "drow", "stout-halfling",
                        "forest-gnome", "variant-human");
    }

    // Species spec D2/D3: two levels, parents own nothing, and every parent
    // appears before its subspecies (the seeder links parents first).
    @Test
    void speciesAreTwoLevelAndParentsOwnNothing() {
        Map<String, Entry> byKey = file.entries().stream().collect(Collectors.toMap(Entry::sourceKey, Function.identity()));
        List<String> order = file.entries().stream().map(Entry::sourceKey).toList();
        for (Entry e : file.entries()) {
            if (e.parentSourceKey() == null) continue;
            Entry parent = byKey.get(e.parentSourceKey());
            assertThat(parent).as("%s: parent %s exists", e.sourceKey(), e.parentSourceKey()).isNotNull();
            assertThat(parent.parentSourceKey()).as("%s: at most two levels", e.sourceKey()).isNull();
            assertThat(order.indexOf(parent.sourceKey())).as("%s: parent listed first", e.sourceKey())
                    .isLessThan(order.indexOf(e.sourceKey()));
        }
        for (Entry p : parents()) assertThat(p.features()).as("parent %s owns no features", p.sourceKey()).isEmpty();
    }

    @Test
    void speciesFieldsAreFilled() {
        for (Entry e : file.entries()) {
            assertThat(e.name()).as(e.sourceKey()).isNotBlank().hasSizeLessThanOrEqualTo(120);
            assertThat(e.creatureType()).as(e.sourceKey()).isNotNull();
            assertThat(e.sizes()).as(e.sourceKey()).isNotEmpty();
        }
    }

    // Species, feature and option keys share the partial unique indexes on
    // source_key (species_source_key_key, features_source_key_key), which are
    // global across every row: a clash would fail the seed at insert time.
    @Test
    void sourceKeysAreUniqueAndFitTheColumn() {
        List<String> keys = new ArrayList<>();
        file.entries().forEach(e -> keys.add(e.sourceKey()));
        features().forEach(f -> {
            keys.add(f.sourceKey());
            f.options().forEach(o -> keys.add(o.sourceKey()));
        });
        Set<String> seen = new HashSet<>();
        for (String key : keys) {
            assertThat(key).isNotBlank().hasSizeLessThanOrEqualTo(64);
            assertThat(seen.add(key.toLowerCase(Locale.ROOT))).as("duplicate source key %s", key).isTrue();
        }
    }

    @Test
    void featuresFollowTheFeatureTreeRules() {
        features().forEach(f -> {
            String w = f.sourceKey();
            assertThat(f.name()).as(w).isNotBlank().hasSizeLessThanOrEqualTo(120);
            assertThat(f.description()).as(w).isNotBlank();
            assertThat(f.level()).as(w).isBetween(1, 20);
            assertThat(f.kind()).as(w).isIn(FeatureKind.GRANTED, FeatureKind.CHOICE);
            if (f.kind() == FeatureKind.CHOICE) {
                assertThat(f.uses()).as("%s: a CHOICE has no uses", w).isNull();
                assertThat(f.actions()).as(w).isEmpty();
                assertThat(f.passives()).as(w).isEmpty();
                checkSelection(w, f.level(), f.selection(), f.options());
            } else {
                assertThat(f.selection()).as(w).isNull();
                assertThat(f.options()).as(w).isEmpty();
                checkUses(w, f.uses());
                checkActions(w, f.actions(), f.uses() != null);
                checkPassives(w, f.passives());
            }
        });
    }

    private static void checkSelection(String w, int level, Selection s, List<SeedOption> options) {
        assertThat(s).as("%s: a CHOICE needs a selection", w).isNotNull();
        List<PickCount> rows = s.pickCounts();
        assertThat(rows).as(w).isNotEmpty();
        assertThat(rows.get(0).level()).as("%s: first pick-count row at the feature's level", w).isEqualTo(level);
        for (int i = 0; i < rows.size(); i++) {
            assertThat(rows.get(i).picks()).as(w).isGreaterThanOrEqualTo(1);
            if (i > 0) {
                assertThat(rows.get(i).level()).as(w).isGreaterThan(rows.get(i - 1).level());
                assertThat(rows.get(i).picks()).as(w).isGreaterThanOrEqualTo(rows.get(i - 1).picks());
            }
        }
        assertThat(s.proficiencyCategory() != null).as("%s: category iff PROFICIENCY", w)
                .isEqualTo(s.type() == SelectionType.PROFICIENCY);
        if (s.type() == SelectionType.ABILITY) {
            assertThat(s.abilities()).as(w).isNotEmpty();
            assertThat(s.abilityPurpose()).as(w).isNotNull();
            int cap = s.abilities().size() * (s.allowRepeat() ? 2 : 1);
            rows.forEach(r -> assertThat(r.picks()).as(w).isLessThanOrEqualTo(cap));
        } else {
            assertThat(s.abilities()).as(w).isEmpty();
            assertThat(s.abilityPurpose()).as(w).isNull();
        }
        if (s.type() == SelectionType.SPELLS) assertThat(s.spellLevel()).as(w).isBetween(0, 9);
        else assertThat(s.spellLevel()).as(w).isNull();
        if (s.type() == SelectionType.OPTIONS) {
            assertThat(options).as("%s: an OPTIONS choice needs options", w).isNotEmpty();
            for (SeedOption o : options) {
                assertThat(o.sourceKey()).as(w).startsWith(w + ".");
                assertThat(o.name()).as(o.sourceKey()).isNotBlank().hasSizeLessThanOrEqualTo(120);
                assertThat(o.description()).as(o.sourceKey()).isNotBlank();
                checkUses(o.sourceKey(), o.uses());
                checkActions(o.sourceKey(), o.actions(), o.uses() != null);
                checkPassives(o.sourceKey(), o.passives());
            }
        } else {
            assertThat(options).as(w).isEmpty();
        }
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

    // A species that grants spells must say which ability casts them (species
    // spec D11 chooses from this set when a character links).
    @Test
    void speciesThatGrantSpellsNameTheirSpellcastingAbility() {
        for (Entry e : leaves()) {
            boolean grantsSpells = e.features().stream().anyMatch(f -> f.passives().stream().anyMatch(p -> !p.spells().isEmpty())
                    || f.selection() != null && f.selection().type() == SelectionType.SPELLS);
            if (grantsSpells) assertThat(e.spellcastingAbilities()).as(e.sourceKey()).isNotEmpty();
        }
    }

    // Spec D15: spells resolve by name against the global spells; a miss must
    // be caught here, not discovered as a silently dropped grant at boot.
    @Test
    void everyGrantedSpellIsInTheSpellSeed() throws IOException {
        Set<String> spellNames;
        try (InputStream in = SrdSpeciesSeedFileTest.class.getResourceAsStream("/seed/srd-spells.json")) {
            spellNames = new ObjectMapper().readTree(in).get("spells").findValuesAsText("name").stream()
                    .map(n -> n.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        }
        features().flatMap(f -> Stream.concat(f.passives().stream(), f.options().stream().flatMap(o -> o.passives().stream())))
                .flatMap(p -> p.spells().stream())
                .forEach(s -> assertThat(spellNames).as("spell '%s'", s.spellName())
                        .contains(s.spellName().toLowerCase(Locale.ROOT)));
    }
}
