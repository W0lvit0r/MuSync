package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.startup.SeedClassFeatureFile.Entry;
import org.wolvitor.Classes.startup.SeedClassFeatureFile.PickCount;
import org.wolvitor.Classes.startup.SeedClassFeatureFile.SeedFeature;
import org.wolvitor.Classes.startup.SeedClassFeatureFile.SeedOption;
import org.wolvitor.Classes.startup.SeedClassFeatureFile.Selection;
import org.wolvitor.Classes.startup.SeedFeatureParts.ScalingRow;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedAction;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedActionDamage;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedModification;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedPassive;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedSpellGrant;
import org.wolvitor.Classes.startup.SeedFeatureParts.Uses;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ClassScope;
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

// Validates musicsync-server/src/main/resources/seed/srd-class-features.json
// (E6), built by curation/classes/build-seed.mjs. Plain JUnit + strict
// Jackson, like the other seed-file tests. Re-checks what the class API
// would enforce but a direct-write seeder bypasses: every class is a global
// class, levels, pick counts, uses, actions, passives, the feats D6 nesting
// depth; plus the generated Ability Score Improvements, that no Subclass
// Selection is seeded here (D14), that source keys don't collide with the
// other feature seed files (features.source_key is globally unique), and that
// every granted spell is seeded.
class SrdClassFeatureSeedFileTest {

    private static final Set<String> CLASS_KEYS = Set.of("artificer", "barbarian", "bard", "cleric", "druid",
            "fighter", "monk", "paladin", "ranger", "rogue", "sorcerer", "warlock", "wizard");
    private static final Map<String, List<Integer>> ASI_LEVELS = Map.of(
            "fighter", List.of(4, 6, 8, 12, 14, 16, 19), "rogue", List.of(4, 8, 10, 12, 16, 19));

    private static SeedClassFeatureFile file;

