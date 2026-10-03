package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.startup.SeedFeatFile.Entry;
import org.wolvitor.Classes.startup.SeedFeatFile.Option;
import org.wolvitor.Classes.startup.SeedFeatFile.Part;
import org.wolvitor.Classes.startup.SeedFeatFile.Prerequisite;
import org.wolvitor.Classes.startup.SeedFeatFile.Selection;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedAction;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedActionDamage;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedModification;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedPassive;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedSpellGrant;
import org.wolvitor.Classes.startup.SeedFeatureParts.Uses;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

// Validates musicsync-server/src/main/resources/seed/srd-feats.json (E4),
// built by curation/feats/build-seed.mjs. Plain JUnit + strict Jackson, like
// the spell and species seed-file tests. Re-checks what the feat API would
// enforce but a direct-write seeder bypasses: the D6 nesting shape, one
// pick-count row per Selection (D8), per-type Selection fields (D7),
// prerequisites (D9), plus the shared action/passive rules.
class SrdFeatSeedFileTest {

    private static final Set<String> GLOBAL_CLASS_KEYS = Set.of("artificer", "barbarian", "bard", "cleric", "druid",
            "fighter", "monk", "paladin", "ranger", "rogue", "sorcerer", "warlock", "wizard");

    private static SeedFeatFile file;

