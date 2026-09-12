package org.wolvitor.CharacterSheet.pdfimport;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.DefenseEntry;
import org.wolvitor.enums.DefenseTypes;
import org.wolvitor.enums.Defendables;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BattleDefensesImporterTest {

    private final BattleDefensesImporter importer = new BattleDefensesImporter();

    @Test
    void populatesHpInitiativeAndAc() {
        Map<String, String> fields = new HashMap<>();
        fields.put("MaxHP", "83");
        fields.put("CurrentHP", "50");
        fields.put("TempHP", "--");
        fields.put("Init", "-2");
        fields.put("AC", "19");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getMaxHp()).isEqualTo(83);
        assertThat(character.getCurrentHp()).isEqualTo(50);
        assertThat(character.getTempHp()).isZero();
        assertThat(character.getInitiative()).isEqualTo(-2);
        assertThat(character.getArmorClass()).isEqualTo(19);
    }

    @Test
    void blankCurrentHpDefaultsToMaxHp() {
        Map<String, String> fields = new HashMap<>();
        fields.put("MaxHP", "83");
        fields.put("CurrentHP", "");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getCurrentHp()).isEqualTo(83);
    }

    @Test
    void parsesMultiCategoryDefensesStrippingAsterisksAndSkippingUnmatchedTokens() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Defenses", "Resistances - Acid*, Cold*, Poison\nImmunities - Bludgeoning*, Grappled*\nVulnerabilities - Fire*");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getDefenses()).containsExactlyInAnyOrder(
                new DefenseEntry(DefenseTypes.RESISTANCE, Defendables.ACID),
                new DefenseEntry(DefenseTypes.RESISTANCE, Defendables.COLD),
                new DefenseEntry(DefenseTypes.RESISTANCE, Defendables.POISON),
                new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.BLUDGEONING),
                new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.GRAPPLED),
                new DefenseEntry(DefenseTypes.VULNERABILITY, Defendables.FIRE));
    }

    @Test
    void anUnmatchedDefendableTokenIsSkippedSilently() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Defenses", "Immunities - Frightened, Magical Sleep");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getDefenses()).containsExactly(new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.FRIGHTENED));
    }

    @Test
    void blankDefensesFieldLeavesAnEmptyList() {
        Character character = new Character();

        importer.apply(new HashMap<>(), character);

        assertThat(character.getDefenses()).isEmpty();
    }

    @Test
    void parsesSpeedFieldsDefaultingUnmentionedTypesToZero() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Speed", "45 ft. (Walking), 70 ft. (Swimming)");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getWalkingSpeed()).isEqualTo(45);
        assertThat(character.getSwimmingSpeed()).isEqualTo(70);
        assertThat(character.getClimbingSpeed()).isZero();
        assertThat(character.getFlyingSpeed()).isZero();
        assertThat(character.getBurrowingSpeed()).isZero();
    }

    @Test
    void parsesRecognizedSensesAndIgnoresAnUnrecognizedOne() {
        Map<String, String> fields = new HashMap<>();
        fields.put("AdditionalSenses", "Darkvision 60 ft., Unknown 5 ft.");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getDarkvision()).isEqualTo(60);
        assertThat(character.getTruesight()).isZero();
        assertThat(character.getTremorsense()).isZero();
    }

    @Test
    void populatesPositionalPassivesAndTheInspirationCheckbox() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Passive1", "23");
        fields.put("Passive2", "18");
        fields.put("Passive3", "16");
        fields.put("Inspiration", "X");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getPassivePerception()).isEqualTo(23);
        assertThat(character.getPassiveInsight()).isEqualTo(18);
        assertThat(character.getPassiveInvestigation()).isEqualTo(16);
        assertThat(character.isHeroicInspiration()).isTrue();
    }

    @Test
    void blankInspirationLeavesHeroicInspirationFalse() {
        Character character = new Character();

        importer.apply(new HashMap<>(), character);

        assertThat(character.isHeroicInspiration()).isFalse();
    }
}