    @BeforeAll
    static void load() throws IOException {
        ObjectMapper mapper = new ObjectMapper()
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);
        try (InputStream in = SrdClassFeatureSeedFileTest.class.getResourceAsStream("/seed/srd-class-features.json")) {
            assertThat(in).as("seed/srd-class-features.json must exist on the classpath").isNotNull();
            file = mapper.readValue(in, SeedClassFeatureFile.class);
        }
    }

    // Every feature, option-held nested Selection included.
    private static Stream<SeedFeature> allFeatures() {
        List<SeedFeature> all = new ArrayList<>();
        file.entries().forEach(e -> e.features().forEach(f -> collect(f, all)));
        return all.stream();
    }

    private static void collect(SeedFeature f, List<SeedFeature> into) {
        into.add(f);
        f.options().forEach(o -> o.selections().forEach(n -> collect(n, into)));
    }

    private static List<SeedOption> allOptions() {
        return allFeatures().flatMap(f -> f.options().stream()).toList();
    }

    @Test
    void versionIsAtLeastOne() {
        assertThat(file.version()).isGreaterThanOrEqualTo(1);
    }

    // Character creation B3a: the build that added the spell choice settings.
    @Test
    void fileVersionIs6() {
        assertThat(file.version()).isEqualTo(6);
    }

    // Character creation B3a, on every Selection, nested ones included.
    @Test
    void selectionsFollowTheSpellChoiceRules() {
        allFeatures().filter(f -> f.selection() != null).forEach(f -> {
            Selection s = f.selection();
            SeedSelectionChecks.checkSpellChoice(f.sourceKey(), s.type(), s.ritualOnly(), s.attackRollOnly(),
                    s.spellAccess(), s.spellUses(), s.spellRegainAt());
        });
    }

    // "spellLevel spellClass ritualOnly attackRollOnly access uses regain".
    // The build stores ALWAYS as null.
    private static String spellChoice(String key) {
        Selection s = allFeatures().filter(f -> key.equals(f.sourceKey())).findFirst()
                .orElseThrow(() -> new AssertionError("no feature " + key)).selection();
        assertThat(s.type()).as(key).isEqualTo(SelectionType.SPELLS);
        return s.spellLevel() + " " + s.spellClass() + " " + s.ritualOnly() + " " + s.attackRollOnly() + " "
                + s.spellAccess() + " " + s.spellUses() + " " + s.spellRegainAt();
    }

    // Character creation B3a, pinned from the plan's table: the nine class
    // spell choices.
    @Test
    void spellChoiceSettingsMatchThePlan() {
        assertThat(spellChoice("warlock.pact-boon.pact-of-the-tome.cantrips"))
                .isEqualTo("0 null false false null null null");
        assertThat(spellChoice("warlock.eldritch-invocations.book-of-ancient-secrets.rituals"))
                .isEqualTo("1 null true false null null null");
        Map.of("6th", 6, "7th", 7, "8th", 8, "9th", 9).forEach((suffix, level) ->
                assertThat(spellChoice("warlock.mystic-arcanum-" + suffix))
                        .isEqualTo(level + " warlock false false LIMITED 1 LONG_REST"));
        assertThat(spellChoice("wizard.spell-mastery.mastered-spells.first"))
                .isEqualTo("1 wizard false false AT_WILL null null");
        assertThat(spellChoice("wizard.spell-mastery.mastered-spells.second"))
                .isEqualTo("2 wizard false false AT_WILL null null");
        assertThat(spellChoice("wizard.signature-spells")).isEqualTo("3 wizard false false LIMITED 1 SHORT_REST");
        assertThat(allFeatures().filter(f -> f.selection() != null && f.selection().type() == SelectionType.SPELLS))
                .hasSize(9);
    }

    // The settings hold what these notes used to call text only (Spell
    // Mastery's note sits on the OPTIONS choice above its two spell choices).
    @Test
    void spellChoiceNotesNoLongerSayTheModelCannotHoldIt() {
        allFeatures().filter(f -> f.selection() != null && f.selection().type() == SelectionType.SPELLS
                        || f.sourceKey().equals("wizard.spell-mastery"))
                .forEach(f -> SeedSelectionChecks.assertNoStaleSpellChoiceNote(f.sourceKey(), f.curationNote()));
    }

    @Test
    void asiFeaturesAreUnchangedInData() {
        List<SeedFeature> asis = file.entries().stream().flatMap(e -> e.features().stream())
                .filter(f -> f.sourceKey().matches("[a-z]+\\.asi-\\d+")).toList();
        assertThat(asis).hasSize(68);
        for (SeedFeature asi : asis) {
            String w = asi.sourceKey();
            assertThat(asi.selection().type()).as(w).isEqualTo(SelectionType.OPTIONS);
            assertThat(asi.selection().pickCounts()).as(w).containsExactly(new PickCount(asi.level(), 1));
            assertThat(asi.options()).as(w).extracting(SeedOption::sourceKey).containsExactly(w + ".scores", w + ".feat");
            assertThat(asi.options().get(0).selections()).as(w).singleElement().satisfies(n -> {
                Selection scores = n.selection();
                assertThat(scores.type()).as(w).isEqualTo(SelectionType.ABILITY);
                assertThat(scores.abilityPurpose()).as(w).isEqualTo(AbilityPurpose.SCORE_INCREASE);
                assertThat(scores.abilities()).as(w).containsExactly(Ability.values());
                assertThat(scores.allowRepeat()).as(w).isTrue();
                assertThat(scores.pickCounts()).as(w).containsExactly(new PickCount(asi.level(), 2));
            });
            assertThat(asi.options().get(1).selections()).as(w).singleElement().satisfies(n -> {
                assertThat(n.selection().type()).as(w).isEqualTo(SelectionType.FEAT);
                assertThat(n.selection().pickCounts()).as(w).containsExactly(new PickCount(asi.level(), 1));
            });
        }
    }

    @Test
    void asiNoteNoLongerSaysDeclaredOnly() {
        assertThat(allFeatures().map(SeedFeature::curationNote).filter(Objects::nonNull))
                .noneMatch(note -> note.contains("declared, not applied"));
    }

    // Character creation B2, on every Selection, nested ones included.
    @Test
    void selectionsFollowTheProficiencyChoiceRules() {
        allFeatures().filter(f -> f.selection() != null).forEach(f -> {
            Selection s = f.selection();
            SeedSelectionChecks.check(f.sourceKey(), s.type(), s.proficiencyCategory(), s.allowedValues(),
                    s.allowedSkills(), s.proficiencyLevel(), s.classScope(), s.requiresProficiency(),
                    s.pickCounts().stream().map(PickCount::picks).toList(), true);
        });
    }

    private static final List<String> RANGER_SKILLS = List.of("Animal Handling", "Athletics", "Insight",
            "Investigation", "Nature", "Perception", "Stealth", "Survival");
    private static final List<String> ROGUE_SKILLS = List.of("Acrobatics", "Athletics", "Deception", "Insight",
            "Intimidation", "Investigation", "Perception", "Performance", "Persuasion", "Sleight of Hand", "Stealth");
    private static final List<String> INSTRUMENTS = List.of("BAGPIPES", "DRUM", "DULCIMER", "FLUTE", "LUTE", "LYRE",
            "HORN", "PAN_FLUTE", "SHAWM", "VIOL");
    private static final List<String> ARTISAN_TOOLS = List.of("ALCHEMISTS_SUPPLIES", "BREWERS_SUPPLIES",
            "CALLIGRAPHERS_SUPPLIES", "CARPENTERS_TOOLS", "CARTOGRAPHERS_TOOLS", "COBBLERS_TOOLS", "COOKS_UTENSILS",
            "GLASSBLOWERS_TOOLS", "JEWELERS_TOOLS", "LEATHERWORKERS_TOOLS", "MASONS_TOOLS", "PAINTERS_SUPPLIES",
            "POTTERS_TOOLS", "SMITHS_TOOLS", "TINKERS_TOOLS", "WEAVERS_TOOLS", "WOODCARVERS_TOOLS");

    private static SeedFeature topLevel(String key) {
        return file.entries().stream().flatMap(e -> e.features().stream()).filter(f -> key.equals(f.sourceKey()))
                .findFirst().orElseThrow(() -> new AssertionError("no feature " + key));
    }

    // A level-1 PROFICIENCY choice the B1 build added: one pick-count row.
    private static void assertChoice(String key, String name, ProficiencyCategory category, ClassScope scope,
                                     int picks, List<String> allowedSkills, List<String> allowedValues) {
        SeedFeature f = topLevel(key);
        assertThat(f.name()).as(key).isEqualTo(name);
        assertThat(f.level()).as(key).isEqualTo(1);
        assertThat(f.kind()).as(key).isEqualTo(FeatureKind.CHOICE);
        assertThat(f.description()).as(key).isNotBlank();
        Selection s = f.selection();
        assertThat(s.type()).as(key).isEqualTo(SelectionType.PROFICIENCY);
        assertThat(s.proficiencyCategory()).as(key).isEqualTo(category);
        assertThat(s.classScope()).as(key).isEqualTo(scope);
        assertThat(s.proficiencyLevel()).as(key).isNull();
        assertThat(s.requiresProficiency()).as(key).isFalse();
        assertThat(s.pickCounts()).as(key).containsExactly(new PickCount(1, picks));
        assertThat(s.allowedSkills()).as(key).containsExactlyElementsOf(allowedSkills);
        assertThat(s.allowedValues()).as(key).containsExactlyElementsOf(allowedValues);
    }

    private static void assertSkills(String classKey, int picks, String... allowed) {
        assertChoice(classKey + ".skills", "Skills", ProficiencyCategory.SKILL, ClassScope.FIRST_CLASS, picks,
                List.of(allowed), List.of());
    }

    // Character creation B1, pinned from the plan's table (PHB class tables);
    // an empty list = any skill.
    @Test
    void classSkillChoicesMatchThePhb() {
        assertSkills("artificer", 2, "Arcana", "History", "Investigation", "Medicine", "Nature", "Perception",
                "Sleight of Hand");
        assertSkills("barbarian", 2, "Animal Handling", "Athletics", "Intimidation", "Nature", "Perception", "Survival");
        assertSkills("bard", 3);
        assertSkills("cleric", 2, "History", "Insight", "Medicine", "Persuasion", "Religion");
        assertSkills("druid", 2, "Arcana", "Animal Handling", "Insight", "Medicine", "Nature", "Perception",
                "Religion", "Survival");
        assertSkills("fighter", 2, "Acrobatics", "Animal Handling", "Athletics", "History", "Insight", "Intimidation",
                "Perception", "Survival");
        assertSkills("monk", 2, "Acrobatics", "Athletics", "History", "Insight", "Religion", "Stealth");
        assertSkills("paladin", 2, "Athletics", "Insight", "Intimidation", "Medicine", "Persuasion", "Religion");
        assertSkills("ranger", 3, RANGER_SKILLS.toArray(String[]::new));
        assertSkills("rogue", 4, ROGUE_SKILLS.toArray(String[]::new));
        assertSkills("sorcerer", 2, "Arcana", "Deception", "Insight", "Intimidation", "Persuasion", "Religion");
        assertSkills("warlock", 2, "Arcana", "Deception", "History", "Intimidation", "Investigation", "Nature",
                "Religion");
        assertSkills("wizard", 2, "Arcana", "History", "Insight", "Investigation", "Medicine", "Religion");
    }

    // PHB multiclassing table: only these three classes give a skill, and
    // only the bard an instrument.
    @Test
    void multiclassSkillChoices() {
        assertChoice("bard.multiclass-skill", "Skills (multiclass)", ProficiencyCategory.SKILL, ClassScope.MULTICLASS,
                1, List.of(), List.of());
        assertChoice("ranger.multiclass-skill", "Skills (multiclass)", ProficiencyCategory.SKILL,
                ClassScope.MULTICLASS, 1, RANGER_SKILLS, List.of());
        assertChoice("rogue.multiclass-skill", "Skills (multiclass)", ProficiencyCategory.SKILL,
                ClassScope.MULTICLASS, 1, ROGUE_SKILLS, List.of());
        assertThat(allFeatures().filter(f -> f.selection() != null && f.selection().classScope() == ClassScope.MULTICLASS))
                .extracting(SeedFeature::sourceKey).containsExactlyInAnyOrder("bard.multiclass-skill",
                        "ranger.multiclass-skill", "rogue.multiclass-skill", "bard.multiclass-instrument");
    }

    @Test
    void toolAndInstrumentChoices() {
        assertChoice("bard.instruments", "Musical Instruments", ProficiencyCategory.TOOL, ClassScope.FIRST_CLASS, 3,
                List.of(), INSTRUMENTS);
        assertChoice("bard.multiclass-instrument", "Musical Instrument (multiclass)", ProficiencyCategory.TOOL,
                ClassScope.MULTICLASS, 1, List.of(), INSTRUMENTS);
        assertChoice("monk.tool", "Tool", ProficiencyCategory.TOOL, ClassScope.FIRST_CLASS, 1, List.of(),
                Stream.concat(ARTISAN_TOOLS.stream(), INSTRUMENTS.stream()).toList());
        assertChoice("artificer.tool", "Tool", ProficiencyCategory.TOOL, ClassScope.FIRST_CLASS, 1, List.of(),
                ARTISAN_TOOLS);
    }

    // Expertise is a SKILL choice among the character's own proficiencies,
    // converted in place from the old text-only GRANTED feature.
    @Test
    void expertiseIsAChoice() {
        assertExpertise("rogue.expertise", 1, new PickCount(1, 2), new PickCount(6, 4));
        assertExpertise("bard.expertise", 3, new PickCount(3, 2), new PickCount(10, 4));
        assertThat(allFeatures().filter(f -> f.selection() != null
                && f.selection().proficiencyLevel() == ProficencyLevel.EXPERTISE))
                .extracting(SeedFeature::sourceKey).containsExactlyInAnyOrder("rogue.expertise", "bard.expertise");
    }

    private static void assertExpertise(String key, int level, PickCount... rows) {
        SeedFeature f = topLevel(key);
        assertThat(f.name()).as(key).isEqualTo("Expertise");
        assertThat(f.level()).as(key).isEqualTo(level);
        assertThat(f.kind()).as(key).isEqualTo(FeatureKind.CHOICE);
        Selection s = f.selection();
        assertThat(s.type()).as(key).isEqualTo(SelectionType.PROFICIENCY);
        assertThat(s.proficiencyCategory()).as(key).isEqualTo(ProficiencyCategory.SKILL);
        assertThat(s.proficiencyLevel()).as(key).isEqualTo(ProficencyLevel.EXPERTISE);
        assertThat(s.requiresProficiency()).as(key).isTrue();
        assertThat(s.classScope()).as(key).isNull();
        assertThat(s.pickCounts()).as(key).containsExactly(rows);
        assertThat(s.allowedSkills()).as(key).isEmpty();
        assertThat(s.allowedValues()).as(key).isEmpty();
    }

    // Seeding spec inventory: the 13 global classes, 12 of them SRD.
    @Test
    void hasTheThirteenGlobalClasses() {
        assertThat(file.entries()).extracting(Entry::classKey).containsExactlyInAnyOrderElementsOf(CLASS_KEYS);
        assertThat(file.entries().stream().filter(Entry::srd)).extracting(Entry::classKey)
                .containsExactlyInAnyOrderElementsOf(CLASS_KEYS.stream().filter(k -> !k.equals("artificer")).toList());
        file.entries().forEach(e -> assertThat(e.features()).as(e.classKey()).isNotEmpty());
    }

    // Derived-sheet-values A7: every class has a level-1 Proficiencies
    // feature whose one passive carries its armor/weapon/tool grants.
    @Test
    void everyClassHasALevelOneProficienciesFeature() {
        for (Entry e : file.entries()) {
            SeedFeature f = e.features().stream().filter(x -> (e.classKey() + ".proficiencies").equals(x.sourceKey()))
                    .findFirst().orElseThrow(() -> new AssertionError(e.classKey() + ": no Proficiencies feature"));
            assertThat(f.level()).as(f.sourceKey()).isEqualTo(1);
            assertThat(f.kind()).as(f.sourceKey()).isEqualTo(FeatureKind.GRANTED);
            assertThat(f.passives()).as(f.sourceKey()).singleElement()
                    .satisfies(p -> assertThat(p.proficiencies()).as(f.sourceKey()).isNotEmpty());
        }
    }

    private static List<String> grants(String classKey) {
        return file.entries().stream().filter(e -> e.classKey().equals(classKey)).findFirst().orElseThrow()
                .features().stream().filter(f -> (classKey + ".proficiencies").equals(f.sourceKey())).findFirst()
                .orElseThrow().passives().get(0).proficiencies().stream()
                .map(g -> g.category() + " " + g.value() + (g.firstClassOnly() ? "*" : "")).toList();
    }

    // Derived-sheet-values A7, pinned from the plan's table: unflagged = the
    // PHB multiclassing table, `*` = first class only.
    @Test
    void theFighterDruidAndRogueGrantsMatchThePlan() {
        assertThat(grants("fighter")).containsExactly("ARMOR LIGHT_ARMOR", "ARMOR MEDIUM_ARMOR", "ARMOR HEAVY_ARMOR*",
                "ARMOR SHIELDS", "WEAPON SIMPLE_WEAPONS", "WEAPON MARTIAL_WEAPONS");
        assertThat(grants("druid")).containsExactly("ARMOR LIGHT_ARMOR", "ARMOR MEDIUM_ARMOR", "ARMOR SHIELDS",
                "WEAPON CLUB*", "WEAPON DAGGER*", "WEAPON DART*", "WEAPON JAVELIN*", "WEAPON MACE*",
                "WEAPON QUARTERSTAFF*", "WEAPON SCIMITAR*", "WEAPON SICKLE*", "WEAPON SLING*", "WEAPON SPEAR*",
                "TOOL HERBALISM_KIT*");
        assertThat(grants("rogue")).containsExactly("ARMOR LIGHT_ARMOR", "WEAPON SIMPLE_WEAPONS*",
                "WEAPON CROSSBOW_HAND*", "WEAPON LONGSWORD*", "WEAPON RAPIER*", "WEAPON SHORTSWORD*",
                "TOOL THIEVES_TOOLS");
    }

    @Test
    void sourceKeysAreUniqueFitTheColumnAndStartWithTheClassKey() {
        Set<String> seen = new HashSet<>();
        for (Entry e : file.entries()) {
            List<String> keys = new ArrayList<>();
            e.features().forEach(f -> collectKeys(f, keys));
            for (String key : keys) {
                assertThat(key).isNotBlank().hasSizeLessThanOrEqualTo(64).startsWith(e.classKey() + ".");
                assertThat(seen.add(key.toLowerCase(Locale.ROOT))).as("duplicate source key %s", key).isTrue();
            }
        }
    }

    private static void collectKeys(SeedFeature f, List<String> into) {
        into.add(f.sourceKey());
        for (SeedOption o : f.options()) {
            into.add(o.sourceKey());
            o.selections().forEach(n -> collectKeys(n, into));
        }
    }

    // features.source_key is one global unique index: the species, feat and
    // subclass seeds must not already use any of these keys.
    @Test
    void sourceKeysDoNotCollideWithTheOtherFeatureSeeds() throws IOException {
        Set<String> ours = new HashSet<>();
        file.entries().forEach(e -> e.features().forEach(f -> {
            List<String> keys = new ArrayList<>();
            collectKeys(f, keys);
            keys.forEach(k -> ours.add(k.toLowerCase(Locale.ROOT)));
        }));
        ObjectMapper mapper = new ObjectMapper();
        for (String other : List.of("/seed/srd-species.json", "/seed/srd-feats.json", "/seed/srd-subclasses.json")) {
            try (InputStream in = SrdClassFeatureSeedFileTest.class.getResourceAsStream(other)) {
                JsonNode root = mapper.readTree(in);
                for (String key : root.findValuesAsText("sourceKey")) {
                    assertThat(ours).as("%s reuses %s", other, key).doesNotContain(key.toLowerCase(Locale.ROOT));
                }
            }
        }
    }

    // D14: the Subclass Selection is SubclassSelectionSeeder's; levels are class levels.
    @Test
    void levelsAreClassLevelsAndNoSubclassSelectionIsSeeded() {
        for (Entry e : file.entries()) {
            int previous = 1;
            for (SeedFeature f : e.features()) {
                assertThat(f.level()).as(f.sourceKey()).isBetween(1, 20).isGreaterThanOrEqualTo(previous);
                assertThat(f.kind()).as(f.sourceKey()).isNotEqualTo(FeatureKind.SUBCLASS_SELECTION);
                previous = f.level();
            }
        }
    }

    // Generated by the build, the same shape for every class.
    @Test
    void everyClassHasItsAbilityScoreImprovements() {
        for (Entry e : file.entries()) {
            List<SeedFeature> asis = e.features().stream().filter(f -> f.sourceKey().startsWith(e.classKey() + ".asi-")).toList();
            assertThat(asis).as(e.classKey()).extracting(SeedFeature::level)
                    .containsExactlyElementsOf(ASI_LEVELS.getOrDefault(e.classKey(), List.of(4, 8, 12, 16, 19)));
            for (SeedFeature asi : asis) {
                assertThat(asi.selection().type()).isEqualTo(SelectionType.OPTIONS);
                assertThat(asi.options()).extracting(SeedOption::name).containsExactly("Ability Score Increase", "Feat");
                Selection scores = asi.options().get(0).selections().get(0).selection();
                assertThat(scores.type()).isEqualTo(SelectionType.ABILITY);
                assertThat(scores.allowRepeat()).isTrue();
                assertThat(scores.abilities()).hasSize(6);
                assertThat(scores.pickCounts()).containsExactly(new PickCount(asi.level(), 2));
                assertThat(asi.options().get(1).selections().get(0).selection().type()).isEqualTo(SelectionType.FEAT);
            }
        }
    }

    // Feats D6: feature -> OPTIONS -> option -> Selection, and no deeper; a
    // nested Selection has one pick-count row at its parent's level.
    @Test
    void nestingStopsAtOneLevel() {
        file.entries().forEach(e -> e.features().forEach(f -> f.options().forEach(o -> o.selections().forEach(n -> {
            assertThat(n.kind()).as(n.sourceKey()).isEqualTo(FeatureKind.CHOICE);
            assertThat(n.level()).as(n.sourceKey()).isEqualTo(f.level());
            assertThat(n.selection().pickCounts()).as(n.sourceKey()).hasSize(1);
            n.options().forEach(no -> assertThat(no.selections()).as(no.sourceKey()).isEmpty());
        }))));
    }

    @Test
    void featuresFollowTheFeatureTreeRules() {
        file.entries().forEach(e -> e.features().forEach(f -> assertThat(f.description()).as(f.sourceKey()).isNotBlank()));
        allFeatures().forEach(f -> {
            String w = f.sourceKey();
            assertThat(f.name()).as(w).isNotBlank().hasSizeLessThanOrEqualTo(120);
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
                assertThat(rows.get(0).picks()).as(w).isGreaterThanOrEqualTo(1);
                for (int i = 1; i < rows.size(); i++) {
                    assertThat(rows.get(i).level()).as(w).isGreaterThan(rows.get(i - 1).level()).isLessThanOrEqualTo(20);
                    assertThat(rows.get(i).picks()).as(w).isGreaterThanOrEqualTo(rows.get(i - 1).picks());
                }
                assertThat(s.proficiencyCategory() != null).as(w).isEqualTo(s.type() == SelectionType.PROFICIENCY);
                assertThat(!s.abilities().isEmpty()).as(w).isEqualTo(s.type() == SelectionType.ABILITY);
                if (s.type() == SelectionType.SPELLS) assertThat(s.spellLevel()).as(w).isNotNull().isBetween(0, 9);
                if (s.spellClass() != null) {
                    assertThat(s.type()).as(w).isEqualTo(SelectionType.SPELLS);
                    assertThat(CLASS_KEYS).as(w).contains(s.spellClass());
                }
                if (s.type() == SelectionType.OPTIONS) {
                    assertThat(f.options()).as(w).isNotEmpty();
                    f.options().forEach(o -> assertThat(o.sourceKey()).as(w).startsWith(w + "."));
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
        for (SeedOption o : allOptions()) {
            assertThat(o.name()).as(o.sourceKey()).isNotBlank().hasSizeLessThanOrEqualTo(120);
            assertThat(o.description()).as(o.sourceKey()).isNotBlank();
            checkUses(o.sourceKey(), o.uses());
            checkActions(o.sourceKey(), o.actions(), o.uses() != null);
            checkPassives(o.sourceKey(), o.passives());
            o.selections().forEach(n -> assertThat(n.sourceKey()).as(o.sourceKey()).startsWith(o.sourceKey() + "."));
        }
    }

    // Spec D15: spells resolve by name against the global spells at seed time.
    @Test
    void everyGrantedSpellIsInTheSpellSeed() throws IOException {
        Set<String> spellNames;
        try (InputStream in = SrdClassFeatureSeedFileTest.class.getResourceAsStream("/seed/srd-spells.json")) {
            spellNames = new ObjectMapper().readTree(in).get("spells").findValuesAsText("name").stream()
                    .map(n -> n.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        }
        Stream.concat(allFeatures().flatMap(f -> f.passives().stream()), allOptions().stream().flatMap(o -> o.passives().stream()))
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
            SeedProficiencyChecks.check(pw, p.proficiencies(), true);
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