    @BeforeAll
    static void load() throws IOException {
        ObjectMapper mapper = new ObjectMapper()
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);
        try (InputStream in = SrdFeatSeedFileTest.class.getResourceAsStream("/seed/srd-feats.json")) {
            assertThat(in).as("seed/srd-feats.json must exist on the classpath").isNotNull();
            file = mapper.readValue(in, SeedFeatFile.class);
        }
    }

    // Every part at any depth (top-level parts and nested Selections).
    private static Stream<Part> allParts() {
        List<Part> out = new ArrayList<>();
        file.entries().forEach(e -> collect(e.parts(), out));
        return out.stream();
    }

    private static void collect(List<Part> parts, List<Part> into) {
        for (Part p : parts) {
            into.add(p);
            p.options().forEach(o -> collect(o.selections(), into));
        }
    }

    private static Stream<Option> allOptions() {
        return allParts().flatMap(p -> p.options().stream());
    }

    @Test
    void versionIsAtLeastOne() {
        assertThat(file.version()).isGreaterThanOrEqualTo(1);
    }

    // Seeding spec inventory: the 42 feats of the 2014 PHB, Grappler the one SRD feat.
    @Test
    void hasTheFortyTwoPhbFeats() {
        assertThat(file.entries()).hasSize(42);
        assertThat(file.entries().stream().filter(Entry::srd)).extracting(Entry::sourceKey).containsExactly("grappler");
        Set<String> names = new HashSet<>();
        for (Entry e : file.entries()) {
            assertThat(e.name()).isNotBlank().hasSizeLessThanOrEqualTo(120);
            assertThat(e.description()).as(e.sourceKey()).isNotBlank();
            assertThat(e.parts()).as(e.sourceKey()).isNotEmpty();
            assertThat(names.add(e.name().trim().toLowerCase(Locale.ROOT))).as("duplicate name %s", e.name()).isTrue();
        }
    }

    // feats.source_key and features.source_key are globally unique indexes.
    @Test
    void sourceKeysAreUniqueAndFitTheColumn() {
        List<String> keys = new ArrayList<>();
        file.entries().forEach(e -> keys.add(e.sourceKey()));
        allParts().forEach(p -> keys.add(p.sourceKey()));
        allOptions().forEach(o -> keys.add(o.sourceKey()));
        Set<String> seen = new HashSet<>();
        for (String key : keys) {
            assertThat(key).isNotBlank().hasSizeLessThanOrEqualTo(64);
            assertThat(seen.add(key.toLowerCase(Locale.ROOT))).as("duplicate source key %s", key).isTrue();
        }
    }

    // D6: Feat -> Selection (OPTIONS) -> Option -> Selection, and no deeper.
    @Test
    void nestingFollowsTheD6Shape() {
        for (Entry e : file.entries()) {
            for (Part top : e.parts()) {
                assertThat(top.kind()).as(top.sourceKey()).isIn(FeatureKind.GRANTED, FeatureKind.CHOICE);
                for (Option o : top.options()) {
                    for (Part nested : o.selections()) {
                        assertThat(nested.kind()).as("%s: nested parts are Selections", nested.sourceKey())
                                .isEqualTo(FeatureKind.CHOICE);
                        nested.options().forEach(no -> assertThat(no.selections())
                                .as("%s: a nested Selection's options hold no Selections", no.sourceKey()).isEmpty());
                    }
                }
            }
        }
    }

    @Test
    void partsFollowTheFeatureTreeRules() {
        allParts().forEach(p -> {
            String w = p.sourceKey();
            assertThat(p.name()).as(w).isNotBlank().hasSizeLessThanOrEqualTo(120);
            assertThat(p.description()).as(w).isNotBlank();
            if (p.kind() == FeatureKind.CHOICE) {
                assertThat(p.uses()).as(w).isNull();
                assertThat(p.actions()).as(w).isEmpty();
                assertThat(p.passives()).as(w).isEmpty();
                checkSelection(w, p.selection(), p.options());
            } else {
                assertThat(p.selection()).as(w).isNull();
                assertThat(p.options()).as(w).isEmpty();
                checkUses(w, p.uses());
                checkActions(w, p.actions(), p.uses() != null);
                checkPassives(w, p.passives());
            }
        });
        allOptions().forEach(o -> {
            assertThat(o.name()).as(o.sourceKey()).isNotBlank().hasSizeLessThanOrEqualTo(120);
            assertThat(o.description()).as(o.sourceKey()).isNotBlank();
            checkUses(o.sourceKey(), o.uses());
            checkActions(o.sourceKey(), o.actions(), o.uses() != null);
            checkPassives(o.sourceKey(), o.passives());
        });
    }

    private static void checkSelection(String w, Selection s, List<Option> options) {
        assertThat(s).as("%s: a Selection needs its fields", w).isNotNull();
        assertThat(s.picks()).as(w).isGreaterThanOrEqualTo(1);
        assertThat(s.proficiencyCategory() != null).as("%s: category iff PROFICIENCY", w)
                .isEqualTo(s.type() == SelectionType.PROFICIENCY);
        if (s.type() == SelectionType.ABILITY) {
            assertThat(s.abilities()).as(w).isNotEmpty();
            assertThat(s.abilityPurpose()).as(w).isNotNull();
            assertThat(s.picks()).as(w).isLessThanOrEqualTo(s.abilities().size() * (s.allowRepeat() ? 2 : 1));
        } else {
            assertThat(s.abilities()).as(w).isEmpty();
            assertThat(s.abilityPurpose()).as(w).isNull();
            assertThat(s.allowRepeat()).as(w).isFalse();
        }
        if (s.type() == SelectionType.SPELLS) {
            assertThat(s.spellLevel()).as(w).isBetween(0, 9);
            if (s.spellClass() != null) assertThat(GLOBAL_CLASS_KEYS).as(w).contains(s.spellClass());
        } else {
            assertThat(s.spellLevel()).as(w).isNull();
            assertThat(s.spellClass()).as(w).isNull();
        }
        if (s.type() == SelectionType.OPTIONS) {
            assertThat(options).as("%s: an OPTIONS Selection needs options", w).isNotEmpty();
            options.forEach(o -> assertThat(o.sourceKey()).as(w).startsWith(w + "."));
        } else {
            assertThat(options).as(w).isEmpty();
        }
    }

    // D9: each prerequisite carries exactly the fields of its type.
    @Test
    void prerequisitesAreWellFormed() {
        Set<String> featKeys = file.entries().stream().map(Entry::sourceKey).collect(Collectors.toSet());
        for (Entry e : file.entries()) {
            for (Prerequisite p : e.prerequisites()) {
                String w = e.sourceKey() + " / " + p.type();
                switch (p.type()) {
                    case MIN_LEVEL -> assertThat(p.value()).as(w).isNotNull().isBetween(1, 20);
                    case MIN_ABILITY -> {
                        assertThat(p.value()).as(w).isNotNull().isBetween(1, 30);
                        assertThat(p.abilities()).as(w).isNotEmpty();
                    }
                    case PROFICIENCY -> {
                        assertThat(p.proficiencyCategory()).as(w).isNotNull();
                        String v = p.proficiencyValue();
                        switch (p.proficiencyCategory()) {
                            case ARMOR -> ArmorProficiency.valueOf(v);
                            case WEAPON -> WeaponProficiency.valueOf(v);
                            case TOOL -> ToolProficiency.valueOf(v);
                            default -> throw new AssertionError(w + ": category must be ARMOR, WEAPON or TOOL");
                        }
                    }
                    case FEAT -> assertThat(p.requiredFeat()).as(w).isIn(featKeys).isNotEqualTo(e.sourceKey());
                    case TEXT -> assertThat(p.text()).as(w).isNotBlank().hasSizeLessThanOrEqualTo(500);
                    case SPELLCASTING -> { }
                }
            }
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
                }
            } else {
                assertThat(a.damages()).as(aw).isEmpty();
                assertThat(a.mainAbility()).as(aw).isNull();
                assertThat(a.range()).as(aw).isNull();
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
                assertThat(m.label()).as(pw).isNotBlank();
            }
            for (SeedSpellGrant s : p.spells()) {
                if (s.accessType() == SpellAccessType.LIMITED) {
                    assertThat(s.maxUses()).as(pw).isNotNull().isGreaterThanOrEqualTo(1);
                    assertThat(s.regainAt()).as(pw).isNotNull();
                }
            }
        }
    }

    // Spot checks of owner-reviewed content that a structural bug in the build
    // could silently lose.
    @Test
    void reviewedContentSurvivedTheBuild() {
        Entry elemental = entry("elemental-adept");
        assertThat(elemental.repeatable()).isTrue();
        assertThat(file.entries().stream().filter(Entry::repeatable)).hasSize(1);

        Part magicInitiate = entry("magic-initiate").parts().get(0);
        assertThat(magicInitiate.options()).hasSize(6).allSatisfy(o ->
                assertThat(o.selections()).extracting(p -> p.selection().type())
                        .contains(SelectionType.SPELLS, SelectionType.ABILITY));
    }

    // B3a: seed version 5 -- the spell choice settings.
    @Test
    void fileVersionIs5() {
        assertThat(file.version()).isEqualTo(5);
        assertThat(file.entries()).hasSize(42);
    }

    // Character creation B3a, on every Selection, nested ones included.
    @Test
    void selectionsFollowTheSpellChoiceRules() {
        allParts().filter(p -> p.selection() != null).forEach(p -> {
            Selection s = p.selection();
            SeedSelectionChecks.checkSpellChoice(p.sourceKey(), s.type(), s.ritualOnly(), s.attackRollOnly(),
                    s.spellAccess(), s.spellUses(), s.spellRegainAt());
        });
    }

    private static final List<String> SPELL_LIST_CLASSES = List.of("bard", "cleric", "druid", "sorcerer", "warlock",
            "wizard");

    // "spellLevel spellClass ritualOnly attackRollOnly access uses regain".
    // The build stores ALWAYS as null.
    private static String spellChoice(String key) {
        Selection s = selectionOf(key);
        assertThat(s.type()).as(key).isEqualTo(SelectionType.SPELLS);
        return s.spellLevel() + " " + s.spellClass() + " " + s.ritualOnly() + " " + s.attackRollOnly() + " "
                + s.spellAccess() + " " + s.spellUses() + " " + s.spellRegainAt();
    }

    // Character creation B3a, pinned from the plan's table: the 24 feat
    // spell choices.
    @Test
    void spellChoiceSettingsMatchThePlan() {
        for (String c : SPELL_LIST_CLASSES) {
            assertThat(spellChoice("magic-initiate.spell-list." + c + ".cantrips"))
                    .isEqualTo("0 " + c + " false false null null null");
            assertThat(spellChoice("magic-initiate.spell-list." + c + ".level-1-spell"))
                    .isEqualTo("1 " + c + " false false LIMITED 1 LONG_REST");
            assertThat(spellChoice("ritual-caster.ritual-class." + c + ".ritual-spells"))
                    .isEqualTo("1 " + c + " true false null null null");
            assertThat(spellChoice("spell-sniper.bonus-cantrip." + c + ".cantrip"))
                    .isEqualTo("0 " + c + " false true null null null");
        }
        assertThat(allParts().filter(p -> p.selection() != null && p.selection().type() == SelectionType.SPELLS))
                .hasSize(24);
    }

    // The once-per-long-rest casting moved from the class option to its
    // level-1-spell choice.
    @Test
    void magicInitiateOptionsHaveNoUsesOfTheirOwn() {
        Part spellList = entry("magic-initiate").parts().get(0);
        assertThat(spellList.sourceKey()).isEqualTo("magic-initiate.spell-list");
        assertThat(spellList.options()).extracting(Option::sourceKey).containsExactlyElementsOf(
                SPELL_LIST_CLASSES.stream().map(c -> "magic-initiate.spell-list." + c).toList());
        assertThat(spellList.options()).allSatisfy(o -> assertThat(o.uses()).as(o.sourceKey()).isNull());
    }

    // The settings hold what these notes used to call text only.
    @Test
    void spellChoiceNotesNoLongerSayTheModelCannotHoldIt() {
        for (String feat : List.of("magic-initiate", "ritual-caster", "spell-sniper")) {
            Entry e = entry(feat);
            SeedSelectionChecks.assertNoStaleSpellChoiceNote(feat, e.curationNote());
            List<Part> parts = new ArrayList<>();
            collect(e.parts(), parts);
            parts.forEach(p -> SeedSelectionChecks.assertNoStaleSpellChoiceNote(p.sourceKey(), p.curationNote()));
        }
        assertThat(entry("magic-initiate").curationNote()).doesNotContain("use on each class option");
        assertThat(entry("magic-initiate").parts().get(0).curationNote()).doesNotContain("can't tie");
        assertThat(entry("ritual-caster").curationNote()).doesNotContain("The ritual-tag filter, ritual-only");
        assertThat(entry("spell-sniper").curationNote()).doesNotContain("can't be filtered");
    }

    @Test
    void resilientGrantsTheSavingThrow() {
        Selection s = selectionOf("resilient.ability-score-increase");
        assertThat(s.type()).isEqualTo(SelectionType.ABILITY);
        assertThat(s.abilityPurpose()).isEqualTo(AbilityPurpose.SCORE_INCREASE);
        assertThat(s.abilities()).hasSize(6);
        assertThat(s.picks()).isEqualTo(1);
        assertThat(s.grantsSavingThrow()).isTrue();
    }

    @Test
    void skilledOffersSkillsAndTools() {
        Selection s = selectionOf("skilled.proficiencies");
        assertThat(s.type()).isEqualTo(SelectionType.PROFICIENCY);
        assertThat(s.proficiencyCategory()).isEqualTo(ProficiencyCategory.SKILL);
        assertThat(s.secondProficiencyCategory()).isEqualTo(ProficiencyCategory.TOOL);
        assertThat(s.picks()).isEqualTo(3);
    }

    @Test
    void onlyThoseTwoCarryTheNewProperties() {
        allParts().filter(p -> p.selection() != null
                        && !p.sourceKey().equals("resilient.ability-score-increase")
                        && !p.sourceKey().equals("skilled.proficiencies"))
                .forEach(p -> {
                    assertThat(p.selection().secondProficiencyCategory()).as(p.sourceKey()).isNull();
                    assertThat(p.selection().grantsSavingThrow()).as(p.sourceKey()).isFalse();
                });
    }

    @Test
    void noNoteSaysDeclaredOnly() {
        Stream<String> notes = Stream.concat(file.entries().stream().map(Entry::curationNote),
                allParts().map(Part::curationNote));
        assertThat(notes.filter(Objects::nonNull))
                .noneMatch(n -> n.contains("declared, not applied") || n.contains("Declared only")
                        || n.contains("never applied") || n.contains("declared only"));
    }

    private static Selection selectionOf(String partKey) {
        return allParts().filter(p -> p.sourceKey().equals(partKey)).findFirst().orElseThrow().selection();
    }

    private static Entry entry(String key) {
        return file.entries().stream().filter(e -> e.sourceKey().equals(key)).findFirst().orElseThrow();
    }
}
