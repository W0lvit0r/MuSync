package org.wolvitor.CharacterSheet.pdfimport;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.services.FeatCatalog;
import org.wolvitor.Classes.services.FeatPickRules;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.FeatPrerequisiteType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

// FeatImporter: feats D10-D17, A2, A11, A12.
@DataJpaTest
@Import({FeatImporter.class, FeatCatalog.class, FeatPickRules.class, org.wolvitor.Spells.services.ClassSpellLists.class})
class FeatImporterTest {

    private static final long CAMPAIGN_ID = 61L;

    @Autowired private TestEntityManager entityManager;
    @Autowired private FeatImporter importer;

    // --- fixtures ---

    private static Feature part(FeatureKind kind, String name) {
        Feature feature = new Feature(null, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setKind(kind);
        feature.setName(name);
        return feature;
    }

    private static Feature selection(String name, SelectionType type, int picks) {
        Feature selection = part(FeatureKind.CHOICE, name);
        selection.setSelectionType(type);
        selection.getPickCounts().add(new FeaturePickCount(null, selection, 1, picks));
        return selection;
    }

    private static Feature abilities(String name, AbilityPurpose purpose, int picks, Ability... allowed) {
        Feature selection = selection(name, SelectionType.ABILITY, picks);
        selection.setAbilityPurpose(purpose);
        selection.getSelectionAbilities().addAll(List.of(allowed));
        return selection;
    }

    private static Feature spells(String name, int level, CharacterClass cls, int picks) {
        Feature selection = selection(name, SelectionType.SPELLS, picks);
        selection.setSpellLevel(level);
        selection.setSpellClass(cls);
        return selection;
    }

    private static Feature top(Feat feat, Feature feature) {
        feature.setFeat(feat);
        feat.getFeatures().add(feature);
        return feature;
    }

    private static Feature under(Feature parent, Feature child) {
        child.setParentFeature(parent);
        parent.getOptions().add(child);
        return child;
    }

    private Feat persist(Feat feat) {
        entityManager.persist(feat);
        entityManager.flush();
        return feat;
    }

    private Spell spell(String name, int level) {
        Spell spell = new Spell();
        spell.setName(name);
        spell.setLevel(level);
        entityManager.persist(spell);
        return spell;
    }

    private CharacterClass globalClass(String name, Spell... list) {
        CharacterClass cls = new CharacterClass(null, null, name, new ArrayList<>());
        entityManager.persist(cls);
        entityManager.persist(new SpellList(null, CAMPAIGN_ID, name + " list",
                new ArrayList<>(List.of(cls)), new ArrayList<>(List.of(list))));
        return cls;
    }

    // Magic Initiate as the spec draws it: Spell List -> Wizard | Cleric, each
    // with Cantrips (2), Level 1 Spell (1) and a SPELLCASTING ability.
    private Feat magicInitiate() {
        Spell fireBolt = spell("Fire Bolt", 0);
        Spell light = spell("Light", 0);
        Spell magicMissile = spell("Magic Missile", 1);
        Spell sacredFlame = spell("Sacred Flame", 0);
        Spell bless = spell("Bless", 1);
        CharacterClass wizard = globalClass("Wizard", fireBolt, light, magicMissile);
        CharacterClass cleric = globalClass("Cleric", sacredFlame, light, bless);

        Feat feat = new Feat(null, null, "Magic Initiate");
        Feature spellList = top(feat, selection("Spell List", SelectionType.OPTIONS, 1));
        for (CharacterClass cls : List.of(wizard, cleric)) {
            Feature option = under(spellList, part(FeatureKind.OPTION, cls.getName()));
            under(option, spells(cls.getName() + " Cantrips", 0, cls, 2));
            under(option, spells(cls.getName() + " Level 1 Spell", 1, cls, 1));
            under(option, abilities(cls.getName() + " Spellcasting Ability", AbilityPurpose.SPELLCASTING, 1,
                    Ability.INT, Ability.WIS, Ability.CHA));
        }
        return persist(feat);
    }

    private static Character character(Integer intelligence, Integer wisdom, Integer charisma) {
        Character character = new Character();
        character.setCampaignId(CAMPAIGN_ID);
        character.setIntelligence(intelligence);
        character.setWisdom(wisdom);
        character.setCharisma(charisma);
        return character;
    }

    private static Map<String, String> feats(String... lines) {
        return Map.of("FeaturesTraits1", "=== FEATS ===\n" + String.join("\n", lines));
    }

    private static List<String> values(CharacterFeat row) {
        return row.getPicks().stream()
                .map(pick -> pick.getOptionFeature() != null ? pick.getOptionFeature().getName()
                        : pick.getAbility() != null ? pick.getAbility().name() : pick.getSpell().getName())
                .toList();
    }

    // --- D13 linking ---

    @Test
    void linksAVisibleFeatByNameAndNotesAnUnknownOne() { // D13 [mutate]
        persist(new Feat(null, null, "Alert"));
        persist(new Feat(null, 99L, "Storm Dancer"));
        Character character = character(10, 10, 10);

        importer.apply(feats("* alert · PHB 165", "* Storm Dancer ·"), character);

        assertThat(character.getFeats()).extracting(CharacterFeat::getFeatName, CharacterFeat::getPosition)
                .containsExactly(tuple("alert", 0), tuple("Storm Dancer", 1));
        assertThat(character.getFeats().get(0).getFeat().getName()).isEqualTo("Alert");
        assertThat(character.getFeats().get(1).getFeat()).isNull();
        assertThat(character.getManualReviewReason()).isEqualTo("Feat 'Storm Dancer' not found");
    }

    @Test
    void aNonRepeatableFeatListedTwiceKeepsBothRowsAndIsNoted() { // D13 [mutate]
        persist(new Feat(null, null, "Tough"));
        Feat lucky = new Feat(null, null, "Lucky");
        lucky.setRepeatable(true);
        persist(lucky);
        Character character = character(10, 10, 10);

        importer.apply(feats("* Tough ·", "* Lucky ·", "* Tough ·", "* Lucky ·"), character);

        assertThat(character.getFeats()).hasSize(4).allSatisfy(row -> assertThat(row.getFeat()).isNotNull());
        assertThat(character.getManualReviewReason())
                .isEqualTo("Feat 'Tough' is not repeatable but is listed more than once");
    }

    @Test
    void noFeatsBlockAddsNothing() { // D12
        Character character = character(10, 10, 10);

        importer.apply(Map.of("FeaturesTraits1", "=== CLERIC FEATURES ===\n* Divine Domain · PHB 58"), character);

        assertThat(character.getFeats()).isEmpty();
        assertThat(character.isManualReview()).isFalse();
    }

    // --- D14 picks ---

    @Test
    void anOptionPickIsFollowedByItsNestedPicksAndTheAutomaticSpellcastingAbility() { // D14 [mutate]
        magicInitiate();
        Character character = character(16, 12, 10);

        importer.apply(feats("* Magic Initiate · PHB-2024 201",
                "You learn two cantrips.",
                "   | Wizard ·",
                "   | Fire Bolt ·",
                "   | Light ·",
                "   | Magic Missile ·"), character);

        CharacterFeat row = character.getFeats().get(0);
        assertThat(row.getPicks()).extracting(pick -> pick.getSelectionFeature().getName())
                .containsExactly("Spell List", "Wizard Spellcasting Ability", "Wizard Cantrips", "Wizard Cantrips",
                        "Wizard Level 1 Spell");
        assertThat(values(row)).containsExactly("Wizard", "INT", "Fire Bolt", "Light", "Magic Missile");
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void aSpellcastingTieLeavesThePickEmptyAndNotesIt() { // D14 [mutate]
        magicInitiate();
        Character character = character(14, 14, 10);

        importer.apply(feats("* Magic Initiate ·", "| Wizard ·", "| Fire Bolt ·", "| Light ·", "| Magic Missile ·"),
                character);

        assertThat(values(character.getFeats().get(0))).containsExactly("Wizard", "Fire Bolt", "Light", "Magic Missile");
        assertThat(character.getManualReviewReason()).isEqualTo(
                "Feat 'Magic Initiate': spellcasting ability tie between INT, WIS for 'Wizard Spellcasting Ability'; "
                        + "Feat 'Magic Initiate': 1 pick(s) missing for 'Wizard Spellcasting Ability'");
    }

    @Test
    void noScoresLeaveTheSpellcastingPickEmpty() { // D14, A12
        magicInitiate();
        Character character = character(null, null, null);

        importer.apply(feats("* Magic Initiate ·", "| Cleric ·", "| Sacred Flame ·", "| Light ·", "| Bless ·"),
                character);

        assertThat(values(character.getFeats().get(0))).containsExactly("Cleric", "Sacred Flame", "Light", "Bless");
        assertThat(character.getManualReviewReason()).startsWith(
                "Feat 'Magic Initiate': spellcasting ability can't be chosen for 'Cleric Spellcasting Ability': "
                        + "no ability scores");
    }

    @Test
    void aLoneAllowedAbilityStillNeedsAScore() { // D14, A12 [mutate]: the pick is the highest score, never a default
        Feat feat = new Feat(null, null, "Wild Spark");
        top(feat, abilities("Spark Ability", AbilityPurpose.SPELLCASTING, 1, Ability.CHA));
        persist(feat);
        Character unscored = character(null, null, null);
        Character scored = character(null, null, 12);

        importer.apply(feats("* Wild Spark ·"), unscored);
        importer.apply(feats("* Wild Spark ·"), scored);

        assertThat(unscored.getFeats().get(0).getPicks()).isEmpty();
        assertThat(unscored.getManualReviewReason()).isEqualTo(
                "Feat 'Wild Spark': spellcasting ability can't be chosen for 'Spark Ability': no ability scores; "
                        + "Feat 'Wild Spark': 1 pick(s) missing for 'Spark Ability'");
        assertThat(values(scored.getFeats().get(0))).containsExactly("CHA");
        assertThat(scored.isManualReview()).isFalse();
    }

    @Test
    void aLineMatchingTwoSelectionsIsNotUsed() { // D14 [mutate]
        Feat feat = new Feat(null, null, "Twin Styles");
        Feature first = top(feat, selection("First", SelectionType.OPTIONS, 1));
        under(first, part(FeatureKind.OPTION, "Fire"));
        Feature second = top(feat, selection("Second", SelectionType.OPTIONS, 1));
        under(second, part(FeatureKind.OPTION, "Fire"));
        under(second, part(FeatureKind.OPTION, "Ice"));
        persist(feat);
        Character character = character(10, 10, 10);

        importer.apply(feats("* Twin Styles ·", "| Fire ·", "| Ice ·"), character);

        assertThat(values(character.getFeats().get(0))).containsExactly("Ice");
        assertThat(character.getManualReviewReason()).isEqualTo("Feat 'Twin Styles': 1 pick(s) missing for 'First'");
    }

    @Test
    void anAmbiguousLineStaysUnusedInTheNestedPass() { // D14, A12 [mutate]: "never used", not "used later"
        Feat feat = new Feat(null, null, "Twin Styles");
        Feature first = top(feat, selection("First", SelectionType.OPTIONS, 1));
        under(first, part(FeatureKind.OPTION, "Fire"));
        Feature second = top(feat, selection("Second", SelectionType.OPTIONS, 1));
        under(second, part(FeatureKind.OPTION, "Fire"));
        Feature ice = under(second, part(FeatureKind.OPTION, "Ice"));
        Feature focus = under(ice, selection("Ice Focus", SelectionType.OPTIONS, 1));
        under(focus, part(FeatureKind.OPTION, "Fire"));
        persist(feat);
        Character character = character(10, 10, 10);

        importer.apply(feats("* Twin Styles ·", "| Fire ·", "| Ice ·"), character);

        assertThat(values(character.getFeats().get(0))).containsExactly("Ice");
        assertThat(character.getManualReviewReason()).isEqualTo("Feat 'Twin Styles': 1 pick(s) missing for 'First'; "
                + "Feat 'Twin Styles': 1 pick(s) missing for 'Ice Focus'");
    }

    @Test
    void aDisallowedValueIsNotStoredAndAbbreviationsWork() { // D14 [mutate]
        Feat feat = new Feat(null, null, "Resilient");
        top(feat, abilities("Ability", AbilityPurpose.SCORE_INCREASE, 1, Ability.CON, Ability.WIS));
        persist(feat);
        Character refused = character(10, 10, 10);
        Character accepted = character(10, 10, 10);

        importer.apply(feats("* Resilient ·", "| Strength ·"), refused);
        importer.apply(feats("* Resilient ·", "| con ·"), accepted);

        assertThat(refused.getFeats().get(0).getPicks()).isEmpty();
        assertThat(refused.getManualReviewReason()).isEqualTo("Feat 'Resilient': 1 pick(s) missing for 'Ability'");
        assertThat(values(accepted.getFeats().get(0))).containsExactly("CON");
        assertThat(accepted.isManualReview()).isFalse();
    }

    @Test
    void aRepeatedAbilityNeedsAllowRepeat() { // D7, A12
        Feat feat = new Feat(null, null, "Ability Score Improvement");
        Feature asi = top(feat, abilities("Increase", AbilityPurpose.SCORE_INCREASE, 2, Ability.STR, Ability.DEX));
        asi.setAllowRepeat(true);
        persist(feat);
        Character character = character(10, 10, 10);

        importer.apply(feats("* Ability Score Improvement ·", "| Strength ·", "| STR ·"), character);

        assertThat(values(character.getFeats().get(0))).containsExactly("STR", "STR");
    }

    @Test
    void everySelectionWithTooFewPicksIsNoted() { // D14
        magicInitiate();
        Character character = character(16, 10, 10);

        importer.apply(feats("* Magic Initiate ·", "| Wizard ·", "| Fire Bolt ·"), character);

        assertThat(character.getManualReviewReason()).isEqualTo(
                "Feat 'Magic Initiate': 1 pick(s) missing for 'Wizard Cantrips'; "
                        + "Feat 'Magic Initiate': 1 pick(s) missing for 'Wizard Level 1 Spell'");
    }

    // Seeding spec D4 (model-extensions Task 7): PROFICIENCY isn't matched
    // by any pick line yet (Character Creation epic), so it imports cleanly
    // with the feat still linked and its pick simply noted missing -- the
    // same "not yet supported" outcome as an unparsed pick, never a throw.
    @Test
    void aProficiencySelectionIsNeverMatchedAndSurfacesAsMissing() { // D14
        Feat feat = new Feat(null, null, "Skilled");
        Feature proficiency = selection("Skill Proficiency", SelectionType.PROFICIENCY, 1);
        proficiency.setProficiencyCategory(ProficiencyCategory.SKILL);
        top(feat, proficiency);
        persist(feat);
        Character character = character(10, 10, 10);

        importer.apply(feats("* Skilled ·", "| Persuasion ·"), character);

        assertThat(character.getFeats().get(0).getFeat()).isNotNull();
        assertThat(character.getFeats().get(0).getPicks()).isEmpty();
        assertThat(character.getManualReviewReason())
                .isEqualTo("Feat 'Skilled': 1 pick(s) missing for 'Skill Proficiency'");
    }

    // --- D15 prerequisites ---

    @Test
    void everyUnmetPrerequisiteIsNotedAndTheFeatIsStillLinked() { // D15 [mutate]
        Feat alert = persist(new Feat(null, null, "Alert"));
        Feat feat = new Feat(null, null, "Heavy Hitter");
        FeatPrerequisite level = new FeatPrerequisite(null, feat, 0, FeatPrerequisiteType.MIN_LEVEL);
        level.setValue(4);
        FeatPrerequisite strength = new FeatPrerequisite(null, feat, 1, FeatPrerequisiteType.MIN_ABILITY);
        strength.setValue(13);
        strength.getAbilities().add(Ability.STR);
        FeatPrerequisite caster = new FeatPrerequisite(null, feat, 2, FeatPrerequisiteType.SPELLCASTING);
        FeatPrerequisite armor = new FeatPrerequisite(null, feat, 3, FeatPrerequisiteType.PROFICIENCY);
        armor.setProficiencyCategory(ProficiencyCategory.ARMOR);
        armor.setProficiencyValue("HEAVY_ARMOR");
        FeatPrerequisite requires = new FeatPrerequisite(null, feat, 4, FeatPrerequisiteType.FEAT);
        requires.setRequiredFeat(alert);
        FeatPrerequisite text = new FeatPrerequisite(null, feat, 5, FeatPrerequisiteType.TEXT);
        text.setText("Trained by a giant");
        feat.getPrerequisites().addAll(List.of(level, strength, caster, armor, requires, text));
        persist(feat);
        Character character = character(10, 10, 10);
        character.setStrength(8);

        importer.apply(feats("* Heavy Hitter ·"), character);

        assertThat(character.getFeats().get(0).getFeat()).isNotNull();
        assertThat(character.getManualReviewReason()).isEqualTo(
                "Feat 'Heavy Hitter': prerequisite not met: level 4+; "
                        + "Feat 'Heavy Hitter': prerequisite not met: STR 13+; "
                        + "Feat 'Heavy Hitter': prerequisite not met: spellcasting; "
                        + "Feat 'Heavy Hitter': prerequisite not met: proficiency with Heavy Armor; "
                        + "Feat 'Heavy Hitter': prerequisite not met: feat 'Alert'");
    }

    @Test
    void aFeatPrerequisiteListedLaterInThePdfStillCounts() { // D15: checked after every link
        Feat alert = persist(new Feat(null, null, "Alert"));
        Feat feat = new Feat(null, null, "Sentinel Plus");
        FeatPrerequisite requires = new FeatPrerequisite(null, feat, 0, FeatPrerequisiteType.FEAT);
        requires.setRequiredFeat(alert);
        feat.getPrerequisites().add(requires);
        persist(feat);
        Character character = character(10, 10, 10);

        importer.apply(feats("* Sentinel Plus ·", "* Alert ·"), character);

        assertThat(character.isManualReview()).isFalse();
    }

    // B3a S2: the seeded standard list counts, with no DM spell list in the campaign.
    @Test
    void featSpellMatchesThroughTheSeededList() {
        Spell fireBolt = spell("Fire Bolt", 0);
        CharacterClass wizard = new CharacterClass(null, null, "Wizard", new ArrayList<>());
        entityManager.persist(wizard);
        fireBolt.getCastingClasses().add(wizard);
        entityManager.flush();
        Feat feat = new Feat(null, null, "Seeded Initiate");
        top(feat, spells("Wizard Cantrips", 0, wizard, 1));
        persist(feat);
        Character character = character(10, 10, 10);

        importer.apply(feats("* Seeded Initiate ·", "| Fire Bolt ·"), character);

        assertThat(values(character.getFeats().get(0))).containsExactly("Fire Bolt");
    }

    // --- D17 re-import ---

    @Test
    void applyingAgainReplacesEveryRowAndPick() { // D17, A2 [mutate]
        magicInitiate();
        Character character = character(16, 10, 10);
        Map<String, String> fields = feats("* Magic Initiate ·", "| Wizard ·", "| Fire Bolt ·", "| Light ·",
                "| Magic Missile ·");

        importer.apply(fields, character);
        importer.apply(fields, character);

        assertThat(character.getFeats()).hasSize(1);
        assertThat(character.getFeats().get(0).getPicks()).hasSize(5);
    }
}
